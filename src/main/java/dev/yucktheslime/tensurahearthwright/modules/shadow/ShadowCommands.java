package dev.yucktheslime.tensurahearthwright.modules.shadow;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.List;
import java.util.function.Function;

/** /hearthwright slime is for every slime player, /hearthwright shadow for operators who want to look at the hidden path without waiting for it. */
public final class ShadowCommands {
    private ShadowCommands() {}

    public static LiteralArgumentBuilder<CommandSourceStack> slime() {
        return Commands.literal("slime")
            .then(Commands.literal("color").executes(c -> own(c.getSource(), p -> {
                if (ShadowSlime.of(p).color() >= 0) return ShadowSlime.text("color.already");
                ShadowSlime.askColor(p);
                return null;
            })))
            .then(Commands.literal("form").executes(c -> own(c.getSource(), p -> {
                if (ShadowSlime.of(p).color() < 0) ShadowSlime.askColor(p);
                else SlimeForm.toggle(p);
                return null;
            })))
            .then(Commands.literal("unseal").executes(c -> own(c.getSource(), p -> unseal(p, false)))
                .then(Commands.literal("yes").executes(c -> own(c.getSource(), p -> unseal(p, true)))));
    }

    /** Off again without a question, on only after it was said what it does. */
    private static Component unseal(ServerPlayer p, boolean sure) {
        ShadowState s = ShadowSlime.of(p);
        if (!s.has(ShadowRules.WHOLE)) return ShadowSlime.text("sleeps");
        if (s.unsealed()) {
            ShadowSlime.set(p, s.withUnsealed(false));
            return ShadowSlime.text("sealed");
        }
        if (!SuperPatchConfig.SHADOW_UNSEALED.get()) return ShadowSlime.text("unseal.forbidden");
        if (!sure) return ShadowSlime.text("unseal.ask");
        ShadowSlime.set(p, s.withUnsealed(true));
        return ShadowSlime.text("unsealed");
    }

    private static int own(CommandSourceStack source, Function<ServerPlayer, Component> what) throws CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        Component answer = TensuraBridge.isSlimeRace(p) ? what.apply(p) : ShadowSlime.text("not_slime");
        if (answer != null) p.sendSystemMessage(answer);
        return 1;
    }

    public static LiteralArgumentBuilder<CommandSourceStack> shadow() {
        return Commands.literal("shadow").requires(s -> s.hasPermission(2))
            .then(each("status", p -> ShadowSlime.text("status", p.getDisplayName(), String.valueOf(ShadowSlime.of(p)))))
            .then(each("slime", p -> { // a fresh black slime, instead of whatever they were
                if (!ShadowLink.now.rebirth(p)) return ShadowSlime.text("not_possible");
                ShadowSlime.set(p, ShadowState.NEW.withColor(ShadowRules.BLACK).withSlime(true));
                SlimeForm.refresh(p);
                return ShadowSlime.text("reborn", p.getDisplayName());
            }))
            .then(each("awaken", p -> {
                if (!TensuraBridge.isSlimeRace(p)) return ShadowSlime.text("not_slime.op", p.getDisplayName());
                ShadowState s = ShadowSlime.of(p);
                if (s.awake() || s.choosing()) return ShadowSlime.text("not_possible");
                ShadowSlime.set(p, s.withColor(ShadowRules.BLACK));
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
            }));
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
