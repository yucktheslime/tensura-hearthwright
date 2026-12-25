package dev.yucktheslime.tensurahearthwright.modules.dragon.growth;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.entity.dragon.SecondaryDragonEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

import java.util.Set;

/** Lesser dragons and wild Ice and Fire dragons very rarely leave a True Dragon egg behind when a player kills them. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class LesserDragonEggDrops {
    /** 1 in 1,000. Looting doesn't change it. */
    static final float CHANCE = 0.001f;

    private static final Set<String> ICE_AND_FIRE = Set.of("fire_dragon", "ice_dragon", "lightning_dragon");

    private LesserDragonEggDrops() {}

    /** Cave Drakes leave Earth, Marsh Drakes Earth or Water, Gale Wyverns Wind or Sky, Ice and Fire dragons any of the four. */
    static String egg(String species, float roll) {
        return switch (species == null ? "" : species) {
            case "cave_drake" -> "elemental_earth";
            case "marsh_drake" -> roll < 0.5f ? "elemental_earth" : "elemental_water";
            case "gale_wyvern" -> roll < 0.5f ? "elemental_wind" : "elemental_sky";
            case "iceandfire" -> roll < 0.25f ? "elemental_wind" : roll < 0.5f ? "elemental_earth" : roll < 0.75f ? "elemental_sky" : "elemental_water";
            default -> null;
        };
    }

    /** Null for anything that doesn't drop eggs. Ice and Fire is only named by ID, so it isn't needed to run. */
    static String kind(LivingEntity e) {
        if (e instanceof SecondaryDragonEntity dragon) return dragon.getSpecies();
        if (e instanceof TamableAnimal pet && pet.isTame()) return null;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        return id != null && id.getNamespace().equals("iceandfire") && ICE_AND_FIRE.contains(id.getPath()) ? "iceandfire" : null;
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        LivingEntity dragon = event.getEntity();
        if (!(dragon.level() instanceof ServerLevel level)) return;
        String kind = kind(dragon);
        if (kind == null) return;
        if (!event.isRecentlyHit() || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return; // only when a player fought it
        if (dragon.getRandom().nextFloat() >= CHANCE) return;
        String element = egg(kind, dragon.getRandom().nextFloat());
        DragonEggItem item = element == null ? null : DragonEggItem.of(element);
        if (item == null) return;

        ItemEntity drop = new ItemEntity(level, dragon.getX(), dragon.getY() + 0.5, dragon.getZ(), new ItemStack(item));
        drop.setDefaultPickUpDelay();
        drop.setUnlimitedLifetime(); // far too rare to lose to the despawn timer
        drop.setGlowingTag(true);
        event.getDrops().add(drop);

        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, dragon.getX(), dragon.getY() + 1, dragon.getZ(), 80, 1.2, 1.2, 1.2, 0.3);
        level.playSound(null, dragon.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1f);
        if (event.getSource().getEntity() instanceof ServerPlayer player) {
            player.sendSystemMessage(Component.literal("[Hearthwright] The dragon was guarding a " + DragonElements.title(element) + " Dragon Egg!").withStyle(ChatFormatting.GOLD));
        }
    }
}
