package dev.yucktheslime.tensurahearthwright.compat.learned;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * What a player sees and hears of a villager learning spells. The villager speaks in chat, the way MCA villagers do. Right-click one you named,
 * villager or monster, with a scroll to teach it, or with a spell book to ask what they know. MCA's own menu, and everything the ledger decides, stay as they are.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class SpellTeachingTalk {
    private static final String KEY = "spelltalk.tensura_hearthwright.";
    /** So a villager doesn't say the same refusal at every cast. */
    private static final int REFUSAL_PAUSE = 1200;
    private static final Map<LivingEntity, Long> REFUSED = new WeakHashMap<>();

    private SpellTeachingTalk() {}

    static void afterLesson(LivingEntity who, ServerPlayer teacher, String spell, int before, boolean learned) {
        if (learned) { celebrate(who, teacher, spell, "learned"); return; }
        int now = SpellLearningLedger.studied(who, teacher.getUUID(), spell);
        if (now > before) { say(teacher, who, "watching", ChatFormatting.AQUA, name(spell), now, SpellLearningLedger.WITNESSES); return; }
        if (SpellLearningLedger.learnedLevel(who, spell) == 0 && SpellLearningLedger.getLearnedSpellIds(who).size() >= SpellLearningLedger.MAX_LEARNED) refuse(teacher, who, "full");
    }

    /** Villagers close by who watch a cast but can't learn from this player say why, now and then. */
    static void refusals(ServerPlayer caster, String spell) {
        for (Mob m : caster.level().getEntitiesOfClass(Mob.class, caster.getBoundingBox().inflate(6), e -> e.isAlive() && McaBridge.isMcaVillager(e) && e.hasLineOfSight(caster))) {
            String why = reason(m, caster);
            if (why != null && !why.equals("unnamed")) refuse(caster, m, why);
        }
    }

    static void foundScroll(LivingEntity who, UUID namer, String spell) {
        ServerPlayer master = namer == null || who.getServer() == null ? null : who.getServer().getPlayerList().getPlayer(namer);
        celebrate(who, master, spell, "found");
    }

    /** Null when this villager may learn from this player. */
    private static String reason(LivingEntity who, ServerPlayer player) {
        if (!SpellLearningEvents.adultMca(who)) return "too_young";
        UUID namer = SpellLearningEvents.teacherOf(who);
        return namer == null ? "unnamed" : namer.equals(player.getUUID()) ? null : "other_master";
    }

    /** Clicks this class already answered, so their second half doesn't also make a Tensura monster sit or open something. */
    private static final Map<ServerPlayer, Long> ANSWERED = new WeakHashMap<>();

    /** MCA opens its menu from this first half of a click and never lets the second half through, so it has to be caught here. */
    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteractSpecific event) {
        ItemStack stack = event.getItemStack();
        if (event.getEntity().isShiftKeyDown() || event.getHand() != InteractionHand.MAIN_HAND || !(event.getTarget() instanceof LivingEntity who)) return;
        boolean scroll = SpellLearningEvents.isNativeScroll(stack), book = !scroll && SpellLearningEvents.isNativeSpellbook(stack);
        if (!scroll && !book) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            if (McaBridge.isMcaVillager(who)) accept(event); // the server decides; this only keeps the client quiet
            return;
        }
        if (book) {
            if (!SpellLearningEvents.enabled() || !SpellLearningEvents.isRecognizedSocialStudent(who)) return;
            String why = reason(who, player);
            if (why == null) tellKnown(player, who); else say(player, who, why, ChatFormatting.GRAY);
        } else {
            var lesson = SpellLearningEvents.teachFromScroll(player, who, event.getHand());
            switch (lesson.result()) {
                case NOT_APPLICABLE -> { return; }
                case INELIGIBLE -> say(player, who, "too_young", ChatFormatting.GRAY);
                case UNNAMED -> say(player, who, "unnamed", ChatFormatting.GRAY);
                case OTHER_MASTER -> say(player, who, "other_master", ChatFormatting.GRAY);
                case UNREADABLE -> say(player, who, "unreadable", ChatFormatting.GRAY);
                case FORBIDDEN -> say(player, who, "forbidden", ChatFormatting.GRAY);
                case ALREADY_KNOWN -> say(player, who, "already", ChatFormatting.GRAY, name(lesson.spellId()));
                case FULL -> say(player, who, "full", ChatFormatting.GRAY);
                case LEARNED -> celebrate(who, player, lesson.spellId(), "learned");
            }
        }
        accept(event);
        ANSWERED.put(player, player.level().getGameTime());
    }

    private static void accept(PlayerInteractEvent.EntityInteractSpecific event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    @SubscribeEvent
    public static void onSecondHalf(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Long when = ANSWERED.get(player);
        if (when == null || player.level().getGameTime() - when > 1) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static void tellKnown(ServerPlayer player, LivingEntity who) {
        List<String> known = SpellLearningLedger.getLearnedSpellIds(who);
        if (known.isEmpty()) { say(player, who, "knows_none", ChatFormatting.GRAY); return; }
        MutableComponent list = Component.empty();
        for (int i = 0; i < known.size(); i++) {
            if (i > 0) list.append(", ");
            list.append(name(known.get(i))).append(" " + SpellLearningLedger.learnedLevel(who, known.get(i)));
        }
        say(player, who, "knows", ChatFormatting.AQUA, list);
    }

    private static void celebrate(LivingEntity who, ServerPlayer hears, String spell, String line) {
        if (who.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.ENCHANT, who.getX(), who.getY() + 1.6, who.getZ(), 60, 0.4, 0.6, 0.4, 0.6);
            level.playSound(null, who.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.6f, 1.5f);
        }
        if (hears != null) say(hears, who, line, ChatFormatting.GOLD, name(spell));
    }

    private static void refuse(ServerPlayer player, LivingEntity who, String why) {
        long now = who.level().getGameTime();
        Long last = REFUSED.get(who);
        if (last != null && now >= last && now - last < REFUSAL_PAUSE) return;
        REFUSED.put(who, now);
        say(player, who, why, ChatFormatting.GRAY);
    }

    private static void say(ServerPlayer player, LivingEntity who, String line, ChatFormatting color, Object... with) {
        player.sendSystemMessage(Component.empty().append(who.getDisplayName()).append(": ").append(Component.translatable(KEY + line, with).withStyle(color)));
    }

    /** Iron's Spells names its spells spell.(mod).(id). */
    private static Component name(String spell) {
        int at = spell.indexOf(':');
        return Component.translatable("spell." + spell.substring(0, at) + "." + spell.substring(at + 1));
    }
}
