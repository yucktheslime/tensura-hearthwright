package dev.yucktheslime.tensurahearthwright.modules.dragon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.boss.DragonIdentityData;
import dev.yucktheslime.tensurahearthwright.network.IafPersonPayload;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The human body of an ascended Ice and Fire dragon. It stays the same entity with the same UUID, owner, name, inventory and age: only its
 * size, its looks and what it may do change. Ice and Fire is reached by name, so nothing here breaks without it.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class IafPerson implements DragonHumanizationService.HumanoidProjection {
    private static final String TAG = "tensura_hearthwright_iaf_person";
    private static final EntityDimensions PERSON = EntityDimensions.scalable(0.6f, 1.8f).withEyeHeight(1.62f);
    private static final Map<String, Optional<Method>> METHODS = new ConcurrentHashMap<>();

    /** Client only: a change that is being shown right now. */
    public record Change(int tick, boolean toHuman, float width) {}

    private static final Map<Entity, Change> CHANGES = Collections.synchronizedMap(new WeakHashMap<>());
    public static final int CHANGE_TICKS = 48;

    private IafPerson() {}

    /** On clients, when the server says so. Shows the change, unless the dragon only just came into view or died. */
    public static void show(LivingEntity e, boolean human, boolean woman) {
        boolean live = is(e) != human && e.tickCount > 5 && !e.isDeadOrDying();
        float before = e.getBbWidth();
        mark(e, human, woman);
        if (live) CHANGES.put(e, new Change(e.tickCount, human, Math.max(before, e.getBbWidth()))); else CHANGES.remove(e);
    }

    /** Null when no change is going on. */
    public static Change change(Entity e) {
        Change c = CHANGES.isEmpty() ? null : CHANGES.get(e);
        return c != null && e.tickCount - c.tick() < CHANGE_TICKS ? c : null;
    }

    @EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    static final class Setup {
        @SubscribeEvent
        public static void onSetup(FMLCommonSetupEvent event) { event.enqueueWork(() -> DragonHumanizationService.installIafProjection(new IafPerson())); }
    }

    // ---- state, the same on both sides

    public static boolean is(Entity e) { return e instanceof LivingEntity l && l.getPersistentData().getCompound(TAG).getBoolean("on"); }

    public static boolean isWoman(Entity e) { return e.getPersistentData().getCompound(TAG).getBoolean("woman"); }

    /** Called on the server, and on clients when the server says so. */
    public static void mark(LivingEntity e, boolean on, boolean woman) {
        CompoundTag t = e.getPersistentData().getCompound(TAG);
        t.putBoolean("on", on);
        t.putBoolean("woman", woman);
        e.getPersistentData().put(TAG, t);
        e.refreshDimensions();
    }

    // ---- the part DragonHumanizationService was missing

    @Override
    public boolean supports(LivingEntity e) { return IafWyvernAscension.isIafWyvern(e) && IafWyvernAscension.permanentlyAscended(e); }

    @Override
    public boolean apply(LivingEntity e, boolean human) {
        if (!(e.level() instanceof ServerLevel level) || is(e) == human) return false;
        if (human) {
            if (e.isVehicle() || e.isPassenger()) return false;
            CompoundTag t = e.getPersistentData().getCompound(TAG);
            t.putFloat("w", e.getBbWidth());
            t.putFloat("h", e.getBbHeight());
            e.getPersistentData().put(TAG, t);
            calm(e);
            if (e instanceof net.minecraft.world.entity.Mob mob) { mob.setTarget(null); mob.getNavigation().stop(); }
        } else if (!hasRoom(level, e)) return false;
        mark(e, human, human ? !Boolean.TRUE.equals(call(e, "isMale")) : isWoman(e));
        PacketDistributor.sendToPlayersTrackingEntity(e, new IafPersonPayload(e.getId(), human, isWoman(e)));
        level.sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY() + 1, e.getZ(), 60, human ? 1.5 : 3, 1.2, human ? 1.5 : 3, 0.05);
        level.playSound(null, e.blockPosition(), human ? SoundEvents.BEACON_ACTIVATE : SoundEvents.ENDER_DRAGON_GROWL, SoundSource.NEUTRAL, 1.5f, 1.2f);
        return true;
    }

    /** Most of the dragon's old space has to be free, or it would be stuck in a wall. */
    static boolean hasRoom(ServerLevel level, LivingEntity e) {
        CompoundTag t = e.getPersistentData().getCompound(TAG);
        double w = Math.max(0.6, t.getFloat("w")) * 0.35, h = Math.max(1.8, t.getFloat("h")) * 0.7;
        return level.noCollision(e, new AABB(e.getX() - w, e.getY() + 0.1, e.getZ() - w, e.getX() + w, e.getY() + h, e.getZ() + w));
    }

    // ---- what a person can't do

    @SubscribeEvent
    public static void onSize(EntityEvent.Size event) {
        if (is(event.getEntity())) event.setNewSize(PERSON);
    }

    /** The size is worked out before the save is read, so do it again once the dragon is loaded. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (is(event.getEntity())) event.getEntity().refreshDimensions();
    }

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity e) || !is(e)) return;
        if (e.swinging) { // Ice and Fire dragons have no arms, so nothing else moves the punch along
            e.swingTime++;
            if (e.swingTime >= 6) { e.swinging = false; e.swingTime = 0; }
        }
        e.attackAnim = e.swingTime / 6f;
        if (!e.level().isClientSide) calm(e);
    }

    /** No flying and no breath. Its extra hitboxes are switched off by IafPersonPartMixin. */
    private static void calm(LivingEntity e) {
        for (String off : new String[] {"setFlying", "setHovering", "setBreathingFire"}) call(e, off, false);
    }

    /** A person hits with the fist, so show a punch. */
    @SubscribeEvent
    public static void onHit(LivingDamageEvent.Post event) {
        if (event.getSource().getDirectEntity() instanceof LivingEntity e && !e.level().isClientSide && is(e)) e.swing(InteractionHand.MAIN_HAND, true);
    }

    @SubscribeEvent
    public static void onGriefing(EntityMobGriefingEvent event) {
        if (is(event.getEntity())) event.setCanGrief(false);
    }

    @SubscribeEvent
    public static void onMount(EntityMountEvent event) {
        if (event.isMounting() && is(event.getEntityBeingMounted())) event.setCanceled(true);
    }

    /** A dead one turns back, so Ice and Fire's own death, body and loot work as always. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide || !is(e)) return;
        mark(e, false, isWoman(e));
        CompoundTag d = DragonState.read(e);
        d.putBoolean("humanoidProjection", false);
        DragonState.write(e, d);
        DragonIdentityData id = e.getData(ModAttachments.DRAGON_IDENTITY.get());
        if (id.isPresent()) e.setData(ModAttachments.DRAGON_IDENTITY.get(), id.withFormActive(false));
        PacketDistributor.sendToPlayersTrackingEntity(e, new IafPersonPayload(e.getId(), false, isWoman(e)));
    }

    // ---- players

    /** The owner sneaks and right-clicks with an empty hand to turn it back. A plain click talks to it. Food, the vessel and the editor keep working. */
    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        LivingEntity e = person(event.getTarget());
        if (e == null || leaveAlone(event.getItemStack(), event.getEntity())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!player.isShiftKeyDown()) { DragonTalk.open(player, e); return; }
        if (!event.getItemStack().isEmpty() || !player.getUUID().equals(IafWyvernAscension.realOwner(e))) return;
        boolean back = DragonHumanizationService.requestForm(e, player, false).success();
        player.displayClientMessage(Component.literal("[Hearthwright] " + (back ? "It returns to its dragon form." : "It needs more open space to turn back."))
            .withStyle(back ? ChatFormatting.GOLD : ChatFormatting.GRAY), true);
    }

    @SubscribeEvent
    public static void onInteractAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (person(event.getTarget()) == null || leaveAlone(event.getItemStack(), event.getEntity())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.PASS); // the normal click still follows
    }

    private static boolean leaveAlone(ItemStack stack, LivingEntity player) {
        if (stack.isEmpty()) return false;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return stack.is(DragonHumanizationItems.EMPTY_SOUL_VESSEL.get()) || stack.getFoodProperties(player) != null
            || (id.getNamespace().equals("mca") && id.getPath().equals("villager_editor"));
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (is(event.getTarget()) && event.getEntity() instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new IafPersonPayload(event.getTarget().getId(), true, isWoman(event.getTarget())));
        }
    }

    // ---- Ice and Fire by name

    /** The person that was clicked, also when the click landed on one of its hitbox parts. */
    public static LivingEntity person(Entity target) {
        if (is(target)) return (LivingEntity) target;
        return target instanceof PartEntity<?> part && is(part.getParent()) ? (LivingEntity) part.getParent() : null;
    }

    /** Calls a public method if it is there. Null when it isn't, or when it fails. */
    static Object call(Object on, String name, boolean... value) {
        Optional<Method> m = METHODS.computeIfAbsent(on.getClass().getName() + "#" + name, k -> {
            try { return Optional.of(value.length == 0 ? on.getClass().getMethod(name) : on.getClass().getMethod(name, boolean.class)); }
            catch (NoSuchMethodException | LinkageError x) { return Optional.empty(); }
        });
        if (m.isEmpty()) return null;
        try { return value.length == 0 ? m.get().invoke(on) : m.get().invoke(on, value[0]); }
        catch (ReflectiveOperationException | RuntimeException x) { return null; }
    }
}
