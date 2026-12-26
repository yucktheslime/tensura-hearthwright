package local.hearthwright.probe;

import dev.yucktheslime.tensurahearthwright.compat.IronsSpellsBridge;
import dev.yucktheslime.tensurahearthwright.compat.learned.DragonCombatSpellPolicy;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.GiantShots;
import dev.yucktheslime.tensurahearthwright.modules.dragon.flight.DragonDuel;
import dev.yucktheslime.tensurahearthwright.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.*;

/** Real spells and real flights of our dragons on a server. */
@GameTestHolder("hearthwright_runtime_probe")
@PrefixGameTestTemplate(false)
public final class DragonFightProbe {
    static void log(String x) { System.out.println("[DRAGONFIGHT] " + x); }

    static TrueDragonEntity dragon(GameTestHelper h, String kind, double x, double y, double z) {
        TrueDragonEntity d = ModEntities.TRUE_DRAGON.get().create(h.getLevel());
        d.configureSpecies(kind, false);
        Vec3 p = h.absoluteVec(new Vec3(x, y, z));
        d.moveTo(p.x, p.y, p.z, 0, 0);
        h.assertTrue(h.getLevel().addFreshEntity(d), "Could not add " + kind);
        return d;
    }

    /** One dragon after the other casts at a golem with this much health. */
    interface Caster { int cast(TrueDragonEntity d, LivingEntity victim); }

