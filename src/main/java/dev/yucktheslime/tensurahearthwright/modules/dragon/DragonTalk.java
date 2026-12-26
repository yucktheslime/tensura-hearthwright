package dev.yucktheslime.tensurahearthwright.modules.dragon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.social.SmallTalk;
import dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload;
import dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload.Answer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Talking to a dragon that has taken human form, one of ours or one of Ice and Fire's. Uses the window of the stories; the server decides everything. */
public final class DragonTalk {
    private static final String PREFIX = "dragon:";
    private static final double REACH = 8;

    private DragonTalk() {}

    private static boolean person(LivingEntity e) { return e instanceof TrueDragonEntity t ? t.isHumanoidForm() && !t.isChangingForm() : IafPerson.is(e); }

    private static UUID owner(LivingEntity e) {
        return e instanceof TrueDragonEntity t ? t.isPactBound() ? t.ensureIdentityAttachment().ownerUuidParsed().orElse(null) : null : IafWyvernAscension.realOwner(e);
    }

    /** Which voice it has. */
    static String voice(LivingEntity e) {
        String kind = e instanceof TrueDragonEntity t ? t.getSpecies() : DragonState.species(e) == null ? "elemental" : DragonState.species(e).affinity;
        if (kind.startsWith("elemental_")) kind = kind.substring("elemental_".length());
        return switch (kind) {
            case "storm", "frost", "scorch", "wind", "sky", "earth", "water", "chaos" -> kind;
            default -> "elemental";
        };
    }

    private static MutableComponent text(String key, Object... args) { return Component.translatable("talk." + TensuraHearthwrightMod.MOD_ID + ".dragon." + key, args); }

    private static boolean ready(ServerPlayer p, LivingEntity e) {
        return e != null && e.isAlive() && !p.isSpectator() && e.level() == p.level() && person(e) && p.distanceToSqr(e) <= REACH * REACH;
    }

    private static boolean fighting(LivingEntity e) { return e instanceof Mob m && m.getTarget() != null; }

    /** The player clicked it. */
    public static void open(ServerPlayer p, LivingEntity e) {
        if (!ready(p, e)) return;
        if (fighting(e)) {
            p.displayClientMessage(text("busy", e.getDisplayName()).withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (e instanceof Mob m) m.getNavigation().stop();
        e.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, p.getEyePosition());
        say(p, e, p.getUUID().equals(owner(e)) ? "hello_owner" : "hello");
    }

    private static void say(ServerPlayer p, LivingEntity e, String node) {
        say(p, e, node, node.startsWith("hello_owner") || node.equals("bond") || node.equals("no_room")
            ? text(node, p.getGameProfile().getName()) : text(voice(e) + "." + node, e.getDisplayName()));
    }

    private static void say(ServerPlayer p, LivingEntity e, String node, Component line) {
        boolean mine = p.getUUID().equals(owner(e)), wild = owner(e) == null, ours = e instanceof TrueDragonEntity;
        List<Answer> answers = new ArrayList<>();
        SmallTalk.add(answers, voice(e), e);
        if (!node.equals("who")) answers.add(answer("who"));
        if (!node.equals("why")) answers.add(answer("why"));
        if (ours && wild && !node.equals("bond")) answers.add(answer("bond"));
        if (ours && wild) answers.add(answer("fight"));
        if (mine) answers.add(answer("change"));
        answers.add(answer("bye"));
        PacketDistributor.sendToPlayer(p, new StoryTalkPayload(PREFIX + e.getId(), node, e.getId(), e.getDisplayName(), line, answers));
    }

    private static Answer answer(String id) { return new Answer(id, text("answer." + id), text("answer." + id + ".hint")); }

    /** True when the answer was meant for a dragon. Checked all over again: the client only sends a wish. */
    public static boolean answer(ServerPlayer p, String story, String choice) {
        if (!story.startsWith(PREFIX)) return false;
        LivingEntity e;
        try { e = p.level().getEntity(Integer.parseInt(story.substring(PREFIX.length()))) instanceof LivingEntity l ? l : null; }
        catch (NumberFormatException x) { return true; }
        if (choice.isEmpty()) return true; // the window was closed
        if (choice.equals("bye") || !ready(p, e) || fighting(e)) { close(p); return true; }
        switch (choice) {
            case "who", "why" -> say(p, e, choice);
            case "bond" -> { if (e instanceof TrueDragonEntity && owner(e) == null) say(p, e, "bond"); else close(p); }
            case "fight" -> {
                close(p);
                if (e instanceof TrueDragonEntity dragon && !dragon.isPactBound() && !p.isCreative()) {
                    p.sendSystemMessage(Component.literal("<").append(e.getDisplayName()).append("> ").append(text(voice(e) + ".fight")));
                    dragon.triggerFormShift(false);
                    dragon.setTarget(p);
                }
            }
            case "change" -> {
                boolean done = p.getUUID().equals(owner(e)) && (e instanceof TrueDragonEntity dragon ? dragon.triggerFormShift(false).success()
                    : DragonHumanizationService.requestForm(e, p, false).success());
                if (done) close(p); else say(p, e, "no_room");
            }
            default -> {
                Component line = SmallTalk.reply(voice(e), e, choice, p.getGameProfile().getName());
                if (line == null) close(p); else say(p, e, choice, line);
            }
        }
        return true;
    }

    private static void close(ServerPlayer p) { PacketDistributor.sendToPlayer(p, StoryTalkPayload.CLOSE); }
}
