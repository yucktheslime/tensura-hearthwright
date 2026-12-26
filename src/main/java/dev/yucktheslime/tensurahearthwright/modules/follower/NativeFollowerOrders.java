package dev.yucktheslime.tensurahearthwright.modules.follower;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.road.RoadAdventurers;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.fml.ModList;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/** Optional defensive orders layered on a real MCA follow relationship. Never creates recruits. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class NativeFollowerOrders {
    private static final String PROTECT = "hearthwright_follower_protect_owner";
    private static final String EXPLICIT_FOLLOW = "hearthwright_follower_explicit_owner";
    private static final String RESUME = "HearthwrightNativeFollowerResume";
    private static final Map<PathfinderMob, Resume> LOADED_RESUMES = new WeakHashMap<>();
    private record Resume(UUID actor,UUID owner,boolean protect) {}
    private static final int MAX_HELPERS = 4;
    private static final double COMMAND_RANGE_SQ = 64, DEFENSE_RANGE_SQ = 144;
    private static final long THREAT_TICKS = 160;
    private static final Map<PathfinderMob, Threat> THREATS = new WeakHashMap<>();
    private static final Set<EntityType<?>> SIMPLE_HOSTILES = Set.of(EntityType.ZOMBIE, EntityType.HUSK, EntityType.DROWNED,
            EntityType.SKELETON, EntityType.STRAY, EntityType.WITHER_SKELETON, EntityType.SPIDER, EntityType.CAVE_SPIDER);
    public enum Order { FOLLOW, WAIT, PROTECT }
    private record Threat(UUID owner, UUID attacker, long until) {}
    private NativeFollowerOrders() {}

    /** The native UI must have granted follow first; this package cannot claim a villager. */
    public static boolean nativeFollower(Entity entity, ServerPlayer owner) {
        return owner != null && owner.isAlive() && !owner.isSpectator() && entity instanceof PathfinderMob mob
                && mob.isAlive() && mob.level() == owner.level() && McaBridge.isMcaVillagerAdult(mob)
                && McaBridge.getFollowingPlayerUuid(mob).filter(owner.getUUID()::equals).isPresent()
                && "FOLLOW".equals(moveState(mob));
    }

    private static Object brain(Entity entity) throws ReflectiveOperationException {
        return entity.getClass().getMethod("getVillagerBrain").invoke(entity);
    }

    private static String moveState(Entity entity) {
        try {
            Object brain = brain(entity);
            return String.valueOf(brain.getClass().getMethod("getMoveState").invoke(brain));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) { return ""; }
    }

    private static boolean nativeMove(Entity entity, ServerPlayer owner, String requested) {
        try {
            Object brain = brain(entity);
            Class<?> states = Class.forName("net.conczin.mca.entity.ai.MoveState");
            Object state = java.util.Arrays.stream(states.getEnumConstants()).filter(x -> requested.equals(x.toString())).findFirst().orElse(null);
            if (state == null) return false;
            brain.getClass().getMethod("setMoveState", states, Player.class).invoke(brain, state, owner);
            return requested.equals(moveState(entity)) && ("FOLLOW".equals(requested)
                ? McaBridge.getFollowingPlayerUuid(entity).filter(owner.getUUID()::equals).isPresent()
                : McaBridge.getFollowingPlayerUuid(entity).isEmpty());
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) { return false; }
    }

    /** Guards and road adventurers retain their native/existing specialized combat instead of receiving another goal. */
    private static boolean supplementalCombat(PathfinderMob mob) {
        return !McaBridge.isGuard(mob) && !RoadAdventurers.isAdventurer(mob)
                && McaBridge.getProfessionId(mob).filter(id -> !"mca:adventurer".equals(id.toString())).isPresent();
    }

    public static boolean isProtecting(Entity entity, ServerPlayer owner) {
        return nativeFollower(entity, owner) && entity.getPersistentData().hasUUID(PROTECT)
                && entity.getPersistentData().getUUID(PROTECT).equals(owner.getUUID());
    }

    /** Follow disables supplemental defense, wait releases the native follow relationship.
     * Re-follow a waiting villager through the native MCA interaction, not a stale saved tag. */
    public static boolean order(ServerPlayer owner, Entity entity, Order order) {
        if (!nativeFollower(entity, owner) || entity.distanceToSqr(owner) > COMMAND_RANGE_SQ || order == null) return false;
        PathfinderMob mob = (PathfinderMob) entity;
        if (order == Order.PROTECT) {
            if (!supplementalCombat(mob)) return false;
            entity.getPersistentData().putUUID(PROTECT, owner.getUUID());
            entity.getPersistentData().putUUID(EXPLICIT_FOLLOW, owner.getUUID());
            return true;
        }
        if (order == Order.WAIT && !nativeMove(entity, owner, "STAY")) return false;
        entity.getPersistentData().remove(PROTECT);
        if (order == Order.WAIT) entity.getPersistentData().remove(EXPLICIT_FOLLOW);
        else entity.getPersistentData().putUUID(EXPLICIT_FOLLOW,owner.getUUID());
        clearOwnThreat(mob);
        return true;
    }

    /** Exact pinned optional MCA persistence protocol only. Other versions retain native behavior and fail closed. */
    private static boolean exactMca() {
        return ModList.get().getModContainerById("mca").map(c -> "7.7.36-beta.3+1.21.1".equals(c.getModInfo().getVersion().toString())).orElse(false);
    }

    private static void revokeExplicit(PathfinderMob mob) {
        mob.getPersistentData().remove(EXPLICIT_FOLLOW);
        mob.getPersistentData().remove(PROTECT);
        clearOwnThreat(mob);
    }

    /** Native setMoveState/assignJob hooks revoke old orders immediately, without polling entities. */
    public static void nativeMoveChanged(Entity entity, Player leader, boolean follow) {
        if (!(entity instanceof PathfinderMob mob)||mob.level().isClientSide) return;
        var data=mob.getPersistentData();
        if (!data.hasUUID(EXPLICIT_FOLLOW)&&!data.hasUUID(PROTECT)) return;
        UUID expected=data.hasUUID(EXPLICIT_FOLLOW)?data.getUUID(EXPLICIT_FOLLOW):data.getUUID(PROTECT);
        if (!follow||leader==null||!expected.equals(leader.getUUID())) revokeExplicit(mob);
    }

    /** Save-time proof is generated from the current native owner, not merely the persisted protect label. */
    public static void writeNativeResume(Entity entity, CompoundTag saved) {
        saved.remove(RESUME);
        if (!(entity instanceof PathfinderMob mob)||mob.level().isClientSide||!exactMca()) return;
        var data=mob.getPersistentData();
        if (!data.hasUUID(EXPLICIT_FOLLOW)) return;
        UUID owner=data.getUUID(EXPLICIT_FOLLOW);
        if (!mob.isAlive()||!McaBridge.isMcaVillagerAdult(mob)||!"FOLLOW".equals(moveState(mob))
            ||McaBridge.getFollowingPlayerUuid(mob).filter(owner::equals).isEmpty()) {
            revokeExplicit(mob);return;
        }
        CompoundTag resume=new CompoundTag();
        resume.putUUID("actor",mob.getUUID());resume.putUUID("owner",owner);
        resume.putBoolean("protect",data.hasUUID(PROTECT)&&owner.equals(data.getUUID(PROTECT))&&supplementalCombat(mob));
        saved.put(RESUME,resume);
    }

    /** Never activates during an editor read on an already loaded native actor. */
    public static void readNativeResume(Entity entity, CompoundTag saved) {
        if (!(entity instanceof PathfinderMob mob)||!(mob.level() instanceof ServerLevel level)||!exactMca())return;
        LOADED_RESUMES.remove(mob);
        if (level.getEntity(mob.getUUID())==mob) return;
        var resume=saved.getCompound(RESUME);
        if(resume.hasUUID("actor")&&resume.hasUUID("owner")&&mob.getUUID().equals(resume.getUUID("actor")))
            LOADED_RESUMES.put(mob,new Resume(resume.getUUID("actor"),resume.getUUID("owner"),resume.getBoolean("protect")));
    }

    /** A single loaded-entity join check; no chunk loading or global player/entity scan.
     * If the same owner isn't already in this loaded neighborhood, discard the resume and require native Follow again. */
    @SubscribeEvent public static void rejoin(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof PathfinderMob mob)||!(event.getLevel() instanceof ServerLevel level))return;
        Resume resume=LOADED_RESUMES.remove(mob);
        if (resume==null) {
            // Old or rejected serialized tags alone grant nothing. Respect an existing live native bond.
            if ((mob.getPersistentData().hasUUID(EXPLICIT_FOLLOW)||mob.getPersistentData().hasUUID(PROTECT))
                && McaBridge.getFollowingPlayerUuid(mob).isEmpty()) revokeExplicit(mob);
            return;
        }
        if (!exactMca()||!mob.getUUID().equals(resume.actor())||!mob.isAlive()||!McaBridge.isMcaVillagerAdult(mob)
            ||!"FOLLOW".equals(moveState(mob))) {revokeExplicit(mob);return;}
        var owner=level.getServer().getPlayerList().getPlayer(resume.owner());
        if(owner==null||!owner.isAlive()||owner.isSpectator()||owner.level()!=level||level.getPlayerByUUID(resume.owner())!=owner
            ||mob.distanceToSqr(owner)>COMMAND_RANGE_SQ){revokeExplicit(mob);return;}
        var nativeOwner=McaBridge.getFollowingPlayerUuid(mob);
        if(nativeOwner.isPresent()&&!nativeOwner.get().equals(resume.owner())){revokeExplicit(mob);return;}
        if(nativeOwner.isEmpty()&&!nativeMove(mob,owner,"FOLLOW")){revokeExplicit(mob);return;}
        if(!nativeFollower(mob,owner)){revokeExplicit(mob);return;}
        mob.getPersistentData().putUUID(EXPLICIT_FOLLOW,resume.owner());
        if(resume.protect()&&supplementalCombat(mob))mob.getPersistentData().putUUID(PROTECT,resume.owner());
        else mob.getPersistentData().remove(PROTECT);
    }

    private static boolean safeThreat(PathfinderMob mob, ServerPlayer owner, LivingEntity attacker) {
        return attacker != null && attacker != mob && attacker != owner && attacker.isAlive()
                && attacker.level() == mob.level() && attacker instanceof Enemy
                && SIMPLE_HOSTILES.contains(attacker.getType()) && !attacker.hasCustomName()
                && !mob.isAlliedTo(attacker) && !attacker.isAlliedTo(mob)
                && !owner.isAlliedTo(attacker) && !attacker.isAlliedTo(owner)
                && mob.distanceToSqr(owner) <= DEFENSE_RANGE_SQ && mob.distanceToSqr(attacker) <= DEFENSE_RANGE_SQ
                && owner.distanceToSqr(attacker) <= DEFENSE_RANGE_SQ && mob.canAttack(attacker);
    }

    /** Called only after actual positive damage to a native follower's leader, not by random proximity. */
    public static boolean offerThreat(PathfinderMob mob, ServerPlayer owner, LivingEntity attacker) {
        if (!(mob.level() instanceof ServerLevel level) || !isProtecting(mob, owner) || !supplementalCombat(mob)
                || !safeThreat(mob, owner, attacker) || !mob.getSensing().hasLineOfSight(attacker)) return false;
        LivingEntity previous = McaBridge.getCurrentAttackTarget(mob);
        Threat old = THREATS.get(mob);
        if (previous != null && (old == null || !previous.getUUID().equals(old.attacker()) || previous != attacker)) return false;
        THREATS.put(mob, new Threat(owner.getUUID(), attacker.getUUID(), level.getGameTime() + THREAT_TICKS));
        if (mob.goalSelector.getAvailableGoals().stream().noneMatch(g -> g.getGoal() instanceof ProtectGoal))
            mob.goalSelector.addGoal(4, new ProtectGoal(mob));
        McaBridge.setAttackTarget(mob, attacker);
        if (mob.getTarget() != attacker) { clearOwnThreat(mob); return false; }
        return true;
    }

    private static void clearOwnThreat(PathfinderMob mob) {
        Threat old = THREATS.remove(mob);
        if (old != null) McaBridge.clearAttackTargetIfMatches(mob, old.attacker());
    }

    @SubscribeEvent public static void damaged(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer owner) || !(owner.level() instanceof ServerLevel level)
                || !(event.getSource().getEntity() instanceof LivingEntity attacker)
                || !Float.isFinite(event.getNewDamage()) || event.getNewDamage() <= 0
                || !SIMPLE_HOSTILES.contains(attacker.getType())) return;
        int helped = 0;
        for (PathfinderMob mob : level.getEntitiesOfClass(PathfinderMob.class, owner.getBoundingBox().inflate(12),
                candidate -> candidate.getPersistentData().hasUUID(PROTECT) && candidate.getPersistentData().getUUID(PROTECT).equals(owner.getUUID()))) {
            if (offerThreat(mob, owner, attacker) && ++helped >= MAX_HELPERS) break;
        }
    }

    private static final class ProtectGoal extends MeleeAttackGoal {
        final PathfinderMob mob;
        ProtectGoal(PathfinderMob mob) { super(mob, 1.0, false); this.mob=mob; }
        private boolean validThreat() {
            Threat t = THREATS.get(mob);
            if (t == null) return false;
            if (!(mob.level() instanceof ServerLevel level)) { clearOwnThreat(mob); return false; }
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(t.owner());
            if (owner == null || level.getGameTime() > t.until() || !isProtecting(mob, owner) || !supplementalCombat(mob)
                    || mob.getTarget() == null || !t.attacker().equals(mob.getTarget().getUUID())
                    || !safeThreat(mob, owner, mob.getTarget())) { clearOwnThreat(mob); return false; }
            return true;
        }
        @Override public boolean canUse() { return validThreat() && super.canUse(); }
        @Override public boolean canContinueToUse() { return validThreat() && super.canContinueToUse(); }
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        var root = Commands.literal("hearthwright_follower");
        for (Order order : Order.values()) {
            root.then(Commands.literal(order.name().toLowerCase(java.util.Locale.ROOT))
                    .then(Commands.argument("npc", EntityArgument.entity()).executes(ctx -> {
                if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) return 0;
                Entity npc=EntityArgument.getEntity(ctx,"npc");
                if (order(player,npc,order)) {
                    ctx.getSource().sendSuccess(() -> Component.literal(order == Order.WAIT
                        ? "Waiting. Use MCA Follow to recruit again." : "Follower order: " + order.name()), false);
                    return 1;
                }
                if (NativeTensuraFollowerOrders.order(player,npc,order)) {
                    ctx.getSource().sendSuccess(() -> Component.literal("Native Tensura subordinate order: "+order.name()),false);
                    return 1;
                }
                ctx.getSource().sendFailure(Component.literal("Requires your nearby native MCA follower or permanently named Tensura goblin; guards/adventurers retain native defense."));
                return 0;
            })));
        }
        event.getDispatcher().register(root);
    }
}
