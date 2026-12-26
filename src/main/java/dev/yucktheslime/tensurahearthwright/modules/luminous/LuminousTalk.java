package dev.yucktheslime.tensurahearthwright.modules.luminous;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.modules.boss.mercy.BossYield;
import dev.yucktheslime.tensurahearthwright.modules.family.BossFamily;
import dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinKingEffects;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationService;
import dev.yucktheslime.tensurahearthwright.modules.social.SmallTalk;
import dev.yucktheslime.tensurahearthwright.modules.social.TensuraSocialCallbackBridge;
import dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload;
import dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload.Answer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Luminous Valentine of the add-on "neb" can be talked to and worshiped. She stays exactly what her mod made her; this only adds a talk in our window,
 * a count of how much a player believes in her, and a slight protection for those who do. Without that mod nothing here ever happens.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class LuminousTalk {
    private static final ResourceLocation WHO = ResourceLocation.fromNamespaceAndPath("tensura_neb", "luminous_valentine");
    private static final String PREFIX = "luminous:";
    private static final double REACH = 8, NEAR = 6, LOST = 28;
    private static final String WITH = "hearthwright_luminous_with";

    private LuminousTalk() {}

    static boolean isHer(Entity e) { return e instanceof Mob && WHO.equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())); }

    private static MutableComponent text(String key, Object... args) { return Component.translatable("talk." + TensuraHearthwrightMod.MOD_ID + ".luminous." + key, args); }

    private static boolean ready(ServerPlayer p, Entity e) {
        return e != null && e.isAlive() && isHer(e) && !p.isSpectator() && e.level() == p.level() && p.distanceToSqr(e) <= REACH * REACH;
    }

    private static boolean fighting(Entity e) { return e instanceof Mob m && m.getTarget() != null && m.getTarget().isAlive(); }

    /** What she takes as an offering, and how much it is worth to her. */
    static int worth(ItemStack stack) {
        if (stack.is(Items.NETHER_STAR)) return 15;
        if (stack.is(Items.DIAMOND) || stack.is(Items.EMERALD) || stack.is(Items.WITHER_ROSE)) return 6;
        return stack.is(ItemTags.FLOWERS) ? 2 : 0;
    }

    /** An empty hand talks, an offering in the hand is given. Sneaking leaves the click to her own mod. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onClick(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || event.getEntity().isShiftKeyDown() || !isHer(event.getTarget())) return;
        ItemStack held = event.getItemStack();
        if (!held.isEmpty() && worth(held) == 0) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getEntity() instanceof ServerPlayer p) open(p, event.getTarget(), held);
    }

    public static void open(ServerPlayer p, Entity e, ItemStack held) {
        if (!ready(p, e)) return;
        if (fighting(e)) {
            p.displayClientMessage(text("busy").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        ((Mob) e).getNavigation().stop();
        e.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, p.getEyePosition());
        if (held.isEmpty()) say(p, e, "hello." + Faith.rank(Faith.of(p)));
        else say(p, e, offer(p, e, held));
    }

    private static void say(ServerPlayer p, Entity e, String node) { say(p, e, node, text(node, p.getGameProfile().getName(), Faith.of(p))); }

    private static void say(ServerPlayer p, Entity e, String node, Component line) {
        List<Answer> answers = new ArrayList<>();
        ItemStack gift = gift(p);
        if (!node.startsWith("offer") && !gift.isEmpty()) answers.add(new Answer("give", text("answer.give", gift.getHoverName()), text("answer.give.hint", worth(gift))));
        answers.add(answer("worship"));
        boolean mine = p.getUUID().equals(with(e));
        answers.add(mine ? answer("stay") : Faith.rank(Faith.of(p)) >= 3 ? answer("follow")
            : new Answer("follow", text("answer.follow.locked").withStyle(ChatFormatting.GRAY), text("answer.follow.locked.hint", Faith.of(p), Faith.CHOSEN)));
        BossFamily.add(answers,p,e);
        SmallTalk.add(answers, "luminous", (Mob) e);
        if (!node.equals("who")) answers.add(answer("who"));
        if (!node.equals("land")) answers.add(answer("land"));
        if (!node.startsWith("faith")) answers.add(answer("faith"));
        if (!node.equals("gifts")) answers.add(answer("gifts"));
        answers.add(answer("bye"));
        PacketDistributor.sendToPlayer(p, new StoryTalkPayload(PREFIX + e.getId(), node, e.getId(), e.getDisplayName(), line, answers));
    }

    private static Answer answer(String id) { return new Answer(id, text("answer." + id), text("answer." + id + ".hint")); }

    /** True when the answer was meant for her. */
    public static boolean answer(ServerPlayer p, String story, String choice) {
        if (!story.startsWith(PREFIX)) return false;
        Entity e;
        try { e = p.level().getEntity(Integer.parseInt(story.substring(PREFIX.length()))); }
        catch (NumberFormatException x) { return true; }
        if (choice.isEmpty()) return true; // the window was closed
        if (choice.equals("bye") || !ready(p, e) || fighting(e)) { PacketDistributor.sendToPlayer(p, StoryTalkPayload.CLOSE); return true; }
        Component family=BossFamily.answer(p,e,choice);
        if(family!=null){say(p,e,"family",family);return true;}
        switch (choice) {
            case "worship" -> say(p, e, worship(p, e));
            case "give" -> {
                ItemStack gift = gift(p);
                say(p, e, gift.isEmpty() ? "gifts" : offer(p, e, gift));
            }
            case "follow" -> say(p, e, follow(p, e));
            case "stay" -> {
                if (p.getUUID().equals(with(e))) part(e);
                say(p, e, "stay");
            }
            case "who", "land", "gifts" -> say(p, e, choice);
            case "faith" -> say(p, e, "faith." + Faith.rank(Faith.of(p)));
            default -> {
                Component line = SmallTalk.reply("luminous", (Mob) e, choice, p.getGameProfile().getName());
                if (line == null) PacketDistributor.sendToPlayer(p, StoryTalkPayload.CLOSE); else say(p, e, choice, line);
            }
        }
        return true;
    }

    static String worship(ServerPlayer p, Entity e) {
        boolean first = Faith.once(p, "worshiped");
        int before = Faith.rank(Faith.of(p));
        if (first) Faith.set(p, Faith.of(p) + 10);
        Faith.bless(p);
        light(p, e);
        return !first ? "worship.again" : Faith.rank(Faith.of(p)) > before ? "risen." + Faith.rank(Faith.of(p)) : "worship";
    }

    private static String offer(ServerPlayer p, Entity e, ItemStack held) {
        if (Faith.done(p, "offered")) return "offer.again"; // nothing is taken
        Faith.once(p, "offered");
        Faith.set(p, Faith.of(p) + worth(held));
        held.consume(1, p);
        light(p, e);
        return "offer";
    }

    /** What is in the hand comes first, otherwise the dearest thing she likes that the player carries. */
    public static ItemStack gift(ServerPlayer p) {
        ItemStack best = p.getMainHandItem();
        if (worth(best) > 0) return best;
        best = ItemStack.EMPTY;
        for (ItemStack stack : p.getInventory().items) if (worth(stack) > (best.isEmpty() ? 0 : worth(best))) best = stack;
        return best;
    }

    // ---- at the side of her chosen ----

    /** With whom she travels, or null. */
    public static UUID with(Entity e) { return e.getPersistentData().hasUUID(WITH) ? e.getPersistentData().getUUID(WITH) : null; }

    private static void part(Entity e) {
        e.getPersistentData().remove(WITH);
        if (e instanceof Mob m) m.getNavigation().stop();
    }

    /** Only her chosen, and only one of them at a time. */
    public static String follow(ServerPlayer p, Entity e) {
        if (Faith.rank(Faith.of(p)) < 3) return "follow.locked";
        UUID other = with(e);
        if (other != null && !other.equals(p.getUUID())) return "follow.taken";
        e.getPersistentData().putUUID(WITH, p.getUUID());
        ((Mob) e).setPersistenceRequired();
        light(p, e);
        return "follow";
    }

    /** Whom she may fight while she travels: monsters, and whoever goes for her or her friend. Never players or somebody's companion. */
    static boolean mayFight(Entity her, UUID friend, LivingEntity foe) {
        if (foe == null || !foe.isAlive() || foe instanceof net.minecraft.world.entity.player.Player || BossYield.yielded(foe)) return false;
        if (foe instanceof net.minecraft.world.entity.OwnableEntity pet && pet.getOwnerUUID() != null) return false;
        return foe instanceof Enemy || foe instanceof Mob m && m.getTarget() != null && (m.getTarget() == her || m.getTarget().getUUID().equals(friend));
    }

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (event.getEntity().tickCount % 10 != 0 || !isHer(event.getEntity()) || !(event.getEntity().level() instanceof ServerLevel level)) return;
        Mob e = (Mob) event.getEntity();
        UUID id = with(e);
        if (id == null) return;
        ServerPlayer friend = level.getServer().getPlayerList().getPlayer(id);
        if (friend != null && Faith.rank(Faith.of(friend)) < 3) { part(e); return; }
        if (e.getTarget() != null && !mayFight(e, id, e.getTarget())) e.setTarget(null);
        if (friend == null || friend.level() != level || !friend.isAlive() || friend.isSpectator()) return;
        LivingEntity foe = friend.getLastHurtByMob() != null && friend.tickCount - friend.getLastHurtByMobTimestamp() < 200 ? friend.getLastHurtByMob()
            : friend.getLastHurtMob() != null && friend.tickCount - friend.getLastHurtMobTimestamp() < 200 ? friend.getLastHurtMob() : null;
        if (e.getTarget() == null && mayFight(e, id, foe) && e.distanceToSqr(foe) < 32 * 32) e.setTarget(foe);
        double far = e.distanceTo(friend);
        if (e.getTarget() != null) return; // she finishes her fight first
        if (far > LOST) BossYield.beside(level, e, friend);
        else if (far > NEAR) e.getNavigation().moveTo(friend, 1.25);
    }

    private static void light(ServerPlayer p, Entity e) {
        ServerLevel level = p.serverLevel();
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12;
            level.sendParticles(ParticleTypes.END_ROD, p.getX() + Math.cos(a) * 0.9, p.getY() + 0.1, p.getZ() + Math.sin(a) * 0.9, 1, 0, 0.35, 0, 0.02);
        }
        level.playSound(null, e.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.2f, 0.7f);
    }

    // ---- peace with those who belong to a believer ----

    /** The player somebody follows: companions, tamed and named ones, dragons with a pact, and villagers walking along. */
    public static UUID master(LivingEntity e) {
        if (e instanceof net.minecraft.world.entity.player.Player) return null;
        UUID id = BossYield.owner(e);
        if (id == null && e instanceof net.minecraft.world.entity.OwnableEntity pet) id = pet.getOwnerUUID();
        if (id == null) id = DragonHumanizationService.owner(e);
        if (id == null) id = TensuraSocialCallbackBridge.permanentOwner(e);
        return id != null ? id : McaBridge.getFollowingPlayerUuid(e).orElse(null);
    }

    private static boolean ofBeliever(LivingEntity e) {
        if (!(e.level() instanceof ServerLevel level) || isHer(e)) return false;
        UUID id = master(e);
        ServerPlayer p = id == null ? null : level.getServer().getPlayerList().getPlayer(id);
        return p != null && Faith.of(p) >= Faith.FOLLOWER;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHerBlow(LivingIncomingDamageEvent event) {
        Entity by = event.getSource().getEntity();
        if (by == null || by == event.getEntity() || event.getEntity().level().isClientSide) return;
        if (isHer(by) && (ofBeliever(event.getEntity()) || event.getEntity() instanceof ServerPlayer p && Faith.of(p) >= Faith.FOLLOWER)
            || isHer(event.getEntity()) && by instanceof LivingEntity l && ofBeliever(l)) event.setCanceled(true);
    }

    /** She does not hunt those who believe in her. */
    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        LivingEntity foe = event.getNewAboutToBeSetTarget();
        if (foe == null) return;
        if (isHer(foe) && ofBeliever(event.getEntity())) { event.setCanceled(true); return; } // and they leave her alone too
        if (!isHer(event.getEntity())) return;
        if (ofBeliever(foe)) { event.setCanceled(true); return; }
        UUID friend = with(event.getEntity());
        if (foe instanceof ServerPlayer p && Faith.of(p) >= Faith.FOLLOWER || friend != null && !mayFight(event.getEntity(), friend, foe)) event.setCanceled(true);
    }

    private static final String SLIP = "hearthwright_luminous_slip";
    private static final int ONE_SLIP = 1200, SAME_BLOW = 20;

    /** One blow can be a mistake and costs a little; another one within a minute costs all of it, the protection too. */
    @SubscribeEvent
    public static void onBetrayal(LivingDamageEvent.Post event) {
        if (!isHer(event.getEntity()) || !(event.getSource().getEntity() instanceof ServerPlayer p) || event.getNewDamage() <= 0) return;
        long now = p.serverLevel().getGameTime(), slip = p.getPersistentData().getLong(SLIP);
        if (Faith.of(p) > 0 && p.getPersistentData().contains(SLIP) && now >= slip && now - slip < SAME_BLOW) return;
        p.getPersistentData().putLong(SLIP, now);
        if (Faith.of(p) >= Faith.FOLLOWER && (slip == 0 || now < slip || now - slip >= ONE_SLIP)) {
            Faith.set(p, Math.max(Faith.FOLLOWER, Faith.of(p) - 10));
            if (event.getEntity() instanceof Mob her && her.getTarget() == p) her.setTarget(null);
            p.displayClientMessage(text("slip").withStyle(ChatFormatting.RED), true);
            return;
        }
        boolean had = Faith.of(p) > 0 || p.hasEffect(GoblinKingEffects.LUMINOUS_BLESSING);
        Faith.set(p, 0);
        if (p.getUUID().equals(with(event.getEntity()))) part(event.getEntity());
        p.removeEffect(GoblinKingEffects.LUMINOUS_BLESSING);
        if (had) p.displayClientMessage(text("betrayed").withStyle(ChatFormatting.DARK_RED), true);
    }

    /** 0, 1 or 2 with her protection, -1 without. */
    private static int protection(LivingEntity e) {
        var effect = e.getEffect(GoblinKingEffects.LUMINOUS_BLESSING);
        return effect == null ? -1 : effect.getAmplifier();
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onBlow(LivingIncomingDamageEvent event) {
        int level = protection(event.getEntity());
        if (level < 0 || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_EFFECTS)) return;
        boolean undead = event.getSource().getEntity() instanceof LivingEntity by && by.getType().is(EntityTypeTags.UNDEAD);
        event.setAmount(Faith.shielded(event.getAmount(), level, undead));
    }

    /** Her chosen are held back from death once a day. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || protection(p) < 2 || Faith.rank(Faith.of(p)) < 3) return;
        if (event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) || !Faith.once(p, "saved")) return;
        event.setCanceled(true);
        p.setHealth(Math.max(1, p.getMaxHealth() * 0.3f));
        light(p, p);
        p.displayClientMessage(text("saved").withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }
}
