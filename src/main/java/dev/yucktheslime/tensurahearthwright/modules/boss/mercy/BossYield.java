package dev.yucktheslime.tensurahearthwright.modules.boss.mercy;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;

/**
 * Great people from other add-ons who don't have to die: on what would be their last death they stop, are well again, and yield to the player who beat them.
 * From then on they never raise a hand against a player. Who beat them decides in a talk (YieldTalk): join me, or leave this world.
 * Those mods are asked by reflection only; without them nothing here ever happens.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class BossYield {
    /** What they call themselves in the texts. */
    static final Map<ResourceLocation, String> WHO = Map.of(
        ResourceLocation.fromNamespaceAndPath("tensura_blade", "reinhard_boss"), "reinhard",
        ResourceLocation.fromNamespaceAndPath("tensura_blade", "reinhard_challenge_boss"), "reinhard",
        ResourceLocation.fromNamespaceAndPath("foxboss_leon_cromwell", "leon_cromwell"), "leon",
        ResourceLocation.fromNamespaceAndPath("foxboss", "milim"), "milim");
    private static final ResourceLocation SWORD = ResourceLocation.fromNamespaceAndPath("tensura_blade", "training_blade");
    private static final String KEY = "hearthwright_yielded";
    private static final double NEAR = 6, LOST = 28;
    /** After his last blow he still counts as fighting for this long; after being called he looks for no new fight for that long. */
    private static final int STILL_FIGHTING = 100, CALLED = 200;

    private BossYield() {}

    /** Null for everybody this is not about. */
    public static String who(Entity e) { return e instanceof Mob ? WHO.get(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())) : null; }

    static CompoundTag data(Entity e) { return e.getPersistentData().getCompound(KEY); }
    public static boolean yielded(Entity e) { return who(e) != null && e.getPersistentData().contains(KEY); }
    static UUID winner(Entity e) { CompoundTag t = data(e); return t.hasUUID("winner") ? t.getUUID("winner") : null; }
    public static UUID owner(Entity e) { CompoundTag t = data(e); return t.hasUUID("owner") ? t.getUUID("owner") : null; }
    static boolean waits(Entity e) { return data(e).getBoolean("waits"); }

    static MutableComponent text(String key, Object... args) { return Component.translatable("talk." + TensuraHearthwrightMod.MOD_ID + ".yield." + key, args); }

    static void speak(ServerPlayer p, Entity e, String node) {
        p.sendSystemMessage(Component.literal("<").append(e.getDisplayName()).append("> ").append(text(who(e) + "." + node, p.getGameProfile().getName())));
    }

    // ---- the last blow ----

    /** After everything else has seen the defeat, so it still counts for quests, titles and energy. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob e) || !(e.level() instanceof ServerLevel level) || who(e) == null || absolute(event.getSource())) return;
        if (yielded(e)) { // a friend falls and gets up again
            event.setCanceled(true);
            recover(e, 0.5f);
            return;
        }
        if (!(event.getSource().getEntity() instanceof ServerPlayer) && !(e.getKillCredit() instanceof ServerPlayer)) return;
        ServerPlayer p = event.getSource().getEntity() instanceof ServerPlayer q ? q : (ServerPlayer) e.getKillCredit();
        event.setCanceled(true);
        giveIn(level, e, p, event.getSource());
    }

    /** Only the void and /kill are final. Tensura's severing cuts and drained energy ignore invulnerability too, but nobody has to die of those. */
    public static boolean absolute(DamageSource source) { return source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD); }

    static void giveIn(ServerLevel level, Mob e, ServerPlayer p, DamageSource source) {
        reward(level, e, source);
        CompoundTag t = new CompoundTag();
        t.putUUID("winner", p.getUUID());
        e.getPersistentData().put(KEY, t);
        recover(e, 1);
        e.setPersistenceRequired();
        light(level, e);
        speak(p, e, "beaten");
        if (who(e).equals("reinhard") && !Worthy.is(p)) {
            Worthy.set(p, true);
            p.sendSystemMessage(text("worthy").withStyle(ChatFormatting.GOLD));
        }
        p.sendSystemMessage(text("how", e.getDisplayName()).withStyle(ChatFormatting.GRAY));
    }

    /** What he would have left behind when he died. */
    private static void reward(ServerLevel level, Mob e, DamageSource source) {
        try {
            Method m = LivingEntity.class.getDeclaredMethod("dropAllDeathLoot", ServerLevel.class, DamageSource.class);
            m.setAccessible(true);
            m.invoke(e, level, source);
        } catch (ReflectiveOperationException | RuntimeException x) { TensuraHearthwrightMod.LOGGER.warn("[Yield] no reward from {}", e.getType(), x); }
    }

    private static void recover(Mob e, float part) {
        e.setHealth(e.getMaxHealth() * part);
        e.setTarget(null);
        e.setAggressive(false);
        e.getNavigation().stop();
        e.clearFire();
        spirit(e);
        call(e, "resetEncounter"); // Reinhard forgets whom he fought
        if (!who(e).equals("reinhard")) call(e, "startAction", 0); // Leon and Milim had begun to fall
        hideBar(e);
    }

    /** Tensura also counts the health of the spirit; at zero he would fall again at once. */
    private static void spirit(LivingEntity e) {
        try {
            Object ex = Class.forName("io.github.manasmods.tensura.storage.TensuraStorages").getMethod("getExistenceFrom", LivingEntity.class).invoke(null, e);
            Class<?> c = Class.forName("io.github.manasmods.tensura.storage.ep.IExistence");
            var most = BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.fromNamespaceAndPath("tensura", "max_spiritual_health"));
            double full = most.isPresent() && e.getAttribute(most.get()) != null ? e.getAttributeValue(most.get()) : e.getMaxHealth() * 2;
            if ((Double) c.getMethod("getSpiritualHealth").invoke(ex) < full) c.getMethod("setSpiritualHealth", double.class).invoke(ex, full);
            fill(e, ex, c, "max_magicule", "Magicule"); // whoever was drained would fall again at once
            fill(e, ex, c, "max_aura", "Aura");
            c.getMethod("markDirty").invoke(ex);
        } catch (ReflectiveOperationException | RuntimeException x) { TensuraHearthwrightMod.LOGGER.debug("[Yield] spirit of {}: {}", e.getType(), x.toString()); }
    }

    private static void fill(LivingEntity e, Object existence, Class<?> type, String attribute, String what) throws ReflectiveOperationException {
        var most = BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.fromNamespaceAndPath("tensura", attribute));
        if (most.isEmpty() || e.getAttribute(most.get()) == null) return;
        double half = e.getAttributeValue(most.get()) / 2;
        if ((Double) type.getMethod("get" + what).invoke(existence) < half) type.getMethod("set" + what, double.class).invoke(existence, half);
    }

    private static void call(Object on, String name, Object... args) {
        for (Method m : on.getClass().getDeclaredMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
            try {
                m.setAccessible(true);
                m.invoke(on, args);
            } catch (ReflectiveOperationException | RuntimeException x) { TensuraHearthwrightMod.LOGGER.debug("[Yield] {}: {}", name, x.toString()); }
            return;
        }
    }

    private static void hideBar(Mob e) {
        for (Field f : e.getClass().getDeclaredFields()) if (f.getType() == ServerBossEvent.class) try {
            f.setAccessible(true);
            if (f.get(e) instanceof ServerBossEvent bar) { bar.setVisible(false); bar.removeAllPlayers(); }
        } catch (ReflectiveOperationException | RuntimeException x) { TensuraHearthwrightMod.LOGGER.debug("[Yield] boss bar: {}", x.toString()); }
    }

    static void light(ServerLevel level, Entity e) {
        level.sendParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + 1, e.getZ(), 60, 0.6, 1, 0.6, 0.06);
        level.playSound(null, e.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.6f, 0.6f);
    }

    // ---- never against players again ----

    /** Whom somebody who yielded may still fight. */
    static boolean mayFight(Mob e, LivingEntity foe) {
        if (foe == null || foe instanceof Player || yielded(foe) || !foe.isAlive()) return false;
        if (foe instanceof net.minecraft.world.entity.OwnableEntity pet && pet.getOwnerUUID() != null) return false;
        UUID owner = owner(e);
        return foe instanceof Enemy || foe instanceof Mob m && (m.getTarget() == e || owner != null && m.getTarget() != null && m.getTarget().getUUID().equals(owner));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onTarget(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Mob e && event.getNewAboutToBeSetTarget() != null && yielded(e) && !mayFight(e, event.getNewAboutToBeSetTarget())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBlow(LivingIncomingDamageEvent event) {
        Entity by = event.getSource().getEntity();
        if (by == null) return;
        boolean peace = yielded(by) && (event.getEntity() instanceof Player || !mayFight((Mob) by, event.getEntity()))
            || by instanceof Player && yielded(event.getEntity());
        if (peace && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setCanceled(true);
        else if (yielded(by)) data(by).putLong("fought", by.level().getGameTime());
    }

    // ---- at somebody's side ----

    static boolean join(ServerPlayer p, Mob e) {
        CompoundTag kept = Worthy.kept(p);
        String place = "hearthwright_companion_" + who(e);
        if (kept.hasUUID(place) && !kept.getUUID(place).equals(e.getUUID()) && lives(p, kept.getUUID(place))) return false; // one of each is enough
        kept.putUUID(place, e.getUUID());
        data(e).putUUID("owner", p.getUUID());
        if (e instanceof TamableAnimal pet) pet.tame(p); // Leon and Milim know this from their own mod
        light(p.serverLevel(), e);
        return true;
    }

    /** Somebody who is gone, or was left behind far away, keeps nobody else from joining. */
    private static boolean lives(ServerPlayer p, UUID id) {
        for (ServerLevel level : p.server.getAllLevels()) if (level.getEntity(id) instanceof Mob m && m.isAlive()) return true;
        return false;
    }

    static void hold(Mob e, boolean waits) {
        data(e).putBoolean("waits", waits);
        if (e instanceof TamableAnimal pet) pet.setOrderedToSit(waits);
        e.getNavigation().stop();
    }

    /** He goes home, for good. The Sword Saint leaves his sword behind. */
    static void leave(ServerPlayer p, Mob e) {
        boolean sword = who(e).equals("reinhard") && !data(e).getBoolean("gave");
        data(e).putBoolean("gave", true);
        if (sword && BuiltInRegistries.ITEM.containsKey(SWORD)) {
            ItemStack gift = new ItemStack(BuiltInRegistries.ITEM.get(SWORD));
            if (!p.addItem(gift)) p.drop(gift, false);
        }
        UUID owner = owner(e);
        ServerPlayer friend = owner == null ? null : p.server.getPlayerList().getPlayer(owner);
        if (friend != null) Worthy.kept(friend).remove("hearthwright_companion_" + who(e));
        p.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, e.getX(), e.getY() + 1, e.getZ(), 120, 0.5, 1, 0.5, 0.1);
        light(p.serverLevel(), e);
        try { // Reinhard refuses to be removed unless he goes by himself
            Field f = e.getClass().getDeclaredField("naturalRemoval");
            f.setAccessible(true);
            f.setBoolean(e, true);
        } catch (ReflectiveOperationException | RuntimeException x) { /* only he has it */ }
        e.discard();
    }

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob e) || e.tickCount % 10 != 0 || !(e.level() instanceof ServerLevel level) || !yielded(e)) return;
        if (e.tickCount % 100 == 0) hideBar(e);
        if (e.getTarget() != null && !mayFight(e, e.getTarget())) e.setTarget(null);
        UUID id = owner(e);
        ServerPlayer owner = id == null ? null : level.getServer().getPlayerList().getPlayer(id);
        String place = "hearthwright_companion_" + who(e);
        if (owner != null && Worthy.kept(owner).hasUUID(place) && !Worthy.kept(owner).getUUID(place).equals(e.getUUID())) { // somebody else took this place meanwhile
            data(e).remove("owner");
            return;
        }
        if (owner == null || owner.level() != level || !owner.isAlive() || owner.isSpectator()) return;
        LivingEntity foe = owner.getLastHurtByMob() != null && owner.tickCount - owner.getLastHurtByMobTimestamp() < 200 ? owner.getLastHurtByMob()
            : owner.getLastHurtMob() != null && owner.tickCount - owner.getLastHurtMobTimestamp() < 200 ? owner.getLastHurtMob() : null;
        long now = level.getGameTime();
        boolean called = now < data(e).getLong("called");
        if (called) e.setTarget(null);
        if (e.getTarget() == null && !called && !waits(e) && mayFight(e, foe) && e.distanceToSqr(foe) < 32 * 32) {
            e.setTarget(foe);
            if (who(e).equals("reinhard")) call(e, "provoke", foe); // he only fights whom he remembers
        }
        double far = e.distanceTo(owner);
        if (waits(e)) { if (e.getTarget() == null) e.getNavigation().stop(); }
        else if (pulledBack(far, !called && fighting(e, now), reach(level))) beside(level, e, owner);
        else if (far > NEAR && e.getTarget() == null) e.getNavigation().moveTo(owner, 1.25);
    }

    private static boolean fighting(Mob e, long now) {
        if (e.getTarget() != null) data(e).putLong("fought", now);
        long since = now - data(e).getLong("fought");
        return data(e).contains("fought") && since >= 0 && since < STILL_FIGHTING;
    }

    /** Nobody is pulled out of a fight, unless he would be left behind where the world stands still. */
    static boolean pulledBack(double far, boolean fighting, double reach) { return far > (fighting ? reach : LOST); }

    private static double reach(ServerLevel level) { return Math.max(LOST, (level.getServer().getPlayerList().getSimulationDistance() - 1) * 16.0); }

    /** The player calls: whoever stands at his side leaves the fight and comes at once. */
    public static void recall(ServerPlayer p) {
        CompoundTag kept = Worthy.kept(p);
        if (!p.isAlive() || p.isSpectator()) return;
        boolean any = false;
        for (String who : new java.util.TreeSet<>(WHO.values())) {
            String place = "hearthwright_companion_" + who;
            if (!kept.hasUUID(place) || !(p.serverLevel().getEntity(kept.getUUID(place)) instanceof Mob e) || !yielded(e) || !p.getUUID().equals(owner(e)) || waits(e)) continue;
            data(e).putLong("called", p.level().getGameTime() + CALLED);
            data(e).remove("fought");
            e.setTarget(null);
            e.setAggressive(false);
            call(e, "resetEncounter");
            if (e.distanceTo(p) > NEAR) beside(p.serverLevel(), e, p);
            p.displayClientMessage(text("called", e.getDisplayName()), true);
            any = true;
        }
        if (!any) p.displayClientMessage(text("nobody").withStyle(ChatFormatting.GRAY), true);
    }

    public static void beside(ServerLevel level, Mob e, ServerPlayer owner) {
        for (int i = 0; i < 12; i++) {
            double x = owner.getX() + level.random.nextInt(7) - 3, z = owner.getZ() + level.random.nextInt(7) - 3, y = owner.getY();
            if (!level.noCollision(e, e.getType().getDimensions().makeBoundingBox(x, y, z)) || level.noCollision(e, e.getType().getDimensions().makeBoundingBox(x, y - 1, z))) continue;
            e.moveTo(x, y, z, e.getYRot(), e.getXRot());
            e.getNavigation().stop();
            e.setTarget(null);
            return;
        }
    }
}
