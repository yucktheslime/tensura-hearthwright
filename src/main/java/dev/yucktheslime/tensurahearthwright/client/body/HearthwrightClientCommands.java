package dev.yucktheslime.tensurahearthwright.client.body;

import com.mojang.brigadier.CommandDispatcher;
import dev.yucktheslime.tensurahearthwright.body.HearthwrightAgeGate;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * Registers /hearthwright body on the client to open the 6-category Hearthwright Body Editor
 * for the looked-at adult villager or the local player.
 */
public final class HearthwrightClientCommands {
    private HearthwrightClientCommands() {}

    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(
                Commands.literal("hearthwright")
                        .then(Commands.literal("physics_status").executes(ctx -> {
                            Minecraft mc=Minecraft.getInstance();
                            if(mc.player==null)return 0;
                            var provider=dev.yucktheslime.tensurahearthwright.compat.UnifiedPhysicsCompat.getPhysicsProviderId();
                            mc.player.displayClientMessage(Component.literal("[Hearthwright] provider="+provider+"; rendered vertex counts and peak model-pixel movement since login:"),false);
                            for(String mode:new String[]{"og_mca","toi","hearthwright"}) {
                                long vertices=dev.yucktheslime.tensurahearthwright.client.body.physics.PhysicsDrawDiagnostics.changedVertices(mode);
                                float peak=dev.yucktheslime.tensurahearthwright.client.body.physics.PhysicsDrawDiagnostics.peakPixels(mode);
                                boolean covered=dev.yucktheslime.tensurahearthwright.compat.UnifiedPhysicsCompat.isModeCovered(mode);
                                mc.player.displayClientMessage(Component.literal(String.format(java.util.Locale.ROOT,"%s: covered=%s, changedVertices=%d, peak=%.3fpx",mode,covered,vertices,peak)),false);
                            }
                            return 1;
                        }))
                        .then(Commands.literal("body").executes(ctx -> {
                            Minecraft mc = Minecraft.getInstance();
                            if (mc.player == null) return 0;
                            LivingEntity target = mc.player;
                            if (mc.hitResult instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity hit) {
                                target = hit;
                            }
                            if (target != mc.player && !dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerEditAccess.holdsEditor(mc.player)) {
                                mc.player.displayClientMessage(Component.literal("[Hearthwright] To change somebody else, hold MCA's Villager Editor."), false);
                                return 0;
                            }
                            if (!HearthwrightAgeGate.isShapeableAdult(target)) {
                                mc.player.displayClientMessage(
                                        Component.literal("[Hearthwright] Body editor is available for adult entities only."),
                                        false);
                                return 0;
                            }
                            final LivingEntity finalTarget = target;
                            mc.execute(() -> mc.setScreen(new HearthwrightBodyEditorScreen(finalTarget)));
                            return 1;
                        }))
        );
    }
}
