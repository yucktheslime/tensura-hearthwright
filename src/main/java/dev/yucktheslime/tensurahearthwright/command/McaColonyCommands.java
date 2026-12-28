package dev.yucktheslime.tensurahearthwright.command;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.NativeMcaColonyJobs;
import dev.yucktheslime.tensurahearthwright.compat.NativeMineColoniesWorkOrders;
import dev.yucktheslime.tensurahearthwright.modules.evolution.NpcProgression;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Administrative pilot entry point; all assignments also require real MineColonies permissions. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class McaColonyCommands {
    private McaColonyCommands(){}
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        if(!NativeMcaColonyJobs.available())return;
        var root=Commands.literal("mca-colony").requires(s->s.hasPermission(2));
        var choices=Commands.argument("hut",BlockPosArgument.blockPos());
        for(var w:NativeMcaColonyJobs.Work.values()){
            choices.then(Commands.literal(w.name().toLowerCase(java.util.Locale.ROOT)).executes(c->{
                var who=EntityArgument.getEntity(c,"worker");
                var player=c.getSource().getPlayerOrException();
                boolean result=who instanceof LivingEntity npc&&NativeMcaColonyJobs.assign(player,npc,BlockPosArgument.getLoadedBlockPos(c,"hut"),w);
                c.getSource().sendSuccess(()->Component.literal(result?"Assigned actual MCA worker to colony workplace.":"Assignment rejected: nearby adult MCA, built matching hut, free chore and native permissions required."),false);
                return result?1:0;
            }));
        }
        root.then(Commands.literal("assign").then(Commands.argument("worker",EntityArgument.entity()).then(choices)));
        root.then(Commands.literal("builder").then(Commands.argument("worker",EntityArgument.entity()).then(Commands.argument("hut",BlockPosArgument.blockPos()).then(Commands.argument("order",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1)).executes(c->{
            var e=EntityArgument.getEntity(c,"worker");
            boolean ok=e instanceof LivingEntity npc&&dev.yucktheslime.tensurahearthwright.compat.NativeMcaBuilderJobs.assign(c.getSource().getPlayerOrException(),npc,BlockPosArgument.getLoadedBlockPos(c,"hut"),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"order"));
            c.getSource().sendSuccess(()->Component.literal(ok?"MCA builder assigned to actual work order (standard-block construction pilot).":"Builder assignment rejected: verify vacant builder hut (or level-0 own initial build), valid unclaimed native order, nearby MCA adult and permissions."),false);return ok?1:0;
        })))));
        root.then(Commands.literal("builder-auto").then(Commands.argument("worker",EntityArgument.entity()).then(Commands.argument("hut",BlockPosArgument.blockPos()).then(Commands.argument("order",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1)).executes(c->{
            var e=EntityArgument.getEntity(c,"worker");
            boolean ok=e instanceof LivingEntity npc&&dev.yucktheslime.tensurahearthwright.compat.NativeMcaBuilderJobs.assignAuto(c.getSource().getPlayerOrException(),npc,BlockPosArgument.getLoadedBlockPos(c,"hut"),com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"order"));
            c.getSource().sendSuccess(()->Component.literal(ok?"MCA automatic builder assigned: after actual verified completion, will claim eligible native orders from this hut.":"Automatic builder rejected: valid native order, authorized nearby MCA adult and matching builder hut required."),false);return ok?1:0;
        })))));
        root.then(Commands.literal("miner").then(Commands.argument("worker",EntityArgument.entity()).then(Commands.argument("hut",BlockPosArgument.blockPos()).then(Commands.argument("ore",BlockPosArgument.blockPos()).executes(c->{
            var e=EntityArgument.getEntity(c,"worker");
            boolean ok=e instanceof LivingEntity npc&&dev.yucktheslime.tensurahearthwright.compat.NativeMcaMinerJobs.assign(c.getSource().getPlayerOrException(),npc,BlockPosArgument.getLoadedBlockPos(c,"hut"),BlockPosArgument.getLoadedBlockPos(c,"ore"));
            c.getSource().sendSuccess(()->Component.literal(ok?"MCA miner assigned to the marked ore at a native mine.":"Miner assignment rejected: built vacant miner hut, authorized ore within its shaft bounds and nearby free MCA adult required."),false);return ok?1:0;
        })))));
        root.then(Commands.literal("guard").then(Commands.argument("worker",EntityArgument.entity()).then(Commands.argument("hut",BlockPosArgument.blockPos()).executes(c->{
            var e=EntityArgument.getEntity(c,"worker");
            boolean ok=e instanceof LivingEntity npc&&dev.yucktheslime.tensurahearthwright.compat.NativeMcaGuardJobs.assign(c.getSource().getPlayerOrException(),npc,BlockPosArgument.getLoadedBlockPos(c,"hut"));
            c.getSource().sendSuccess(()->Component.literal(ok?"MCA guard assigned to the real native guard workplace.":"Guard rejected: built vacant tower, nearby free adult MCA and native MANAGE_HUTS permission required."),false);return ok?1:0;
        }))));
        root.then(Commands.literal("release").then(Commands.argument("worker",EntityArgument.entity()).executes(c->{
            var e=EntityArgument.getEntity(c,"worker");
            boolean ok=e instanceof LivingEntity npc&&(NativeMcaColonyJobs.release(c.getSource().getPlayerOrException(),npc)||dev.yucktheslime.tensurahearthwright.compat.NativeMcaBuilderJobs.release(c.getSource().getPlayerOrException(),npc)||dev.yucktheslime.tensurahearthwright.compat.NativeMcaMinerJobs.release(c.getSource().getPlayerOrException(),npc)||dev.yucktheslime.tensurahearthwright.compat.NativeMcaGuardJobs.release(c.getSource().getPlayerOrException(),npc));
            c.getSource().sendSuccess(()->Component.literal(ok?"MCA colony assignment released.":"No matching assignment."),false);return ok?1:0;
        })));
        root.then(Commands.literal("orders").then(Commands.argument("worker",EntityArgument.entity()).executes(c->{
            var e=EntityArgument.getEntity(c,"worker");if(!(e instanceof LivingEntity npc))return 0;
            var orders=NativeMineColoniesWorkOrders.available(c.getSource().getPlayerOrException(),npc);
            c.getSource().sendSuccess(()->Component.literal(orders.isEmpty()?"No authorized valid native colony work orders.": "Native orders (read-only): "+orders),false);
            return orders.size();
        })));
        root.then(Commands.literal("mastery").then(Commands.argument("worker",EntityArgument.entity()).executes(c->{
            var e=EntityArgument.getEntity(c,"worker");if(!(e instanceof LivingEntity npc))return 0;
            var b=new StringBuilder("Hidden MCA job mastery: ");for(var job:NpcProgression.Job.values())b.append(job).append('=').append(NpcProgression.workLevel(npc,job)).append(' ');
            c.getSource().sendSuccess(()->Component.literal(b.toString()),false);return 1;
        })));
        event.getDispatcher().register(Commands.literal("hearthwright").then(root));
    }
}
