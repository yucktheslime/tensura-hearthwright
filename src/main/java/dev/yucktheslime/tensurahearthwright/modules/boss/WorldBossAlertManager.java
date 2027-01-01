package dev.yucktheslime.tensurahearthwright.modules.boss;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.Random;

/**
 * Raid and swarm warnings, for the test command only. They used to appear by themselves on a timer although nothing came, so that is gone.
 */
public final class WorldBossAlertManager {
    public enum AlertType {
        RESTLESS_DRAGON,
        MONSTER_SWARM
    }

    private static final Random RNG = new Random();

    private WorldBossAlertManager() {}

    public static String buildAlertMessage(AlertType type, TitledBossRegistry.TitledBossSpec spec) {
        if (type == AlertType.RESTLESS_DRAGON) {
            String title = spec != null ? spec.displayTitle() : "A Restless True Dragon";
            String elem = spec != null ? spec.primaryElement().displayName() : "Elemental";
            return "[Hearthwright Alert] " + title + " (" + elem + ") stirs on the horizon — the skies darken as a dragon raid draws near!";
        }
        return "[Hearthwright Alert] Distant war-horns echo across the frontier — a Monster Swarm is mobilizing nearby!";
    }

    public static int broadcastAlert(ServerLevel level, AlertType type) {
        if (level == null) return 0;
        TitledBossRegistry.TitledBossSpec spec = type == AlertType.RESTLESS_DRAGON
            ? TitledBossRegistry.pickRandom(RNG) : null;
        String text = buildAlertMessage(type, spec);
        Component msg = Component.literal(text)
            .withStyle(type == AlertType.RESTLESS_DRAGON ? ChatFormatting.DARK_RED : ChatFormatting.GOLD, ChatFormatting.BOLD);

        int count = 0;
        for (ServerPlayer sp : level.players()) {
            sp.sendSystemMessage(msg);
            level.playSound(null, sp.blockPosition(),
                type == AlertType.RESTLESS_DRAGON ? SoundEvents.ENDER_DRAGON_GROWL : SoundEvents.RAID_HORN.value(),
                SoundSource.AMBIENT, 1.4f, 0.85f);
            count++;
        }
        return count;
    }
}
