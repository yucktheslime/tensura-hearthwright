package dev.yucktheslime.tensurahearthwright.modules.roleplay;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

public final class RoleplayEvents {
    @SubscribeEvent public static void reload(AddReloadListenerEvent event){McaAddonRoleplayBridge.prepareNativeEvents();event.addListener(new RoleplayCatalog());}
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST) public static void death(LivingDeathEvent event){
        if(!McaAddonRoleplayBridge.useStandaloneQuestEngine())return;
        if(event.getSource().getEntity() instanceof ServerPlayer player && event.getEntity()!=player)
            RoleplaySavedData.get(player.serverLevel()).recordKill(player.getUUID(),BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType()).toString());
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer player)RoleplayDialogueService.clear(player);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){RoleplayDialogueService.clear(event.getServer());}
    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        // Pilot/admin hook; the future event scheduler uses the same world-local binding service.
        event.getDispatcher().register(Commands.literal("hearthwright_roleplay").requires(s->s.hasPermission(2))
            .then(Commands.literal("offer").then(Commands.argument("npc",EntityArgument.entity())
                .then(Commands.argument("tree",StringArgumentType.word()).suggests((ctx,b)->{
                    RoleplayCatalog.ids().forEach(b::suggest);return b.buildFuture();
                }).executes(ctx->{
                    var npc=EntityArgument.getEntity(ctx,"npc");
                    String tree=StringArgumentType.getString(ctx,"tree");
                    if(!(npc instanceof Mob mob)||mob.isBaby()||!npc.isAlive()||!McaBridge.isMcaVillagerAdult(npc)||RoleplayCatalog.get(tree)==null
                            || !(npc.level() instanceof net.minecraft.server.level.ServerLevel level)
                            || !RoleplaySavedData.get(level).canBind(npc.getUUID(),tree)){
                        ctx.getSource().sendFailure(Component.literal("Invalid NPC/tree or binding unavailable."));return 0;
                    }
                    if(McaAddonRoleplayBridge.questsInstalled()){
                        if(!"watch_patrol".equals(tree)){
                            ctx.getSource().sendFailure(Component.literal("This tree has no native quest adapter yet."));return 0;
                        }
                        NativePatrolPublication status=McaAddonRoleplayBridge.publishPatrolRequest(level,npc,ctx.getSource().getEntity() instanceof ServerPlayer p ? p.getUUID():null);
                        if(!status.accepted()){
                            ctx.getSource().sendFailure(Component.literal(status.message()));return 0;
                        }
                        if(!RoleplaySavedData.get(level).bind(npc.getUUID(),tree)){
                            ctx.getSource().sendFailure(Component.literal("Native request submitted, but local binding failed; inspect native quests before retrying."));return 0;
                        }
                        ctx.getSource().sendSuccess(()->Component.literal(status.message()),false);return 1;
                    }
                    if(!McaAddonRoleplayBridge.useStandaloneQuestEngine()){
                        ctx.getSource().sendFailure(Component.literal("Conversations is installed without native Quests. This pilot has no active quest route."));return 0;
                    }
                    if(!RoleplaySavedData.get(level).bind(npc.getUUID(),tree)){
                        ctx.getSource().sendFailure(Component.literal("Binding unavailable."));return 0;
                    }
                    ctx.getSource().sendSuccess(()->Component.literal("Bound standalone roleplay event: "+tree),false);return 1;
                })))));
    }
}
