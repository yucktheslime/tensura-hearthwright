package dev.yucktheslime.tensurahearthwright.modules.roleplay.story;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinKidnappingService;
import dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinSocietySavedData;
import dev.yucktheslime.tensurahearthwright.modules.goblin.NativeTensuraGoblinSociety;
import dev.yucktheslime.tensurahearthwright.modules.goblin.TensuraGoblinAccess;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryRules.Hit;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryRules.Role;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Cost;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Fate;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Group;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Kind;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Party;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryScript.Step;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The camp of a story: puts it up, keeps everybody in place while there is talk, lets them fight, leave or stay, and clears it away again. */
final class StoryStage {
    /** On everybody in the camp: the story they belong to, and where they stand. */
    private static final String TAG = "hw_story", POST = "hw_story_post";
    /** On everybody who is there to talk. The players' games get to see it, and then a right-click on them doesn't also shoot the bow in the hand. */
    private static final ResourceLocation TALKS = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "story_talks");
    private static final int SEE = 80, FIND = 14, LOSE = 40, WARN = 30, STRIKE = 45;

    private StoryStage() {}

    // ---- where ----

    /** Open, level ground outside the village. Null when there is none in the loaded land. */
    static BlockPos site(ServerLevel level, McaHome home, StoryScript.Site site) {
        for (int i = 0; i < 48; i++) {
            double angle = level.random.nextDouble() * Math.PI * 2, edge = 0;
            while (edge < 160 && home.contains(off(home.center(), angle, edge), 0)) edge += 4;
            double near = Math.max(site.near(), edge + 14);
            BlockPos camp = ground(level, off(home.center(), angle, near + level.random.nextDouble() * (site.far() - site.near())));
            if (camp != null && Math.abs(camp.getY() - home.center().getY()) <= 24 && flat(level, camp)
                && !NativeTensuraGoblinSociety.isInTensuraGoblinVillage(level, camp)) return camp;
        }
        return null;
    }

    private static BlockPos off(BlockPos from, double angle, double far) {
        return from.offset((int) Math.round(Math.cos(angle) * far), 0, (int) Math.round(Math.sin(angle) * far));
    }

    /** The free block on top of the land here. Null when it isn't loaded, or there is water, lava or nothing to stand on. */
    private static BlockPos ground(ServerLevel level, BlockPos at) {
        if (!level.isLoaded(at)) return null;
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
        BlockState under = level.getBlockState(top.below()), here = level.getBlockState(top);
        return under.getFluidState().isEmpty() && under.isFaceSturdy(level, top.below(), Direction.UP) && here.canBeReplaced() && here.getFluidState().isEmpty() ? top : null;
    }

    /** Level and wild: not on somebody's roof, road or field. */
    private static boolean flat(ServerLevel level, BlockPos camp) {
        for (int i = 0; i < 8; i++) {
            BlockPos g = ground(level, off(camp, i * Math.PI / 4, 4));
            if (g == null || Math.abs(g.getY() - camp.getY()) > 2 || !wild(level, g)) return false;
        }
        return wild(level, camp);
    }

    private static boolean wild(ServerLevel level, BlockPos at) { return level.getBlockState(at.below()).is(BlockTags.OVERWORLD_CARVER_REPLACEABLES); }

    private static double towards(BlockPos from, BlockPos to) { return Math.atan2(to.getZ() - from.getZ(), to.getX() - from.getX()); }

    /** A place to stand around the fire, near the wanted one if that is blocked. */
    private static BlockPos post(ServerLevel level, BlockPos camp, double angle, double out) {
        for (double turn : new double[] {0, 0.4, -0.4, 0.8, -0.8}) {
            BlockPos g = ground(level, off(camp, angle + turn, out));
            if (g != null && Math.abs(g.getY() - camp.getY()) <= 3) return g;
        }
        return off(camp, angle, out);
    }

    /** For the quest tracker: the leader when he is in sight, otherwise the camp. */
    static Optional<?> whereTo(ServerPlayer player, String story, ServerLevel level) {
        StoryRecord r = level == level.getServer().overworld() ? StorySavedData.get(level).of(player.getUUID(), story) : null;
        if (r == null || r.cleared) return Optional.empty();
        Mob leader = mob(level, r.leader);
        return Optional.ofNullable(QuestsLink.marker(leader == null ? r.camp : leader.blockPosition(), level, StoryText.ours("camp", r.leaderName), FIND));
    }

    // ---- who ----

    static Mob mob(ServerLevel level, UUID id) { return id != null && level.getEntity(id) instanceof Mob m && m.isAlive() ? m : null; }

    /** The leader and his people who are still alive and loaded. Without the captive. */
    private static List<Mob> people(ServerLevel level, StoryRecord r) {
        List<Mob> out = new ArrayList<>();
        if (mob(level, r.leader) != null) out.add(mob(level, r.leader));
        for (UUID u : r.crew) if (mob(level, u) != null) out.add(mob(level, u));
        return out;
    }

    static boolean tagged(Entity e) { return e != null && e.getPersistentData().hasUUID(TAG); }

    /** The story somebody belongs to. Null for everybody else, and for leftovers of a story that is over. */
    static StoryRecord of(Entity e) {
        if (!tagged(e) || !(e.level() instanceof ServerLevel level)) return null;
        StoryRecord r = StorySavedData.get(level).find(e.getPersistentData().getUUID(TAG));
        return r == null || r.cleared ? null : r;
    }

    static Role role(StoryRecord r, Entity e) { return e.getUUID().equals(r.leader) ? Role.LEADER : e.getUUID().equals(r.captive) ? Role.CAPTIVE : Role.CREW; }

    private static void tag(Mob m, StoryRecord r, BlockPos post) {
        m.getPersistentData().putUUID(TAG, r.id);
        m.getPersistentData().putLong(POST, post.asLong());
        m.setPersistenceRequired();
        m.setNoAi(true);
        AttributeInstance health = m.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.addOrReplacePermanentModifier(new AttributeModifier(TALKS, 0, AttributeModifier.Operation.ADD_VALUE)); // a mark, it changes nothing
    }

    private static void noMoreTalk(Mob m) {
        AttributeInstance health = m == null ? null : m.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.removeModifier(TALKS);
    }

    /** Asked in the player's own game, which knows nothing else about stories. */
    static boolean talks(Entity e) {
        AttributeInstance health = e instanceof LivingEntity who ? who.getAttribute(Attributes.MAX_HEALTH) : null;
        return health != null && health.getModifier(TALKS) != null;
    }

    private static void untag(Mob m) {
        m.getPersistentData().remove(TAG);
        m.getPersistentData().remove(POST);
        noMoreTalk(m);
        m.setNoAi(false);
    }

    /** Whether these people exist in this game at all. */
    static boolean known(StoryScript s) {
        boolean goblins = s.leader().kind() == Kind.GOBLIN || s.leader().kind() == Kind.HOBGOBLIN;
        for (Group g : s.others()) goblins |= g.kind() == Kind.GOBLIN || g.kind() == Kind.HOBGOBLIN;
        return !goblins || TensuraGoblinAccess.isTensuraAvailable();
    }

    static ItemStack stack(String item, int count) {
        Item i = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(item)).orElse(null);
        return i == null ? ItemStack.EMPTY : new ItemStack(i, count);
    }

    // ---- putting it up ----

    private static Mob person(ServerLevel level, StoryRecord r, Kind kind, int nth, String holds, double angle, double out) {
        BlockPos at = post(level, r.camp, angle, out);
        Mob m = switch (kind) {
            case GOBLIN, HOBGOBLIN -> TensuraGoblinAccess.createGoblin(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, TensuraGoblinAccess.GENDER_MALE, kind == Kind.HOBGOBLIN);
            case TRICKSTER -> EntityType.ILLUSIONER.create(level);
            case OUTLAW -> EntityType.PILLAGER.create(level);
            case HERALD -> EntityType.WITHER_SKELETON.create(level);
            case MOURNER -> nth % 2 == 0 ? EntityType.SKELETON.create(level) : EntityType.ZOMBIE.create(level);
        };
        if (m == null) return null;
        m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, (float) Math.toDegrees(angle) - 90, 0);
        ItemStack held = stack(holds, 1);
        if (!held.isEmpty()) {
            m.setItemSlot(EquipmentSlot.MAINHAND, held);
            m.setDropChance(EquipmentSlot.MAINHAND, 0);
        }
        m.setCanPickUpLoot(false);
        tag(m, r, at);
        return m;
    }

    /** False when somebody could not be made or another mod refused them; then nobody is left standing. */
    private static boolean raise(ServerLevel level, StorySavedData data, StoryRecord r, StoryScript s) {
        double home = towards(r.camp, r.center);
        Mob leader = person(level, r, s.leader().kind(), 0, s.leader().holds(), home, 2.6);
        if (leader == null) return false;
        leader.setCustomName(Component.literal(r.leaderName));
        leader.setCustomNameVisible(true);
        AttributeInstance health = leader.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && health.getBaseValue() < s.leader().health()) health.setBaseValue(s.leader().health());
        leader.setHealth(leader.getMaxHealth());

        List<Mob> all = new ArrayList<>(List.of(leader));
        List<String> authoredHolds = new ArrayList<>(List.of(s.leader().holds()));
        int count = s.others().stream().mapToInt(Group::count).sum(), nth = 0;
        for (Group g : s.others()) for (int i = 0; i < g.count(); i++, nth++) {
            all.add(person(level, r, g.kind(), nth, g.holds(), home + Math.PI * (0.4 + 1.2 * (nth + 0.5) / count), 3.4));
            authoredHolds.add(g.holds());
        }
        Mob captive = s.captive() == null ? null : tie(level, data, r, leader, home + Math.PI);
        if (s.captive() != null) all.add(captive);

        r.leader = leader.getUUID();
        r.captive = captive == null ? null : captive.getUUID();
        r.crew.clear();
        r.raised = true;
        boolean ok = true;
        for (int i = 0; i < all.size(); i++) {
            Mob m = all.get(i);
            // Fresh authored equipment is not a natural-spawn loot roll. Some optional mods
            // (MCA Outlaws) clear an illager's main hand during EntityJoinLevelEvent, turning
            // our freshly scripted armed captain into a surrendered actor before any duel.
            // Restore only this just-created actor's intended item once, if the join cleared it.
            // Never rearm already spawned, genuinely disarmed or surrendered native actors.
            ItemStack authoredHand = m == null || i >= authoredHolds.size() ? ItemStack.EMPTY : stack(authoredHolds.get(i), 1);
            ok = ok && m != null && level.addFreshEntity(m);
            if (ok && m != captive && !authoredHand.isEmpty() && m.getMainHandItem().isEmpty()) {
                m.setItemSlot(EquipmentSlot.MAINHAND, authoredHand);
                m.setDropChance(EquipmentSlot.MAINHAND, 0);
            }
            if (ok && m != leader && m != captive) r.crew.add(m.getUUID());
        }
        data.setDirty();
        if (!ok) {
            for (Mob m : all) if (m != null) m.discard();
            return false;
        }
        // Hay under a campfire makes the tall smoke that can be seen from the village.
        level.setBlockAndUpdate(r.camp, Blocks.HAY_BLOCK.defaultBlockState());
        Block fire = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(s.site().fire())).orElse(Blocks.CAMPFIRE);
        BlockState burning = fire.defaultBlockState();
        if (burning.hasProperty(CampfireBlock.SIGNAL_FIRE)) burning = burning.setValue(CampfireBlock.SIGNAL_FIRE, true);
        if (level.getBlockState(r.camp.above()).canBeReplaced()) level.setBlockAndUpdate(r.camp.above(), burning);
        if (captive != null) {
            r.cage = captive.blockPosition();
            cage(level, r.cage, true);
        }
        return true;
    }

    /** Iron bars around the prisoner, two high, wherever there is room. Her rescuer opens them, and so does a raider who means it. */
    private static void cage(ServerLevel level, BlockPos at, boolean shut) {
        List<BlockPos> bars = new ArrayList<>();
        for (int y = 0; y < 2; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            BlockPos p = at.offset(x, y, z);
            if (x == 0 && z == 0) continue;
            if (shut && level.getBlockState(p).canBeReplaced()) level.setBlockAndUpdate(p, Blocks.IRON_BARS.defaultBlockState());
            if (level.getBlockState(p).is(Blocks.IRON_BARS)) bars.add(p);
        }
        for (BlockPos p : bars) {
            if (shut) level.setBlockAndUpdate(p, Block.updateFromNeighbourShapes(level.getBlockState(p), level, p)); // joins them up
            else level.removeBlock(p, false);
        }
    }

    /** The one who was really taken from this village, if there is one, otherwise a new adult MCA villager. Not in the world yet. */
    private static Mob tie(ServerLevel level, StorySavedData data, StoryRecord r, Mob leader, double angle) {
        BlockPos at = post(level, r.camp, angle, 6);
        GoblinSocietySavedData lost = GoblinSocietySavedData.get(level);
        LivingEntity who = null;
        if (!r.missing.isEmpty() && !lost.isAlreadyRescued(r.missing) && level.getEntity(UUID.fromString(r.missing)) == null) {
            who = lost.getMissingPerson(r.missing).map(m -> GoblinKidnappingService.recreate(level, m)).orElse(null);
        }
        if (who == null) r.missing = "";
        else lost.markRescued(r.missing); // her poster is settled while she is here; given back if nobody frees her
        if (who == null) {
            who = TensuraGoblinAccess.createFemaleMcaVillager(level);
            if (!(who instanceof Mob fresh)) return null;
            fresh.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
            fresh.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
            fresh.setCustomName(Component.literal(r.captiveName));
            if (!TensuraGoblinAccess.isAdultFemaleMcaVillager(fresh)) return null;
        }
        if (!(who instanceof Mob m)) return null;
        m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        GoblinKidnappingService.restrainCaptive(m, leader.getUUID(), false);
        tag(m, r, at);
        data.setDirty();
        return m;
    }

    // ---- every second ----

    /** False when the camp could not be put up; the story can't go on then. p: the one who took the quest, null while offline. */
    static boolean tick(ServerLevel level, StorySavedData data, StoryRecord r, StoryScript s, ServerPlayer p) {
        long now = level.getGameTime();
        double far = p != null && p.level() == level && p.isAlive() && !p.isSpectator() ? Math.sqrt(p.distanceToSqr(Vec3.atCenterOf(r.camp))) : 9999;
        if (!r.raised) {
            Step step = s.steps().get(r.step);
            return far >= SEE || step == null || step.ending() || !level.isLoaded(r.camp) || raise(level, data, r, s);
        }
        if (r.homeAt > 0 && now >= r.homeAt) bringHome(level, data, r);
        if (r.cleared) return true;
        if (r.goneAt > 0) {
            if (now >= r.goneAt) clear(level, data, r);
            return true;
        }
        if (r.leaderDown) return true; // the quest needs a moment to notice
        if (mob(level, r.leader) != null) r.unseen = 0;
        else if (far < 32 && ++r.unseen >= 10) {
            // Gone without a fight: removed by a command, or by something that asks nobody. The story goes on instead of hanging.
            r.hostile = r.leaderDown = true;
            data.setDirty();
            return true;
        }
        if (r.party == Party.WAIT) {
            if (!r.found && far < FIND) {
                r.found = true;
                data.setDirty();
            }
            if (s.leader().kind() == Kind.HERALD && now / 20 % 9 == 0) level.playSound(null, r.camp, SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 4, 0.6f);
        }
        if (r.party == Party.FIGHT || r.party == Party.DUEL) fight(level, r, s, p, far);
        return true;
    }

    private static void fight(ServerLevel level, StoryRecord r, StoryScript s, ServerPlayer p, double far) {
        if (far > LOSE ? r.resting || ++r.away >= 5 : r.resting && far > FIND) {
            rest(level, r);
            return;
        }
        if (far > LOSE) return;
        r.away = 0;
        if (r.resting) {
            wake(level, r, s, p);
            return;
        }
        for (Mob m : people(level, r)) {
            if (r.party == Party.DUEL && !m.getUUID().equals(r.leader)) continue;
            if (m.isNoAi()) m.setNoAi(false);
            if (m.getTarget() == null || !m.getTarget().isAlive()) attack(m, p);
        }
        Mob captive = r.party == Party.FIGHT ? mob(level, r.captive) : null;
        Mob raider = captive == null ? null : r.crew.stream().map(u -> mob(level, u)).filter(m -> m != null)
            .min(Comparator.comparingDouble(m -> m.distanceToSqr(captive))).orElse(null);
        if (raider == null) return; // nobody left to hurt her
        if (++r.fighting == WARN) shout(level, s, r, s.line("threat"));
        if (r.fighting == STRIKE && r.cage != null) cage(level, r.cage, false);
        if (r.fighting >= STRIKE) attack(raider, captive);
    }

    /** The first blow, or the hero is back: the leader shouts and everybody who may fights. */
    static void wake(ServerLevel level, StoryRecord r, StoryScript s, ServerPlayer p) {
        r.resting = false;
        r.fighting = r.away = 0;
        for (Mob m : people(level, r)) noMoreTalk(m);
        noMoreTalk(mob(level, r.captive));
        Step step = s.steps().get(r.step);
        shout(level, s, r, r.party == Party.DUEL && step != null ? step.line() : s.line("hostile"));
        if (!r.leaderDown) fight(level, r, s, p, 0);
    }

    /** The hero is dead or far away: everybody back to their places, and well again. They won't talk any more, though. */
    static void rest(ServerLevel level, StoryRecord r) {
        if (!r.resting && r.cage != null && mob(level, r.captive) != null) cage(level, r.cage, true);
        r.resting = true;
        r.fighting = 0;
        for (Mob m : people(level, r)) {
            if (m.isNoAi()) continue; // has been standing here all the time
            calm(m);
            m.setNoAi(true);
            m.setHealth(m.getMaxHealth());
            BlockPos post = BlockPos.of(m.getPersistentData().getLong(POST));
            m.moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, m.getYRot(), 0);
        }
    }

    /** The chief has a true name now. Weapons down, all of you; the quest has the ending for it in a moment. */
    static void kneel(ServerLevel level, StoryRecord r) {
        r.party = Party.LEAVE;
        for (Mob m : people(level, r)) {
            calm(m);
            m.setNoAi(true);
        }
    }

    /** Some of these look for a target themselves, goblins and villagers go by memory. */
    private static void attack(Mob m, LivingEntity target) {
        m.setTarget(target);
        m.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, target);
    }

    private static void calm(Mob m) {
        m.setTarget(null);
        m.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        m.setLastHurtByMob(null);
        m.getNavigation().stop();
    }

    /** Whoever stands still looks at the hero. */
    static void turnHeads(ServerLevel level, StoryRecord r) {
        if (!r.raised || r.cleared || r.player == null) return;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(r.player);
        if (p == null || p.level() != level || p.distanceToSqr(Vec3.atCenterOf(r.camp)) > 24 * 24) return;
        for (Mob m : people(level, r)) {
            if (!m.isNoAi()) continue;
            float yaw = (float) Math.toDegrees(Math.atan2(p.getZ() - m.getZ(), p.getX() - m.getX())) - 90;
            m.setYRot(yaw);
            m.setYHeadRot(yaw);
            m.setYBodyRot(yaw);
        }
    }

    static void shout(ServerLevel level, StoryScript s, StoryRecord r, String key) {
        Mob leader = mob(level, r.leader);
        if (leader != null && key != null) StoryText.callOut(level, r, leader, r.leaderName, StoryText.of(key, s, r, r.playerName));
    }

    // ---- a new step of the quest ----

    static void turn(ServerLevel level, StorySavedData data, StoryRecord r, StoryScript s, Step step, ServerPlayer p) {
        if (step.captive() == Fate.FREE) free(level, r, s, p);
        if (!step.spoils().isEmpty()) give(p, r, step.spoils());
        Party before = r.party;
        r.party = step.party();
        data.setDirty();
        if (!r.raised) { // over before anybody went there
            r.cleared |= step.ending();
            return;
        }
        switch (step.party()) {
            case FIGHT, DUEL -> {
                if (before != step.party()) wake(level, r, s, p); // otherwise it already began with the first blow
            }
            case LEAVE -> {
                boolean dead = s.leader().kind() == Kind.HERALD;
                r.goneAt = level.getGameTime() + (dead ? 60 : 200);
                BlockPos away = off(r.camp, towards(r.center, r.camp), 24);
                for (Mob m : people(level, r)) {
                    calm(m);
                    m.setNoAi(dead);
                    BlockPos to = ground(level, away);
                    if (!dead && to != null) m.getNavigation().moveTo(to.getX(), to.getY(), to.getZ(), 1.1);
                }
            }
            case ALLY -> {
                for (Mob m : people(level, r)) {
                    calm(m);
                    untag(m);
                    m.getPersistentData().putBoolean(TensuraGoblinAccess.TAG_ALLIED, true);
                    m.getPersistentData().putUUID(TensuraGoblinAccess.TAG_OWNER, p.getUUID());
                }
                r.cleared = true; // they live here now, with their fire
            }
            case WAIT -> {}
        }
    }

    /** What the leader hands over on the spot. What the villager pays is in the quest file. */
    private static void give(ServerPlayer p, StoryRecord r, List<Cost> spoils) {
        MutableComponent list = Component.empty();
        for (Cost c : spoils) {
            ItemStack stack = stack(c.item(), c.count());
            if (stack.isEmpty()) continue;
            list.append(list.getSiblings().isEmpty() ? "" : ", ").append(c.count() + " × ").append(stack.getHoverName());
            p.getInventory().placeItemBackInInventory(stack);
        }
        if (!list.getSiblings().isEmpty()) p.sendSystemMessage(StoryText.ours("spoils", r.leaderName, list));
    }

    private static void free(ServerLevel level, StoryRecord r, StoryScript s, ServerPlayer p) {
        Mob captive = mob(level, r.captive);
        if (captive == null || !tagged(captive)) return;
        untag(captive);
        if (r.cage != null) cage(level, r.cage, false);
        GoblinKidnappingService.releaseCaptiveInPlace(captive);
        McaBridge.modHearts(captive, p, 40);
        StoryText.callOut(level, r, captive, r.captiveName, StoryText.of(s.captive().freed(), s, r, r.playerName));
        r.homeAt = level.getGameTime() + 400;
    }

    /** She has had time to thank everybody; now she is back in the village, near the one who asked for her. */
    private static void bringHome(ServerLevel level, StorySavedData data, StoryRecord r) {
        Mob captive = mob(level, r.captive);
        if (captive == null) return; // unloaded; the next time somebody passes
        r.homeAt = 0;
        r.captive = null;
        data.setDirty();
        if (captive.blockPosition().closerThan(r.center, 40)) return;
        Entity giver = level.getEntity(r.giver);
        BlockPos door = giver != null ? giver.blockPosition() : level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, r.center);
        level.getChunkAt(door);
        captive.getNavigation().stop();
        captive.teleportTo(door.getX() + 0.5, door.getY(), door.getZ() + 0.5);
    }

    // ---- clearing it away ----

    /** Everybody goes, the fire too. A prisoner who was not freed goes with them; a really missing one is missing again. */
    static void clear(ServerLevel level, StorySavedData data, StoryRecord r) {
        if (r.homeAt > 0) bringHome(level, data, r);
        if (!r.raised || r.cleared) return;
        r.cleared = true;
        List<Mob> all = people(level, r);
        if (r.captive != null && r.homeAt == 0 && !r.captiveDead) {
            if (mob(level, r.captive) != null) all.add(mob(level, r.captive));
            if (!r.missing.isEmpty()) GoblinSocietySavedData.get(level).reopen(r.missing);
        }
        for (Mob m : all) {
            level.sendParticles(m instanceof Enemy ? ParticleTypes.SOUL : ParticleTypes.POOF, m.getX(), m.getY() + 1, m.getZ(), 14, 0.3, 0.6, 0.3, 0.03);
            m.discard();
        }
        // This newly completed camp still clears immediately when loaded; a historical backlog
        // cannot delay its cleanup or trigger a full scan during a player's quest turn-in.
        retireSite(level, data, r.camp);
        if (r.cage != null) retireSite(level, data, r.cage);
        data.setDirty();
    }

    private static void retireSite(ServerLevel level, StorySavedData data, BlockPos at) {
        data.queueEmber(at);
        if (cleanEmber(level, at)) data.cleanedEmber(at);
    }

    private static boolean cleanEmber(ServerLevel level, BlockPos at) {
        // Cage removal also reads adjacent columns. At chunk borders do not implicitly load
        // the other chunk just to clear an old site; leave the complete cleanup queued.
        if (!level.isLoaded(at) || !level.isLoaded(at.offset(-1, 0, -1)) || !level.isLoaded(at.offset(1, 0, -1))
            || !level.isLoaded(at.offset(-1, 0, 1)) || !level.isLoaded(at.offset(1, 0, 1))) return false;
        if (level.getBlockState(at.above()).getBlock() instanceof CampfireBlock) level.removeBlock(at.above(), false);
        if (level.getBlockState(at).is(Blocks.HAY_BLOCK)) level.removeBlock(at, false);
        cage(level, at, false);
        return true;
    }

    /** Deferred fires and cages: bounded fair rotation, no forced chunks and no lost pending cleanup. */
    static void sweep(ServerLevel level, StorySavedData data) {
        data.sweepEmbers(at -> cleanEmber(level, at));
    }

    // ---- what happens to them ----

    static void hurt(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        StoryRecord r = of(victim);
        if (r == null) return;
        Entity by = event.getSource().getEntity();
        boolean hero = by != null && by.getUUID().equals(r.player);
        Hit hit = StoryRules.hit(r.party, r.resting, role(r, victim), hero, by != null && of(by) == r, r.fighting >= STRIKE);
        if (hit == Hit.NOTHING) event.setCanceled(true);
        if (hit == Hit.START && by instanceof ServerPlayer p) StoryDirector.provoke(p.serverLevel(), r, p);
    }

    static void died(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        StoryRecord r = of(dead);
        if (r == null || !(dead.level() instanceof ServerLevel level)) return;
        switch (role(r, dead)) {
            case CREW -> { return; }
            case CAPTIVE -> r.captiveDead = true;
            case LEADER -> {
                r.leaderDown = true;
                if (r.party == Party.WAIT) r.hostile = true; // by something that got past the rules above
                if (r.party == Party.DUEL && dead instanceof Mob beaten) { // he yields with the last blow
                    event.setCanceled(true);
                    beaten.setHealth(beaten.getMaxHealth() * 0.2f);
                    calm(beaten);
                    beaten.setNoAi(true);
                }
            }
        }
        StorySavedData.get(level).setDirty();
    }

    /** Nobody from the camp picks a fight by himself while there is talk, or on the way out. */
    static boolean mayAttack(Entity who, LivingEntity target) {
        // The authored alliance survives untagging and the end of the story. Its owner is not an enemy.
        if (target != null && who.getPersistentData().getBoolean(TensuraGoblinAccess.TAG_ALLIED)
            && who.getPersistentData().hasUUID(TensuraGoblinAccess.TAG_OWNER)
            && target.getUUID().equals(who.getPersistentData().getUUID(TensuraGoblinAccess.TAG_OWNER))) return false;
        StoryRecord r = target == null ? null : of(who);
        if (r == null) return true;
        return !r.resting && (r.party == Party.FIGHT || r.party == Party.DUEL && who.getUUID().equals(r.leader) && target.getUUID().equals(r.player));
    }

    /** Somebody from a camp that is long gone, coming back with old land. */
    static boolean leftover(Entity e) {
        if (!tagged(e) || of(e) != null) return false;
        TensuraHearthwrightMod.LOGGER.debug("[Stories] {} belonged to a story that is over", e);
        return true;
    }
}
