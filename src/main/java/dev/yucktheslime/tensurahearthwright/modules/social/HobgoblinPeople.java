package dev.yucktheslime.tensurahearthwright.modules.social;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerRaceChange;
import dev.yucktheslime.tensurahearthwright.modules.goblin.TensuraGoblinAccess;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

/**
 * There are no hobgoblins with Tensura's body any more. Tensura makes one when a goblin evolves; a moment later it is an MCA villager with the
 * hobgoblin race, who has the same name, master, magicules, skills and gear. Raiders, people in story camps and goblin kings live by the
 * goblin's own mind, so those are goblins again to look at, only bigger. If anything goes wrong the hobgoblin stays as it was.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class HobgoblinPeople {
    public static final String RACE = "tensura:hobgoblin";
    private static final String AGAIN = "hw_people_again";

    private HobgoblinPeople() {}

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob old) || old.tickCount % 20 != 0 || !(old.level() instanceof ServerLevel level) || !TensuraGoblinAccess.isTensuraGoblin(old)) return;
        if (!SuperPatchConfig.HOBGOBLINS_ARE_PEOPLE.get() || !old.isAlive() || !TensuraGoblinAccess.isNativeHobgoblin(old)) return;
        CompoundTag tag = old.getPersistentData();
        if (TensuraGoblinAccess.isRaidMember(old) || TensuraGoblinAccess.isKing(old) || TensuraGoblinAccess.isCrowned(old) || tag.hasUUID("hw_story")) {
            TensuraGoblinAccess.makeBig(old);
            return;
        }
        if (old.isBaby() || !ModCompat.isMcaLoaded() || level.getGameTime() < tag.getLong(AGAIN)) return;
        if (become(level, old).isEmpty()) tag.putLong(AGAIN, level.getGameTime() + 1200);
    }

    /** The new person, or empty when nothing was changed. */
    static Optional<Mob> become(ServerLevel level, Mob old) {
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.fromNamespaceAndPath("mca", TensuraGoblinAccess.isFemaleGoblin(old) ? "female_villager" : "male_villager"));
        if (type.isEmpty() || !(type.get().create(level) instanceof AgeableMob mob) || !McaBridge.isMcaVillager(mob)) return Optional.empty();
        try {
            mob.moveTo(old.getX(), old.getY(), old.getZ(), old.getYRot(), old.getXRot());
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(old.blockPosition()), MobSpawnType.CONVERSION, null);
            mob.setAge(0);
            mob.setPersistenceRequired();
            if (!level.addFreshEntity(mob)) return Optional.empty();
            VillagerRaceChange.apply(mob, RACE);
            if (!RACE.equals(VillagerRaceChange.current(mob)) || !existence(old, mob)) {
                mob.discard();
                return Optional.empty();
            }
        } catch (RuntimeException | LinkageError e) {
            TensuraHearthwrightMod.LOGGER.warn("[Hearthwright] A hobgoblin could not become a villager and stays as it is", e);
            mob.discard();
            return Optional.empty();
        }
        // From here on nothing can be refused: the old one goes, so nothing is there twice.
        TensuraSocialCallbackBridge.Bond bond = TensuraSocialCallbackBridge.bond(old);
        if (bond != null && bond.name() != null && !bond.name().isBlank()) mob.setCustomName(Component.literal(bond.name()));
        else if (old.getCustomName() != null) mob.setCustomName(old.getCustomName());
        TensuraBridge.copySkillsToChild(old, mob, new HashSet<>(TensuraBridge.getPermanentLearnedSkillIds(old, false)), false);
        // A villager keeps its things in its bag and takes them out when needed; what it only holds, MCA throws away.
        for (ItemStack stack : belongings(old)) {
            ItemStack rest = mob instanceof InventoryCarrier bag ? bag.getInventory().addItem(stack) : stack;
            if (!rest.isEmpty()) mob.spawnAtLocation(rest);
        }
        old.ejectPassengers();
        old.stopRiding();
        old.dropLeash(true, true);
        mob.setHealth(Math.max(1, mob.getMaxHealth() * old.getHealth() / old.getMaxHealth()));
        old.discard();

        level.sendParticles(ParticleTypes.END_ROD, mob.getX(), mob.getY() + 1, mob.getZ(), 60, 0.4, 0.9, 0.4, 0.08);
        level.playSound(null, mob.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.NEUTRAL, 1f, 1.4f);
        if (bond != null && bond.owner() != null && level.getServer().getPlayerList().getPlayer(bond.owner()) instanceof ServerPlayer master) {
            McaBridge.modHearts(mob, master, 30); // it remembers who gave it a name
            master.sendSystemMessage(Component.translatable("naming.tensura_hearthwright.evolved", mob.getDisplayName(),
                Component.translatable("race.tensura_hearthwright.hobgoblin")).withStyle(ChatFormatting.GOLD));
        }
        return Optional.of(mob);
    }

    /** Takes everything from it. Tensura's goblins have a bag of their own, and what they wear and hold is only shown from there, so it must not count twice. */
    private static List<ItemStack> belongings(Mob old) {
        List<ItemStack> all = new ArrayList<>();
        Container bag = old instanceof InventoryCarrier carrier ? carrier.getInventory() : null;
        try {
            if (bag == null && old.getClass().getField("inventory").get(old) instanceof Container c) bag = c;
        } catch (ReflectiveOperationException e) { TensuraHearthwrightMod.LOGGER.debug("[Hearthwright] this goblin has no bag"); }
        if (bag != null) for (int i = 0; i < bag.getContainerSize(); i++) {
            ItemStack stack = bag.removeItemNoUpdate(i);
            if (!stack.isEmpty()) all.add(stack.copy());
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack worn = old.getItemBySlot(slot).copy();
            old.setItemSlot(slot, ItemStack.EMPTY);
            if (!worn.isEmpty() && all.stream().noneMatch(s -> ItemStack.isSameItemSameComponents(s, worn))) all.add(worn);
        }
        return all;
    }

    /** Strength first, then Tensura's own record of name, master, magicules and aura: more magicules than somebody can hold would poison them. */
    private static boolean existence(LivingEntity old, LivingEntity mob) {
        for (var attribute : BuiltInRegistries.ATTRIBUTE.holders().toList()) {
            String space = attribute.key().location().getNamespace(), path = attribute.key().location().getPath();
            if (!space.equals("tensura") && !path.equals("generic.max_health") && !path.equals("generic.attack_damage") && !path.equals("generic.armor")) continue;
            var from = old.getAttribute(attribute);
            var to = mob.getAttribute(attribute);
            if (from == null || to == null || from.getValue() <= to.getValue()) continue;
            to.setBaseValue(Math.max(to.getBaseValue(), from.getValue()));
            for (int i = 0; i < 4 && to.getValue() < from.getValue(); i++) to.setBaseValue(to.getBaseValue() + from.getValue() - to.getValue()); // what its new race takes off
        }
        try {
            var get = Class.forName("io.github.manasmods.tensura.storage.TensuraStorages").getMethod("getExistenceFrom", LivingEntity.class);
            Object from = get.invoke(null, old), to = get.invoke(null, mob);
            if (from == null || to == null) return false;
            CompoundTag record = new CompoundTag();
            from.getClass().getMethod("save", CompoundTag.class).invoke(from, record);
            to.getClass().getMethod("load", CompoundTag.class).invoke(to, record);
            Class.forName("io.github.manasmods.tensura.storage.ep.IExistence").getMethod("markDirty").invoke(to);
            return true;
        } catch (ReflectiveOperationException e) {
            TensuraHearthwrightMod.LOGGER.warn("[Hearthwright] Tensura's record of a hobgoblin could not be copied", e);
            return false;
        }
    }
}
