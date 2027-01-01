package dev.yucktheslime.tensurahearthwright.modules.dragon.growth;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.entity.dragon.DragonHatchlingEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.boss.PactPath;
import dev.yucktheslime.tensurahearthwright.registry.ModEntities;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonThrones;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.UUID;

/**
 * Every True Dragon baby grows up a little at a time: bigger baby, young dragon, adult. It keeps its health, name, bond and ID.
 * Only dragons that hatched here grow. Wild, boss and spawned adults are never touched.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class DragonGrowthHandler {
    private static final String TAG = "tensura_hearthwright_growth";

    private DragonGrowthHandler() {}

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (event.getEntity().level().isClientSide || event.getEntity().tickCount % DragonGrowth.STEP != 0) return;
        if (event.getEntity() instanceof DragonHatchlingEntity baby) growBaby(baby);
        else if (event.getEntity() instanceof TrueDragonEntity dragon && dragon.getPersistentData().contains(TAG)) growYoung(dragon);
    }

    static void growBaby(DragonHatchlingEntity baby) {
        if (!baby.isAlive() || !(baby.level() instanceof ServerLevel level)) return;
        CompoundTag data = baby.getPersistentData();
        // Chaos babies from before this change keep the time they already had.
        int age = (data.contains(TAG) ? data.getCompound(TAG).getInt("age") : baby.getGrowthTicks()) + DragonGrowth.STEP;
        // Without anyone to look after it, it waits: a full-grown wild True Dragon next to a village is a boss fight.
        if (baby.getImprintedOwner() == null) age = Math.min(age, DragonGrowth.YOUNG - DragonGrowth.STEP);
        // The world has room for one True Dragon of each kind. It stays small until that one is gone.
        if (age >= DragonGrowth.YOUNG && DragonThrones.takenBy(level, baby.getElementId(), baby.getUUID()) != null) age = DragonGrowth.YOUNG - DragonGrowth.STEP;
        CompoundTag t = new CompoundTag();
        t.putInt("age", age);
        data.put(TAG, t);
        if (age >= DragonGrowth.YOUNG && becomeYoung(level, baby, age)) return;
        set(baby, Attributes.SCALE, DragonGrowth.babyScale(age));
        set(baby, Attributes.ATTACK_DAMAGE, DragonGrowth.babyDamage(age));
        health(baby, DragonGrowth.babyHealth(age));
    }

    /** The baby and the young dragon are the same length here, so it reads as one dragon growing. */
    static boolean becomeYoung(ServerLevel level, DragonHatchlingEntity baby, int age) {
        TrueDragonEntity dragon = ModEntities.TRUE_DRAGON.get().create(level);
        if (dragon == null) return false;
        String element = baby.getElementId();
        UUID owner = baby.getImprintedOwner(), id = baby.getUUID();
        float healthy = baby.getHealth() / Math.max(1f, baby.getMaxHealth());
        Component babyName = baby.getCustomName();

        dragon.configureSpecies(element, false);
        dragon.getPersistentData().merge(baby.getPersistentData());
        CompoundTag t = new CompoundTag();
        t.putFloat("scale", dragon.getVisualScale());
        t.putDouble("health", dragon.getAttributeBaseValue(Attributes.MAX_HEALTH));
        t.putDouble("damage", dragon.getAttributeBaseValue(Attributes.ATTACK_DAMAGE));
        boolean ownName = babyName != null && !babyName.getString().endsWith("Dragon Hatchling");
        String grownName = dragon.getCustomName() == null ? "True Dragon" : dragon.getCustomName().getString();
        t.putUUID("owner", owner);
        t.putString("name", ownName ? "" : grownName);
        dragon.getPersistentData().put(TAG, t);
        dragon.setCustomName(ownName ? babyName : Component.literal("Young " + grownName).withStyle(ChatFormatting.AQUA));
        apply(dragon, t, age);
        dragon.setHealth(Math.max(1f, dragon.getMaxHealth() * healthy));
        dragon.moveTo(baby.getX(), baby.getY(), baby.getZ(), baby.getYRot(), 0f);
        dragon.setYBodyRot(baby.yBodyRot);
        dragon.setYHeadRot(baby.getYHeadRot());
        dragon.bindPact(owner, PactPath.RAISED_FROM_HATCHLING);

        baby.discard();
        dragon.setUUID(id); // anything that remembers the baby still finds it
        if (!level.addFreshEntity(dragon)) {
            dragon.setUUID(UUID.randomUUID());
            level.addFreshEntity(dragon);
        }
        celebrate(level, dragon, owner, " is not a baby any more!");
        return true;
    }

    static void growYoung(TrueDragonEntity dragon) {
        if (!dragon.isAlive() || !(dragon.level() instanceof ServerLevel level)) return;
        CompoundTag t = dragon.getPersistentData().getCompound(TAG);
        t.putDouble("health", Math.max(t.getDouble("health"), SuperPatchConfig.TRUE_DRAGON_HEALTH.get())); // from before dragons got tougher
        int age = Math.min(DragonGrowth.GROWN, t.getInt("age") + DragonGrowth.STEP);
        String name = t.getString("name"), current = dragon.getCustomName() == null ? "" : dragon.getCustomName().getString();
        apply(dragon, t, age);
        dragon.getPersistentData().put(TAG, t);
        if (age < DragonGrowth.GROWN) return;
        dragon.getPersistentData().remove(TAG);
        if (!name.isEmpty() && current.equals("Young " + name)) dragon.setCustomName(Component.literal(name).withStyle(ChatFormatting.AQUA));
        celebrate(level, dragon, t.hasUUID("owner") ? t.getUUID("owner") : null, " is fully grown!");
    }

    private static void apply(TrueDragonEntity dragon, CompoundTag t, int age) {
        t.putInt("age", age);
        dragon.setVisualScale(DragonGrowth.youngScale(age, t.getFloat("scale")));
        set(dragon, Attributes.ATTACK_DAMAGE, DragonGrowth.youngDamage(age, t.getDouble("damage")));
        health(dragon, DragonGrowth.youngHealth(age, t.getDouble("health")));
    }

    private static void set(LivingEntity e, Holder<Attribute> attribute, double value) {
        var a = e.getAttribute(attribute);
        if (a != null) a.setBaseValue(value);
    }

    /** New hearts come filled, but growing never heals old wounds. */
    private static void health(LivingEntity e, double max) {
        float before = e.getMaxHealth();
        set(e, Attributes.MAX_HEALTH, max);
        float more = e.getMaxHealth() - before;
        if (more > 0) e.setHealth(e.getHealth() + more);
    }

    private static void celebrate(ServerLevel level, TrueDragonEntity dragon, UUID owner, String what) {
        double r = 2 + dragon.getVisualScale() * 4;
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, dragon.getX(), dragon.getY() + r * 0.5, dragon.getZ(), 50, r, r * 0.4, r, 0.05);
        level.playSound(null, dragon.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.NEUTRAL, 1f, dragon.getVisualScale() < 1 ? 1.6f : 0.8f);
        if (owner != null && level.getPlayerByUUID(owner) instanceof ServerPlayer player) {
            player.sendSystemMessage(Component.literal("[Hearthwright] ").append(dragon.getDisplayName()).append(what).withStyle(ChatFormatting.GOLD));
        }
    }
}
