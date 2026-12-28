package dev.yucktheslime.tensurahearthwright.modules.social;

import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerRaceChange;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * A racial villager that a strong player names through Tensura evolves: goblin to hobgoblin, orc to high orc, ogre to kijin, lizardman to
 * dragonewt, lesser daemon to greater daemon, giant to ancient giant. Every other race, slimes, elves, dwarves and beastfolk included, gets
 * stronger instead. It stays the same villager, with its family and memories. Tensura has already taken the price for the name, so nothing more is
 * paid here. Tensura's own wild goblins evolve by Tensura's rules; {@link HobgoblinPeople} then makes them people.
 */
public final class NamedEvolution {
    private NamedEvolution() {}

    /** What a race becomes, or null when a name alone doesn't change it. */
    public static String next(String race) {
        return switch (race == null ? "" : race) {
            case "tensura:goblin" -> "tensura:hobgoblin";
            case "tensura:orc" -> "tensura:high_orc";
            case "tensura:ogre" -> "tensura:kijin";
            case "tensura:lizardman" -> "tensura:dragonewt";
            case "tensura:lesser_daemon" -> "tensura:greater_daemon";
            case "tensura:giant" -> "tensura:ancient_giant";
            default -> null;
        };
    }

    /** Once and for good: half again as much health, and a harder punch. */
    private static void stronger(LivingEntity who) {
        boost(who, Attributes.MAX_HEALTH, "named_health", 0.5);
        boost(who, Attributes.ATTACK_DAMAGE, "named_attack", 0.3);
        who.setHealth(who.getMaxHealth());
    }

    private static void boost(LivingEntity who, Holder<Attribute> what, String key, double share) {
        var a = who.getAttribute(what);
        var id = ResourceLocation.fromNamespaceAndPath("tensura_hearthwright", key);
        if (a != null && a.getModifier(id) == null) a.addPermanentModifier(new AttributeModifier(id, share, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    /** Unknown strength (NaN) never counts as weak. Both are their full magicules, measured before Tensura took its price for the name. */
    static boolean strongEnough(double namer, double target, double times) {
        return Double.isFinite(namer) && Double.isFinite(target) && Double.isFinite(times) && namer > 0 && target >= 0 && times >= 1 && namer >= target * times;
    }

    static void named(ServerLevel level, LivingEntity who, ServerPlayer master, double namer, double target) {
        if (!McaBridge.isMcaVillager(who)) return;
        McaBridge.modHearts(who, master, 30); // it remembers who gave it a name
        if (!SuperPatchConfig.NAMED_EVOLUTION.get()) return;
        if (!strongEnough(namer, target, SuperPatchConfig.NAMED_EVOLUTION_TIMES.get())) {
            dev.yucktheslime.tensurahearthwright.modules.evolution.NpcProgression.named(who,master,false);
            master.displayClientMessage(Component.translatable("naming.tensura_hearthwright.too_weak", who.getDisplayName()).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        boolean evolved=dev.yucktheslime.tensurahearthwright.modules.evolution.NpcProgression.named(who,master,true);
        String next=evolved?VillagerRaceChange.current(who):null;
        stronger(who);
        level.sendParticles(ParticleTypes.END_ROD, who.getX(), who.getY() + 1, who.getZ(), 60, 0.4, 0.9, 0.4, 0.08);
        level.playSound(null, who.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.NEUTRAL, 1f, 1.4f);
        if (next == null) master.sendSystemMessage(Component.translatable("naming.tensura_hearthwright.stronger", who.getDisplayName()).withStyle(ChatFormatting.GOLD));
        else master.sendSystemMessage(Component.translatable("naming.tensura_hearthwright.evolved", who.getDisplayName(),
            Component.translatable("race.tensura_hearthwright." + next.substring(next.indexOf(':') + 1))).withStyle(ChatFormatting.GOLD));
    }
}