    static void casts(GameTestHelper h, String[] kinds, int each, double far, boolean person, Caster caster, int wanted, boolean giant) {
        List<String> bad = new ArrayList<>();
        int[] t = {0}, done = {0}; float[] size = {0, 0}; Set<String> what = new TreeSet<>();
        TrueDragonEntity[] d = {null}; Mob[] victim = {null};
        h.onEachTick(() -> {
            int now = t[0]++, k = now / each, at = now % each;
            if (k >= kinds.length) return;
            if (at == 5) {
                d[0] = dragon(h, kinds[k].split("/")[0], 8, 40, 15);
                CURRENT[0] = kinds[k].substring(kinds[k].indexOf('/') + 1);
                d[0].setYRot(-90); d[0].setYBodyRot(-90); d[0].setYHeadRot(-90); d[0].yBodyRotO = -90;
                d[0].setNoAi(true); d[0].setNoGravity(true); d[0].setHumanoidForm(person);
                victim[0] = EntityType.IRON_GOLEM.create(h.getLevel());
                victim[0].setNoAi(true); victim[0].setNoGravity(true);
                victim[0].getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); victim[0].setHealth(1000);
                Vec3 p = h.absoluteVec(new Vec3(8 + far, 41, 15)); victim[0].moveTo(p.x, p.y, p.z, 0, 0);
                h.getLevel().addFreshEntity(victim[0]);
                size[0] = size[1] = 0; what.clear();
                done[0] = caster.cast(d[0], victim[0]);
            } else if (at > 5 && at < each - 1) {
                for (Projectile s : h.getLevel().getEntitiesOfClass(Projectile.class, new AABB(d[0].position(), d[0].position()).inflate(80), s -> s.getOwner() == d[0])) {
                    what.add(BuiltInRegistries.ENTITY_TYPE.getKey(s.getType()).getPath());
                    if (s.getBbWidth() > size[0]) { size[0] = s.getBbWidth(); size[1] = s.getType().getDimensions().width(); }
                }
            } else if (at == each - 1) {
                float lost = 1000 - victim[0].getHealth();
                log(kinds[k] + (person ? " person" : " dragon") + " casts=" + done[0] + " shot=" + what + " width " + size[1] + " -> " + size[0] + " damage=" + lost);
                if (done[0] < wanted || giant && (lost < 60 || size[0] <= size[1] * 1.5f)) bad.add(kinds[k]);
                d[0].discard(); victim[0].discard();
                if (k == kinds.length - 1) { h.assertTrue(bad.isEmpty(), "These did not cast, grow or hit: " + bad); h.succeed(); }
            }
        });
    }

    @GameTest(template = "flight_floor", timeoutTicks = 1000, batch = "dragon_spells")
    public static void giantSpellsHit(GameTestHelper h) {
        h.assertTrue(IronsSpellsBridge.isAvailable(), "Iron's Spells is not there");
        // every spell of every dragon once
        String[] all = {"storm/lightning_lance", "storm/ball_lightning", "frost/icicle", "scorch/fireball", "scorch/firebolt", "chaos/magic_missile", "chaos/fireball", "elemental_earth/magic_arrow"};
        casts(h, all, 90, 36, false, (d, v) -> GiantShots.cast(d, v, List.of("irons_spellbooks:" + CURRENT[0])) ? 1 : 0, 1, true);
    }

    static final String[] CURRENT = {""};

    @GameTest(template = "flight_floor", timeoutTicks = 500, batch = "dragon_person_spells")
    public static void personSpellsWork(GameTestHelper h) {
        casts(h, new String[] {"storm", "frost", "scorch", "chaos", "elemental", "elemental_earth"}, 60, 14, true,
            (d, v) -> { int n = 0; for (int i = 0; i < 6 && v.isAlive(); i++) { if (DragonCombatSpellPolicy.tryHumanSpell(d, v)) n++; v.setHealth(1000); } return n; }, 6, false);
    }

    static void duel(GameTestHelper h, Mob a, Mob b, Runnable keepUp, String name) {
        var level = h.getLevel();
        var watcher = new net.neoforged.neoforge.common.util.FakePlayer(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "DuelWatcher"));
        Vec3 w = h.absoluteVec(new Vec3(20, 30, 15)); watcher.moveTo(w.x, w.y, w.z);
        level.players().add(watcher); // the dragons only think while somebody is near
        var here = new net.minecraft.world.level.ChunkPos(BlockPos.containing(w));
        for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) level.setChunkForced(here.x + x, here.z + z, true);
        float ha = a.getHealth(), hb = b.getHealth();
        int[] n = new int[4]; double[] top = {0, 0, 1e9, 0}; Vec3[] last = {a.position(), b.position()};
        Map<String, Integer> clips = new TreeMap<>();
        for (int t = 1; t <= 640; t++) h.runAfterDelay(t, () -> {
            if (!a.isAlive() || !b.isAlive()) return;
            watcher.setPos((a.getX() + b.getX()) / 2, Math.max(a.getY(), b.getY()) + 25, (a.getZ() + b.getZ()) / 2);
            keepUp.run();
            if (DragonDuel.fighting(a) && DragonDuel.fighting(b)) n[0]++;
            for (Mob m : List.of(a, b)) if (m instanceof TrueDragonEntity d) clips.merge(d.getActiveClip(), 1, Integer::sum);
            top[0] = Math.max(top[0], a.position().distanceTo(last[0])); top[1] = Math.max(top[1], b.position().distanceTo(last[1]));
            last[0] = a.position(); last[1] = b.position(); top[2] = Math.min(top[2], a.distanceTo(b)); top[3] = Math.max(top[3], Math.abs(a.getY() - b.getY()));
        });
        h.runAfterDelay(645, () -> {
            log(name + " ticksFighting=" + n[0] + "/640 fastest=" + top[0] + "," + top[1] + " closest=" + top[2] + " highest above=" + top[3]
                + " health " + ha + "->" + a.getHealth() + ", " + hb + "->" + b.getHealth() + " moves=" + clips);
            a.discard(); b.discard(); level.players().remove(watcher);
            for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) level.setChunkForced(here.x + x, here.z + z, false);
            h.assertTrue(n[0] > 300, name + ": they hardly fought in the air: " + n[0]);
            h.assertTrue(top[2] < 18 && top[3] > 18, name + ": no dive and no lock");
            h.succeed();
        });
    }

    @GameTest(template = "flight_floor", timeoutTicks = 800, batch = "dragon_duel_a")
    public static void trueDragonsDuel(GameTestHelper h) {
        TrueDragonEntity a = dragon(h, "scorch", 5, 45, 5), b = dragon(h, "frost", 45, 50, 20);
        a.setAirborne(true); b.setAirborne(true);
        duel(h, a, b, () -> { a.setTarget(b); b.setTarget(a); }, "scorch against frost");
    }

    @GameTest(template = "flight_floor", timeoutTicks = 800, batch = "dragon_duel_b")
    public static void iceAndFireDuel(GameTestHelper h) throws ReflectiveOperationException {
        TrueDragonEntity a = dragon(h, "scorch", 5, 45, 5);
        Mob b = (Mob) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("iceandfire:ice_dragon")).create(h.getLevel());
        b.getClass().getMethod("setAgeInDays", int.class).invoke(b, 100);
        Vec3 p = h.absoluteVec(new Vec3(45, 45, 20)); b.moveTo(p.x, p.y, p.z, 0, 0);
        h.assertTrue(h.getLevel().addFreshEntity(b), "Ice and Fire's dragon could not be added");
        b.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20000); b.setHealth(20000);
        a.setAirborne(true);
        duel(h, a, b, () -> { a.setTarget(b); b.setTarget(a); }, "scorch against Ice and Fire's ice dragon");
    }

    static Mob arrive(GameTestHelper h, EntityType<? extends Mob> type, MobSpawnType how) {
        var level = h.getLevel(); Mob m = type.create(level); Vec3 p = h.absoluteVec(new Vec3(10, 30, 10));
        m.moveTo(p.x, p.y, p.z, 0, 0); m.setNoAi(true); m.setNoGravity(true);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(m.blockPosition()), how, null);
        return level.addFreshEntity(m) ? m : null;
    }

    @GameTest(template = "flight_floor", timeoutTicks = 100, batch = "one_boss")
    public static void oneBossPerWorld(GameTestHelper h) {
        var setting = dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig.ONE_PER_WORLD_BOSSES; var before = setting.get();
        setting.set(List.of("minecraft:ravager", "minecraft:elder_guardian@spawner"));
        List<Mob> all = new ArrayList<>();
        try {
            Mob first = arrive(h, EntityType.RAVAGER, MobSpawnType.NATURAL); all.add(first);
            h.assertTrue(first != null, "The first one was stopped");
            h.assertTrue(arrive(h, EntityType.RAVAGER, MobSpawnType.NATURAL) == null, "A second one came");
            first.discard();
            h.assertTrue(arrive(h, EntityType.RAVAGER, MobSpawnType.NATURAL) == null, "It came back after its death");
            Mob egg = arrive(h, EntityType.RAVAGER, MobSpawnType.SPAWN_EGG); all.add(egg);
            h.assertTrue(egg != null, "An egg was stopped");
            h.assertTrue(arrive(h, EntityType.ELDER_GUARDIAN, MobSpawnType.NATURAL) == null, "One came in the wild that has a home");
            Mob home = arrive(h, EntityType.ELDER_GUARDIAN, MobSpawnType.SPAWNER); all.add(home);
            h.assertTrue(home != null, "Its own spawner was stopped");
            h.assertTrue(arrive(h, EntityType.ELDER_GUARDIAN, MobSpawnType.SPAWNER) == null, "Its spawner made a second one");
            Mob other = arrive(h, EntityType.WITCH, MobSpawnType.NATURAL); all.add(other);
            h.assertTrue(other != null, "A creature that is not on the list was stopped");
            log("one boss per world works");
            h.succeed();
        } finally { setting.set(before); for (Mob m : all) if (m != null) m.discard(); }
    }

    @GameTest(template = "flight_floor", timeoutTicks = 260, batch = "dragon_wounds")
    public static void woundsDoNotHealAndChaosIsTrue(GameTestHelper h) {
        TrueDragonEntity storm = dragon(h, "storm", 5, 30, 5), chaos = dragon(h, "chaos", 40, 30, 40);
        storm.setNoAi(true); chaos.setNoAi(true);
        Mob golem = arrive(h, EntityType.IRON_GOLEM, MobSpawnType.COMMAND);
        golem.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); golem.setHealth(1000);
        golem.getAttribute(Attributes.ARMOR).setBaseValue(30); golem.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(20);
        golem.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 400, 3));
        golem.hurt(h.getLevel().damageSources().mobAttack(chaos), 40);
        float lost = 1000 - golem.getHealth();
        log("chaos took " + lost + " from full armor and resistance IV");
        h.assertTrue(lost >= 119, "Chaos was softened: " + lost);
        golem.heal(50);
        h.assertTrue(golem.getHealth() == 1000 - lost, "It healed although a True Dragon wounded it");
        Mob other = arrive(h, EntityType.COW, MobSpawnType.COMMAND);
        other.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); other.setHealth(1000);
        other.hurt(h.getLevel().damageSources().mobAttack(storm), 5);
        float after = other.getHealth(); other.heal(20);
        h.assertTrue(after < 1000 && other.getHealth() == after, "The storm dragon's wound healed");
        try {
            Object no = Class.forName("io.github.manasmods.tensura.ability.SkillUtils").getMethod("shouldCancelHealing", LivingEntity.class).invoke(null, other);
            log("Tensura's own regeneration is stopped: " + no);
            h.assertTrue((Boolean) no, "Tensura would still heal it");
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        h.runAfterDelay(110, () -> {
            float now = other.getHealth(); other.heal(20);
            h.assertTrue(other.getHealth() > now, "It never heals again");
            for (Mob m : List.of(storm, chaos, golem, other)) m.discard();
            h.succeed();
        });
    }

    @GameTest(template = "flight_floor", timeoutTicks = 100, batch = "luminous")
    public static void protectionOfLuminous(GameTestHelper h) {
        var blessing = dev.yucktheslime.tensurahearthwright.modules.goblin.GoblinKingEffects.LUMINOUS_BLESSING;
        float[] lost = new float[4];
        for (int i = 0; i < 4; i++) { // zombie without and with it, spider without and with it
            Mob cow = arrive(h, EntityType.COW, MobSpawnType.COMMAND), by = arrive(h, i < 2 ? EntityType.HUSK : EntityType.SPIDER, MobSpawnType.COMMAND);
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200); cow.setHealth(200);
            if (i % 2 == 1) cow.addEffect(new net.minecraft.world.effect.MobEffectInstance(blessing, 1000, 1));
            cow.hurt(h.getLevel().damageSources().mobAttack(by), 100);
            lost[i] = 200 - cow.getHealth();
            cow.discard(); by.discard();
        }
        log("protection of Luminous: undead " + lost[0] + " -> " + lost[1] + ", others " + lost[2] + " -> " + lost[3]);
        h.assertTrue(Math.abs(lost[1] / lost[0] - 0.70f) < 0.01f && Math.abs(lost[3] / lost[2] - 0.925f) < 0.01f, "Her protection is wrong");
        var p = new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(), new com.mojang.authlib.GameProfile(UUID.randomUUID(), "Believer"));
        dev.yucktheslime.tensurahearthwright.modules.luminous.Faith.set(p, 130);
        int faith = dev.yucktheslime.tensurahearthwright.modules.luminous.Faith.of(p);
        h.assertTrue(faith == 100, "Faith is not kept right: " + faith);
        p.getInventory().items.set(20, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.POPPY));
        p.getInventory().items.set(21, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND));
        h.assertTrue(dev.yucktheslime.tensurahearthwright.modules.luminous.LuminousTalk.gift(p).is(net.minecraft.world.item.Items.DIAMOND), "The best gift is not found");
        Mob her = arrive(h, EntityType.COW, MobSpawnType.COMMAND);
        dev.yucktheslime.tensurahearthwright.modules.luminous.Faith.set(p, 79);
        String early = dev.yucktheslime.tensurahearthwright.modules.luminous.LuminousTalk.follow(p, her);
        h.assertTrue(early.equals("follow.locked") && dev.yucktheslime.tensurahearthwright.modules.luminous.LuminousTalk.with(her) == null, "She follows too early: " + early);
        dev.yucktheslime.tensurahearthwright.modules.luminous.Faith.set(p, 80);
        String now = dev.yucktheslime.tensurahearthwright.modules.luminous.LuminousTalk.follow(p, her);
        h.assertTrue(now.equals("follow") && p.getUUID().equals(dev.yucktheslime.tensurahearthwright.modules.luminous.LuminousTalk.with(her)), "She does not follow her chosen: " + now);
        var wolf = (net.minecraft.world.entity.animal.Wolf) arrive(h, EntityType.WOLF, MobSpawnType.COMMAND);
        h.assertTrue(dev.yucktheslime.tensurahearthwright.modules.luminous.LuminousTalk.master(wolf) == null, "A wild wolf has a master");
        wolf.tame(p);
        h.assertTrue(p.getUUID().equals(dev.yucktheslime.tensurahearthwright.modules.luminous.LuminousTalk.master(wolf)), "A tamed wolf has no master");
        wolf.discard();
        var sources = h.getLevel().damageSources();
        var drained = h.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
            .getHolder(net.minecraft.resources.ResourceLocation.parse("tensura:energy_drain")).orElseThrow();
        h.assertTrue(dev.yucktheslime.tensurahearthwright.modules.boss.mercy.BossYield.absolute(sources.genericKill())
            && dev.yucktheslime.tensurahearthwright.modules.boss.mercy.BossYield.absolute(sources.fellOutOfWorld())
            && !dev.yucktheslime.tensurahearthwright.modules.boss.mercy.BossYield.absolute(new net.minecraft.world.damagesource.DamageSource(drained, wolf)), "A friend could die of drained energy");
        var answers = new java.util.ArrayList<dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload.Answer>();
        for (int i = 0; i < 14; i++) answers.add(new dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload.Answer("a" + i, net.minecraft.network.chat.Component.literal("x"), net.minecraft.network.chat.Component.empty()));
        var wire = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
        dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload.CODEC.encode(wire, new dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload("s", "t", 1, net.minecraft.network.chat.Component.empty(), net.minecraft.network.chat.Component.empty(), answers));
        h.assertTrue(dev.yucktheslime.tensurahearthwright.network.StoryTalkPayload.CODEC.decode(wire).answers().size() == 14, "A long menu does not arrive");
        var threads = new dev.yucktheslime.tensurahearthwright.modules.text.TextThreads();
        UUID anna = UUID.randomUUID();
        for (int i = 0; i < 50; i++) threads.add(p.getUUID(), anna, i == 0 ? "Anna" : "", new dev.yucktheslime.tensurahearthwright.modules.text.TextThreads.Line(i % 2 == 0, net.minecraft.network.chat.Component.literal("line " + i), 1), i);
        var kept = dev.yucktheslime.tensurahearthwright.modules.text.TextThreads.load(threads.save(new net.minecraft.nbt.CompoundTag(), h.getLevel().registryAccess()), h.getLevel().registryAccess()).of(p.getUUID(), anna);
        h.assertTrue(kept.name.equals("Anna") && kept.lines.size() == 40 && kept.lines.getLast().text().getString().equals("line 49") && !kept.lines.getLast().mine(), "Messages are not kept: " + kept.name + " " + kept.lines.size());
        h.assertTrue(dev.yucktheslime.tensurahearthwright.modules.text.Texts.front("\u00a7b[Phone] \u00a7fAnna: ").equals("Anna"), "The name in front is not found");
        var small = dev.yucktheslime.tensurahearthwright.modules.social.SmallTalk.LINES;
        for (String voice : dev.yucktheslime.tensurahearthwright.modules.social.SmallTalk.VOICES) for (String act : small.keySet()) {
            boolean quiet = act.equals("flirt") && (voice.equals("milim") || voice.equals("luminous"));
            String before = "";
            for (int i = 0; i < 12; i++) {
                var line = dev.yucktheslime.tensurahearthwright.modules.social.SmallTalk.reply(voice, her, act, "Believer");
                h.assertTrue((line == null) == quiet, voice + " and " + act + ": " + line);
                if (line == null) break;
                String key = ((net.minecraft.network.chat.contents.TranslatableContents) line.getContents()).getKey();
                h.assertTrue(!key.equals(before) && net.minecraft.locale.Language.getInstance().has(key), "The same line twice, or no words for " + key);
                before = key;
            }
        }
        her.discard();
        h.succeed();
    }

    /** The road to the Star-King: a killed True Dragon counts, a tamed one counts, a wild one that dies by itself does not. */
    @GameTest(template = "flight_floor", timeoutTicks = 300, batch = "star_king")
    public static void trueDragonsAreCounted(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var hero = new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(), new com.mojang.authlib.GameProfile(UUID.randomUUID(), "DragonJudge"));
        var thrones = dev.yucktheslime.tensurahearthwright.modules.dragon.DragonThrones.get(h.getLevel());
        List<dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity> all = new java.util.ArrayList<>();
        for (String kind : List.of("elemental_earth", "elemental_sky", "elemental_wind")) {
            thrones.clear(kind);
            var d = dev.yucktheslime.tensurahearthwright.registry.ModEntities.TRUE_DRAGON.get().create(h.getLevel());
            d.configureSpecies(kind, false);
            d.setNoAi(true);
            var at = h.absolutePos(new net.minecraft.core.BlockPos(4, 3, 4));
            d.moveTo(at.getX(), at.getY(), at.getZ(), 0, 0);
            h.assertTrue(h.getLevel().addFreshEntity(d), "no " + kind);
            all.add(d);
        }
        int bosses = bosses(h.getLevel(), -1);
        log("counted before: " + dev.yucktheslime.tensurahearthwright.modules.roleplay.web.StoryWitness.count(server));
        all.get(0).setLastHurtByPlayer(hero);
        all.get(0).die(h.getLevel().damageSources().playerAttack(hero));
        all.get(1).bindPact(hero.getUUID(), dev.yucktheslime.tensurahearthwright.modules.boss.PactPath.RAISED_FROM_HATCHLING);
        all.get(2).die(h.getLevel().damageSources().fellOutOfWorld());
        bosses(h.getLevel(), bosses); // the ritual test wants a world where no boss has fallen
        h.runAfterDelay(130, () -> {
            boolean killed = dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryWeb.worldDid(server, "dragon:elemental_earth"),
                tamed = dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryWeb.worldDid(server, "dragon:elemental_sky"),
                fell = dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryWeb.worldDid(server, "dragon:elemental_wind");
            log("counted: killed " + killed + ", tamed " + tamed + ", fell by itself " + fell + ", all " + dev.yucktheslime.tensurahearthwright.modules.roleplay.web.StoryWitness.count(server));
            all.forEach(net.minecraft.world.entity.Entity::discard);
            h.assertTrue(killed && tamed && !fell, "killed " + killed + ", tamed " + tamed + ", fell by itself " + fell);
            h.succeed();
        });
    }

    /** The bosses that have fallen in this world. set below 0: only looks. */
    private static int bosses(net.minecraft.server.level.ServerLevel level, int set) {
        try {
            var c = Class.forName("dev.yucktheslime.tensurahearthwright.modules.chaos.ChaosWorld");
            var get = c.getDeclaredMethod("get", net.minecraft.server.MinecraftServer.class); get.setAccessible(true);
            var f = c.getDeclaredField("bosses"); f.setAccessible(true);
            Object world = get.invoke(null, level.getServer());
            if (set >= 0) f.setInt(world, set);
            return f.getInt(world);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
}
