package dev.yucktheslime.tensurahearthwright.modules.shadow;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.data.RaceColorLock;
import dev.yucktheslime.tensurahearthwright.modules.boss.mercy.BossYield;
import dev.yucktheslime.tensurahearthwright.modules.luminous.LuminousTalk;
import dev.yucktheslime.tensurahearthwright.modules.weapons.LegendVfxCue;
import dev.yucktheslime.tensurahearthwright.modules.weapons.WeaponTraitHandler;
import dev.yucktheslime.tensurahearthwright.network.LegendVfxPayload;
import dev.yucktheslime.tensurahearthwright.network.ShadowScreenPayload;
import dev.yucktheslime.tensurahearthwright.network.ShadowStatePayload;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * The hidden life of the black slime. Black is one of the usual slime colors, and nobody is told that there is more to it. When something stronger
 * has beaten a black slime to the edge of death, the dark inside may answer: a cocoon closes around the player, nothing can touch them, and they
 * choose once and forever. Full Release gives the Shadow Slime at once. Suppressed Awakening makes them a background character who earns
 * everything, and more in the end, by winning fights that nearly killed them.
 */
public final class ShadowSlime {
    private ShadowSlime() {}

    private static final ResourceLocation LATENT = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "latent_power");
    private static final int REMEMBERS = 6000, LATENT_LASTS = 200, LATENT_RESTS = 3600;

    /** Where the cocoon hangs, and the energy the player had when it closed. */
    private record Cocoon(ServerLevel level, Vec3 at, double[] energy) {}
    private static final Map<ServerPlayer, Cocoon> COCOONS = new WeakHashMap<>();
    /** The last enemy that brought them to the edge. */
    private record Brink(UUID foe, long tick) {}
    private static final Map<ServerPlayer, Brink> BRINKS = new WeakHashMap<>();
    /** Game time until which nothing hurts them, enemies look past them, the hidden strength shows, and it rests. */
    private static final Map<UUID, Long> SAFE = new HashMap<>(), UNSEEN = new HashMap<>(), AWAKE = new HashMap<>(), RESTS = new HashMap<>();
    /** Ticks in a row without a slime race, and who was asked for a color since they came in. */
    private static final Map<ServerPlayer, Integer> NOT_SLIME = new WeakHashMap<>();
    private static final Map<ServerPlayer, Boolean> ASKED = new WeakHashMap<>();

    // ---- state ----

    public static ShadowState of(Entity e) { return e.hasData(ModAttachments.SHADOW_SLIME.get()) ? e.getData(ModAttachments.SHADOW_SLIME.get()) : ShadowState.NEW; }

    public static void set(ServerPlayer p, ShadowState s) {
        p.setData(ModAttachments.SHADOW_SLIME.get(), s);
        ShadowStatePayload.tell(p);
    }

    public static MutableComponent text(String key, Object... with) { return Component.translatable("shadow.tensura_hearthwright." + key, with); }

    static double power(LivingEntity e) { return TensuraBridge.getMaxMagicules(e).orElse(0); }

    private static boolean until(Map<UUID, Long> times, Entity e) {
        Long t = times.get(e.getUUID());
        return t != null && e.level().getGameTime() < t;
    }

    static void sound(Entity at, SoundEvent what, float loud, float pitch) { at.level().playSound(null, at.getX(), at.getY(), at.getZ(), what, SoundSource.PLAYERS, loud, pitch); }

    /** Shows one of the shadow effects to everyone near. follow: it stays with the player. */
    static void show(ServerPlayer p, String effect, boolean follow, Vec3 at, double radius) {
        Vec3 look = p.getLookAngle();
        LegendVfxPayload.sendNear(p.serverLevel(), new LegendVfxCue(effect, LegendVfxCue.HIT, p.getId(), follow ? p.getId() : -1, p.getX(), p.getY(), p.getZ(), p.getBbHeight(),
            at.x, at.y, at.z, p.getBbHeight(), p.getBbWidth(), (float) radius, (float) Math.toDegrees(Math.atan2(look.z, look.x)), p.getRandom().nextInt(), new double[0]));
    }

    /** Someone the shadow may strike: a real enemy, never a player, a villager, or anybody who belongs to a player. */
    static boolean enemy(LivingEntity me, LivingEntity e) { return e.isAlive() && !e.isInvulnerable() && WeaponTraitHandler.eligibleEnemy(me, e) && LuminousTalk.master(e) == null; }

    private static LivingEntity stronger(ServerPlayer p, DamageSource source) {
        return source.getEntity() instanceof LivingEntity foe && foe != p && !(foe instanceof Player) && LuminousTalk.master(foe) == null && power(foe) > power(p) ? foe : null;
    }

    // ---- the color ----

    /** Once, by the player. */
    public static boolean pick(ServerPlayer p, int color) {
        ShadowState s = of(p);
        if (s.color() >= 0 || color < 0 || color >= RaceColorLock.tensuraSlimes() || !TensuraBridge.isSlimeRace(p)) return false;
        set(p, s.withColor(color).withSlime(true));
        SlimeForm.refresh(p);
        sound(p, SoundEvents.SLIME_SQUISH, 1, 1);
        p.sendSystemMessage(text("color.picked", text("color." + color)));
        return true;
    }

    public static void askColor(ServerPlayer p) {
        if (of(p).color() < 0 && TensuraBridge.isSlimeRace(p)) ShadowScreenPayload.open(p, ShadowScreenPayload.COLOR);
    }

    // ---- the edge of death ----

    /** True when the dark answers and takes the blow back. left: the health that would remain. */
    public static boolean nearDeath(ServerPlayer p, DamageSource source, double left) {
        ShadowState s = of(p);
        if (!SuperPatchConfig.SHADOW_SLIME.get() || s.choosing() || s.color() != ShadowRules.BLACK || p.isCreative() || p.isSpectator() || BossYield.absolute(source)) return false;
        LivingEntity foe = stronger(p, source);
        if (foe == null || !TensuraBridge.isSlimeRace(p)) return false;
        if (s.path() == ShadowState.Path.SUPPRESSED) {
            if (ShadowRules.brink(left, p.getMaxHealth())) BRINKS.put(p, new Brink(foe.getUUID(), p.level().getGameTime()));
            if (left > 0 && left <= p.getMaxHealth() * ShadowRules.LATENT) stir(p);
            return false;
        }
        if (s.path() != ShadowState.Path.NONE || !ShadowRules.brink(left, p.getMaxHealth())) return false;
        long today = p.level().getDayTime() / 24000L;
        if (today == s.day()) return false;
        double chance = SuperPatchConfig.SHADOW_CHANCE.get();
        if (chance < 1 && p.getRandom().nextDouble() >= ShadowRules.chance(chance, s.silent())) {
            set(p, s.unanswered(today));
            if (left > 0) p.displayClientMessage(text("stirs").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC), true);
            return false;
        }
        begin(p);
        return true;
    }

    /** The cocoon closes. */
    public static void begin(ServerPlayer p) {
        ShadowState s = of(p);
        if (s.awake() || s.choosing()) return;
        p.setHealth(Math.max(p.getHealth(), p.getMaxHealth() * 0.3f));
        p.stopRiding();
        p.stopUsingItem();
        if (p.containerMenu != p.inventoryMenu) p.closeContainer();
        COCOONS.remove(p);
        set(p, s.withPath(ShadowState.Path.CHOOSING));
        SlimeForm.refresh(p);
        sound(p, SoundEvents.WARDEN_EMERGE, 0.8f, 1.6f);
        sound(p, SoundEvents.SLIME_BLOCK_PLACE, 1.4f, 0.5f);
        hold(p);
        ShadowScreenPayload.open(p, ShadowScreenPayload.CHOICE);
    }

    /** Every tick while the choice is open, also after coming back to the game. */
    private static void hold(ServerPlayer p) {
        Cocoon c = COCOONS.get(p);
        if (c == null || c.level() != p.level()) COCOONS.put(p, c = new Cocoon(p.serverLevel(), p.position(), ShadowLink.now.energy(p)));
        if (p.position().distanceToSqr(c.at()) > 0.01) p.connection.teleport(c.at().x, c.at().y, c.at().z, p.getYRot(), p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        p.clearFire();
        p.setTicksFrozen(0);
        p.setAirSupply(p.getMaxAirSupply());
        int t = p.tickCount;
        if (t % 5 == 0) {
            forgetMe(p, 48);
            ShadowLink.now.hold(p, c.energy());
        }
        if (t % 20 == 0) show(p, "shadow_cocoon", true, p.position(), 2.2);
        if (t % 60 == 0) ShadowScreenPayload.open(p, ShadowScreenPayload.CHOICE);
    }

    private static void forgetMe(ServerPlayer p, double far) {
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(far), m -> m.getTarget() == p)) m.setTarget(null);
    }

    /** Once and forever. */
    public static boolean choose(ServerPlayer p, boolean full) {
        ShadowState s = of(p);
        if (!s.choosing()) return false;
        COCOONS.remove(p);
        long now = p.level().getGameTime();
        SAFE.put(p.getUUID(), now + 60);
        set(p, s.withPath(full ? ShadowState.Path.FULL : ShadowState.Path.SUPPRESSED).withSlime(false));
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false));
        ShadowLink.now.awaken(p, full);
        SlimeForm.refresh(p);
        p.setHealth(p.getMaxHealth() * (full ? 1f : 0.6f));
        if (full) {
            ShadowLink.now.refill(p);
            show(p, "shadow_rise", true, p.position(), 9);
            sound(p, SoundEvents.WARDEN_SONIC_BOOM, 1.6f, 0.7f);
            sound(p, SoundEvents.ENDER_DRAGON_GROWL, 0.7f, 1.7f);
            ShadowArms.summon(p);
        } else {
            UNSEEN.put(p.getUUID(), now + 200);
            forgetMe(p, 64);
            show(p, "shadow_hush", true, p.position(), 3);
            sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 0.6f);
        }
        p.sendSystemMessage(text(full ? "chosen.full" : "chosen.quiet").withStyle(ChatFormatting.DARK_PURPLE));
        p.sendSystemMessage(text(full ? "chosen.full.how" : "chosen.quiet.how").withStyle(ChatFormatting.GRAY));
        return true;
    }

    // ---- the quiet path ----

    /** Close to death the background character is, for ten seconds, somebody else. */
    private static void stir(ServerPlayer p) {
        if (until(AWAKE, p) || until(RESTS, p)) return;
        long now = p.level().getGameTime();
        AWAKE.put(p.getUUID(), now + LATENT_LASTS);
        RESTS.put(p.getUUID(), now + LATENT_RESTS);
        SlimeForm.put(p.getAttribute(Attributes.ATTACK_DAMAGE), LATENT, 0.4, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        show(p, "shadow_latent", true, p.position(), 2);
        sound(p, SoundEvents.BEACON_POWER_SELECT, 0.8f, 0.6f);
        p.displayClientMessage(text("latent").withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    public static boolean latent(ServerPlayer p) { return until(AWAKE, p); }

    /** A foe that brought them to the edge is beaten. Every kind of enemy counts once. */
    public static void grow(ServerPlayer p, LivingEntity foe) {
        ShadowState s = of(p);
        if (s.path() != ShadowState.Path.SUPPRESSED || s.growth() >= ShadowRules.WHOLE) return;
        String kind = BuiltInRegistries.ENTITY_TYPE.getKey(foe.getType()).toString();
        if (s.foes().contains(kind)) {
            p.sendSystemMessage(text("known", foe.getDisplayName()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            return;
        }
        ripen(p, kind);
    }

    /** The next step, however it was earned. */
    public static void ripen(ServerPlayer p, String kind) {
        ShadowState s = of(p);
        if (s.path() != ShadowState.Path.SUPPRESSED || s.growth() >= ShadowRules.WHOLE) return;
        s = s.grown(kind);
        set(p, s);
        boolean whole = s.wholeQuiet();
        p.sendSystemMessage(text("grown." + s.growth()).withStyle(ChatFormatting.DARK_PURPLE));
        show(p, whole ? "shadow_rise" : "shadow_hush", true, p.position(), whole ? 9 : 3);
        sound(p, whole ? SoundEvents.WARDEN_SONIC_BOOM : SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, whole ? 0.6f : 0.8f);
        if (whole) {
            ShadowLink.now.awaken(p, true);
            SlimeForm.refresh(p);
        }
    }

    /** Back to a slime that has not even picked a color. */
    public static void reset(ServerPlayer p) {
        ShadowArms.dismiss(p, false);
        COCOONS.remove(p);
        BRINKS.remove(p);
        for (var times : java.util.List.of(SAFE, UNSEEN, AWAKE, RESTS)) times.remove(p.getUUID());
        ShadowLink.now.forget(p);
        SlimeForm.clear(p);
        SlimeForm.put(p.getAttribute(Attributes.ATTACK_DAMAGE), LATENT, 0, AttributeModifier.Operation.ADD_VALUE);
        ASKED.remove(p);
        set(p, ShadowState.NEW);
    }

    // ---- events ----

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !SuperPatchConfig.SHADOW_SLIME.get()) return;
        ShadowState s = of(p);
        if (s.choosing()) { hold(p); return; }
        SlimeForm.tick(p);
        if (s.armed()) ShadowArms.tick(p);
        if (p.tickCount % 10 != 0) return;
        if (!latent(p)) SlimeForm.put(p.getAttribute(Attributes.ATTACK_DAMAGE), LATENT, 0, AttributeModifier.Operation.ADD_VALUE);
        if (!TensuraBridge.isSlimeRace(p)) {
            if (s.equals(ShadowState.NEW)) return;
            if (NOT_SLIME.merge(p, 10, Integer::sum) >= 200) { NOT_SLIME.remove(p); reset(p); } // another race: this life is over
            return;
        }
        NOT_SLIME.remove(p);
        if (s.color() < 0 && p.tickCount > 60 && ASKED.put(p, true) == null) {
            ShadowScreenPayload.open(p, ShadowScreenPayload.COLOR);
            p.sendSystemMessage(text("color.ask").withStyle(style -> style.withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/hearthwright slime color"))));
        }
        SlimeForm.refresh(p);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (latent(p) && !BossYield.absolute(event.getSource())) event.setNewDamage(event.getNewDamage() * 0.6f);
        if (event.getNewDamage() > 0 && nearDeath(p, event.getSource(), p.getHealth() - event.getNewDamage())) event.setNewDamage(0);
    }

    /** Some of Tensura's attacks take the health away without a blow. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (!BossYield.absolute(event.getSource()) && (sheltered(p) || nearDeath(p, event.getSource(), 0))) {
            event.setCanceled(true);
            p.setHealth(Math.max(p.getHealth(), p.getMaxHealth() * 0.3f));
            ShadowLink.now.refill(p);
            return;
        }
        ShadowArms.dismiss(p, false);
        BRINKS.remove(p);
        if (of(p).choosing()) set(p, of(p).withPath(ShadowState.Path.NONE)); // only the void and /kill get here
    }

    /** Before bosses who give up take their death back. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onFoeDeath(LivingDeathEvent event) {
        LivingEntity foe = event.getEntity();
        if (foe.level().isClientSide || foe instanceof Player || BRINKS.isEmpty()) return;
        for (var e : java.util.List.copyOf(BRINKS.entrySet())) {
            if (!e.getValue().foe().equals(foe.getUUID())) continue;
            ServerPlayer p = e.getKey();
            BRINKS.remove(p);
            boolean mine = event.getSource().getEntity() == p || foe.getKillCredit() == p;
            if (mine && p.isAlive() && !p.isRemoved() && p.level() == foe.level() && foe.level().getGameTime() - e.getValue().tick() <= REMEMBERS) grow(p, foe);
        }
    }

    /** Inside the cocoon, and for a moment after it opened. */
    public static boolean sheltered(Entity e) { return e instanceof ServerPlayer p && (of(p).choosing() || until(SAFE, p)); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBlow(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide) return;
        if (sheltered(event.getEntity()) && !BossYield.absolute(event.getSource()) || choosing(event.getSource().getEntity())) event.setCanceled(true);
    }

    private static boolean choosing(Entity e) { return e instanceof Player p && of(p).choosing(); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEffect(MobEffectEvent.Applicable event) {
        if (!event.getEntity().level().isClientSide && event.getEffectInstance() != null && !event.getEffectInstance().getEffect().value().isBeneficial() && sheltered(event.getEntity()))
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof ServerPlayer p && (of(p).choosing() || until(UNSEEN, p))) event.setCanceled(true);
    }

    /** Nobody acts out of the cocoon. */
    private static void still(Entity who, ICancellableEvent event) { if (choosing(who)) event.setCanceled(true); }

    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void onAttack(AttackEntityEvent event) { still(event.getEntity(), event); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void onUse(PlayerInteractEvent.RightClickItem event) { still(event.getEntity(), event); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void onUse(PlayerInteractEvent.RightClickBlock event) { still(event.getEntity(), event); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void onUse(PlayerInteractEvent.LeftClickBlock event) { still(event.getEntity(), event); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void onUse(PlayerInteractEvent.EntityInteract event) { still(event.getEntity(), event); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void onUse(PlayerInteractEvent.EntityInteractSpecific event) { still(event.getEntity(), event); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void onBreak(BlockEvent.BreakEvent event) { still(event.getPlayer(), event); }

    // ---- telling the clients ----

    @SubscribeEvent
    public static void onSeen(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer seen && !of(seen).equals(ShadowState.NEW)) ShadowStatePayload.tell(viewer, seen);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer p) wakeUp(p); }
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) { if (event.getEntity() instanceof ServerPlayer p) wakeUp(p); }
    @SubscribeEvent
    public static void onTravel(PlayerEvent.PlayerChangedDimensionEvent event) { if (event.getEntity() instanceof ServerPlayer p) ShadowStatePayload.tell(p); }

    private static void wakeUp(ServerPlayer p) {
        if (of(p).armed()) set(p, of(p).withArmed(false)); // the blade does not outlast a night away or a death
        else ShadowStatePayload.tell(p);
    }
}
