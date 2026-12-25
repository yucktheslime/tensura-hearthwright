package dev.yucktheslime.tensurahearthwright.mcaeditor;

import com.mojang.logging.LogUtils;
import net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;

import java.util.Optional;
import java.util.UUID;

/** Server side of the race page. Links to MCA: only call this when MCA is installed, on the server thread. */
public final class McaRaceEditHandler {
    private static final Logger LOGGER = LogUtils.getLogger();

    private McaRaceEditHandler() {
    }

    public static void handle(ServerPlayer player, UUID target, RaceSelection selection) {
        TensuraEditorBackend backend = TensuraEditorBackends.get();
        if (player.isSpectator() || !player.isAlive()) {
            return;
        }
        // Only a genuine MCA villager in the sender's own level. Players, zombie villagers and other mods' NPCs are refused.
        Entity entity = player.serverLevel().getEntity(target);
        if (!(entity instanceof VillagerEntityMCA villager) || !villager.isAlive() || !backend.manages(villager)) {
            return;
        }
        if (!VillagerEditAccess.mayEdit(player, villager)) {
            tell(player, EditorText.text("no_permission"));
            return;
        }
        if (!VillagerEditAccess.inRange(player, villager)) {
            tell(player, EditorText.text("too_far"));
            return;
        }
        String currentRace = backend.read(villager).race();
        Optional<RaceSelectionRules.Problem> problem =
                RaceSelectionRules.validate(selection, backend.catalog(villager), currentRace, backend.allowsBeard(villager));
        if (problem.isPresent()) {
            LOGGER.debug("Refused race edit from {}: {}", player.getUUID(), problem.get());
            tell(player, Component.translatable(problem.get().langKey()));
            return;
        }
        try {
            backend.apply(villager, selection);
            if (selection.isNone() && !currentRace.isEmpty()) {
                releaseColours(villager);
            }
            tell(player, EditorText.text("saved", EditorText.race(selection.race())));
        } catch (RuntimeException e) {
            LOGGER.error("Could not save the Tensura race of MCA villager {}", target, e);
            tell(player, EditorText.text("failed"));
        }
    }

    /** The race colour lock works through MCA's dye overrides. Without them the villager shows its own MCA genes again. */
    private static void releaseColours(VillagerEntityMCA villager) {
        villager.clearSkinDye();
        villager.clearHairDye();
        villager.clearEyeDye();
        villager.clearEyeLeftDye();
    }

    private static void tell(ServerPlayer player, Component message) {
        player.displayClientMessage(message, true);
    }
}

