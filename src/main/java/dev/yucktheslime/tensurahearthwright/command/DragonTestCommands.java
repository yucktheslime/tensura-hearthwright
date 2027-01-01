package dev.yucktheslime.tensurahearthwright.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationService;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonLife;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonThrones;
import dev.yucktheslime.tensurahearthwright.modules.dragon.IafWyvernAscension;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Comparator;
import java.util.function.Predicate;

/**
 * For testing, operators only. They work on the nearest dragon within 48 blocks:
 * /hearthwright dragon ascend, /hearthwright dragon person, /hearthwright dragon thrones, /hearthwright dragon thrones clear (kind)
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class DragonTestCommands {
    private DragonTestCommands() {}

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hearthwright").then(Commands.literal("dragon").requires(s -> s.hasPermission(2))
            .then(Commands.literal("ascend").executes(c -> ascend(c.getSource())))
            .then(Commands.literal("person").executes(c -> person(c.getSource())))
            .then(Commands.literal("thrones").executes(c -> thrones(c.getSource()))
                .then(Commands.literal("clear").then(Commands.argument("kind", StringArgumentType.word())
                    .executes(c -> clear(c.getSource(), StringArgumentType.getString(c, "kind"))))))));
    }

    private static LivingEntity nearest(CommandSourceStack s, Predicate<LivingEntity> which) {
        return s.getLevel().getEntitiesOfClass(LivingEntity.class, new AABB(s.getPosition(), s.getPosition()).inflate(48), e -> e.isAlive() && which.test(e))
            .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(s.getPosition()))).orElse(null);
    }

    private static int say(CommandSourceStack s, String text, boolean good) {
        Component line = Component.literal("[Hearthwright] " + text);
        if (good) s.sendSuccess(() -> line, true); else s.sendFailure(line);
        return good ? 1 : 0;
    }

    private static int ascend(CommandSourceStack s) {
        LivingEntity e = nearest(s, x -> IafWyvernAscension.isIafWyvern(x) && !IafWyvernAscension.permanentlyAscended(x));
        if (e == null) return say(s, "No Ice and Fire dragon close by that isn't a True Dragon yet.", false);
        String why = IafWyvernAscension.ascendForTesting(e);
        return say(s, why == null ? "It grew to stage 5 and became a True Dragon." : why, why == null);
    }

    private static int person(CommandSourceStack s) {
        LivingEntity e = nearest(s, DragonHumanizationService::supported);
        if (e == null) return say(s, "No dragon close by.", false);
        boolean human = !DragonLife.isPerson(e);
        if (human) DragonHumanizationService.letShapeItself(e);
        if (DragonHumanizationService.changeByItself(e, human)) return say(s, human ? "It takes human form." : "It returns to its dragon form.", true);
        return say(s, !human ? "It needs more open space to turn back."
            : IafWyvernAscension.isIafWyvern(e) && !IafWyvernAscension.permanentlyAscended(e) ? "It has to become a True Dragon first: /hearthwright dragon ascend"
            : "It can't change now. Nobody may ride it, and its owner has to have its trust.", false);
    }

    private static int thrones(CommandSourceStack s) {
        var all = DragonThrones.get(s.getLevel()).seats();
        if (all.isEmpty()) return say(s, "No True Dragon is alive in this world.", true);
        all.forEach((kind, seat) -> say(s, kind + ": " + seat.name(), true));
        return all.size();
    }

    private static int clear(CommandSourceStack s, String kind) {
        boolean gone = DragonThrones.get(s.getLevel()).clear(kind);
        return say(s, gone ? "There may be a new " + kind + " True Dragon now." : "Nobody holds " + kind + ".", gone);
    }
}
