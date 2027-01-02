package dev.yucktheslime.tensurahearthwright.modules.shadow;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.ShadowDestruction;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * /hearthwright slime is for every slime player. /hearthwright shadow is for operators: to look at the hidden path without waiting for it, and to say how
 * strong an Atomic is and what it may destroy. Without a value the settings only tell what they are.
 */
public final class ShadowCommands {
    private ShadowCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> slime() {
        return Commands.literal("slime")
            .then(Commands.literal("support").executes(c -> {
                ServerPlayer p=c.getSource().getPlayerOrException();
                return BackgroundSupport.select(p) ? 1 : 0;
            }))
            .then(Commands.literal("color").executes(c -> own(c.getSource(), p -> {
                if (ShadowSlime.of(p).color() >= 0) return ShadowSlime.text("color.already");
                ShadowSlime.askColor(p);
                return null;
            })))
            .then(Commands.literal("form").executes(c -> own(c.getSource(), p -> {
                if (ShadowSlime.of(p).color() < 0) ShadowSlime.askColor(p);
                else SlimeForm.toggle(p);
                return null;
            })));
    }

    private static int own(CommandSourceStack source, Function<ServerPlayer, Component> what) throws CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        Component answer = TensuraBridge.isSlimeRace(p) ? what.apply(p) : ShadowSlime.text("not_slime");
        if (answer != null) p.sendSystemMessage(answer);
        return 1;
    }

    public static LiteralArgumentBuilder<CommandSourceStack> shadow() {
        return Commands.literal("shadow").requires(s -> s.hasPermission(2))
            .then(Commands.literal("claim").executes(c -> {
                ServerPlayer p=c.getSource().getPlayerOrException();
                boolean ok=ShadowSlime.claimCover(p);
                p.sendSystemMessage(ShadowSlime.text(ok?"owner.claimed":"owner.unavailable"));
                return ok?1:0;
            }))
            .then(each("status", p -> ShadowSlime.text("status", p.getDisplayName(), String.valueOf(ShadowSlime.of(p)))))
            .then(each("slime", p -> { // a fresh black slime, instead of whatever they were
                if (ShadowSlime.quarantined(p) || !ShadowLink.now.rebirth(p)) return ShadowSlime.text("not_possible");
                ShadowSlime.set(p, ShadowSlime.of(p).withColor(ShadowRules.BLACK).withSlime(true));
                SlimeForm.refresh(p);
                return ShadowSlime.text("reborn", p.getDisplayName());
            }))
            .then(each("awaken", p -> {
                if (!TensuraBridge.isSlimeRace(p)) return ShadowSlime.text("not_slime.op", p.getDisplayName());
                ShadowState s = ShadowSlime.of(p);
                if(!s.knowsHumanBody())return ShadowSlime.text("body.locked");
                if (s.awake() || s.choosing() || !ShadowSlime.claimCover(p)) return ShadowSlime.text("not_possible");
                ShadowSlime.begin(p);
                return ShadowSlime.text("woken", p.getDisplayName());
            }))
            .then(each("grow", p -> {
                int before = ShadowSlime.of(p).growth();
                ShadowSlime.ripen(p, "");
                return ShadowSlime.of(p).growth() > before ? ShadowSlime.text("status", p.getDisplayName(), String.valueOf(ShadowSlime.of(p))) : ShadowSlime.text("not_possible");
            }))
            .then(each("reset", p -> {
                ShadowSlime.reset(p);
                return ShadowSlime.text("reset", p.getDisplayName());
            }))
            .then(destruction())
            .then(setting("power", DoubleArgumentType.doubleArg(0.1, 100), Double.class, SuperPatchConfig.SHADOW_POWER))
            .then(setting("crater", IntegerArgumentType.integer(3, 32), Integer.class, SuperPatchConfig.SHADOW_ATOMIC_SIZE))
            .then(setting("box", IntegerArgumentType.integer(8, 32), Integer.class, SuperPatchConfig.SHADOW_BOX))
            .then(setting("release", IntegerArgumentType.integer(24, 256), Integer.class, SuperPatchConfig.SHADOW_BIOME_SIZE))
            .then(setting("world_buster", IntegerArgumentType.integer(24, 256), Integer.class, SuperPatchConfig.SHADOW_WORLD_SIZE))
            .then(setting("almighty", IntegerArgumentType.integer(24, 256), Integer.class, SuperPatchConfig.SHADOW_GALAXY_SIZE))
            .then(setting("words", BoolArgumentType.bool(), Boolean.class, SuperPatchConfig.SHADOW_WORDS));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> destruction() {
        return Commands.literal("destruction").then(destruction("atomic", SuperPatchConfig.SHADOW_DESTRUCTION)).then(destruction("release", SuperPatchConfig.SHADOW_RELEASE_DESTRUCTION)).then(destruction("world_buster", SuperPatchConfig.SHADOW_WORLD_DESTRUCTION));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> destruction(String strike, ModConfigSpec.EnumValue<ShadowDestruction> value) {
        LiteralArgumentBuilder<CommandSourceStack> all = Commands.literal(strike).executes(c -> tell(c.getSource(), strike, value.get()));
        for (ShadowDestruction d : ShadowDestruction.values()) all.then(Commands.literal(d.name().toLowerCase(Locale.ROOT)).executes(c -> {
            keep(value, d);
            return tell(c.getSource(), strike, d);
        }));
        return all;
    }

    private static int tell(CommandSourceStack source, String strike, ShadowDestruction d) {
        source.sendSuccess(() -> ShadowSlime.text("destruction." + d.name().toLowerCase(Locale.ROOT), Component.translatable("tensura_hearthwright.skill.mode.shadow_slime." + (strike.equals("release") ? "all_range_release" : strike))), true);
        return 1;
    }

    private static <T> LiteralArgumentBuilder<CommandSourceStack> setting(String name, ArgumentType<T> kind, Class<T> type, ModConfigSpec.ConfigValue<T> value) {
        return Commands.literal(name).executes(c -> tell(c.getSource(), name, String.valueOf(value.get())))
            .then(Commands.argument("value", kind).executes(c -> {
                keep(value, c.getArgument("value", type));
                return tell(c.getSource(), name, String.valueOf(value.get()));
            }));
    }

    /** Counts at once and is still there after a restart. */
    private static <T> void keep(ModConfigSpec.ConfigValue<T> value, T now) {
        value.set(now);
        SuperPatchConfig.SPEC.save();
    }

    private static int tell(CommandSourceStack source, String name, String now) {
        source.sendSuccess(() -> ShadowSlime.text("setting." + name, now), true);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> each(String name, Function<ServerPlayer, Component> what) {
        return Commands.literal(name).executes(c -> all(c.getSource(), List.of(c.getSource().getPlayerOrException()), what))
            .then(Commands.argument("players", EntityArgument.players()).executes(c -> all(c.getSource(), EntityArgument.getPlayers(c, "players"), what)));
    }

    private static int all(CommandSourceStack source, Collection<ServerPlayer> players, Function<ServerPlayer, Component> what) {
        for (ServerPlayer p : players) {
            Component answer = what.apply(p);
            source.sendSuccess(() -> answer, true);
        }
        return players.size();
    }
}
