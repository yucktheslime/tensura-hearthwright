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

    @GameTest(template = "flight_floor", timeoutTicks = 900, batch = "dragon_spells")
    public static void giantSpellsHit(GameTestHelper h) {
        h.assertTrue(IronsSpellsBridge.isAvailable(), "Iron's Spells is not there");
        String[] kinds = {"storm", "frost", "scorch", "chaos", "elemental", "elemental_earth", "elemental_sky", "elemental_wind", "elemental_water"};
        List<String> bad = new ArrayList<>();
        for (int k = 0; k < kinds.length; k++) {
            String kind = kinds[k];
            h.runAfterDelay(5 + k * 90, () -> {
                TrueDragonEntity d = dragon(h, kind, 8, 40, 15);
                d.setYRot(-90); d.setYBodyRot(-90); d.setYHeadRot(-90); d.yBodyRotO = -90;
                d.setNoAi(true); d.setNoGravity(true);
                var victim = EntityType.IRON_GOLEM.create(h.getLevel());
                victim.setNoAi(true); victim.setNoGravity(true);
                victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); victim.setHealth(1000);
                Vec3 p = h.absoluteVec(new Vec3(44, 41, 15)); victim.moveTo(p.x, p.y, p.z, 0, 0);
                h.getLevel().addFreshEntity(victim);
                d.setTarget(victim);
                boolean cast = GiantShots.cast(d, victim);
                float[] size = {0, 0};
                Set<String> what = new TreeSet<>();
                for (int t = 1; t < 70; t++) h.runAfterDelay(t, () -> {
                    for (Projectile s : h.getLevel().getEntitiesOfClass(Projectile.class, new AABB(d.position(), d.position()).inflate(80), s -> s.getOwner() == d)) {
                        what.add(BuiltInRegistries.ENTITY_TYPE.getKey(s.getType()).getPath()); size[0] = Math.max(size[0], s.getBbWidth()); size[1] = s.getType().getDimensions().width();
                    }
                });
                h.runAfterDelay(75, () -> {
                    float lost = 1000 - victim.getHealth();
                    log(kind + " dragon form cast=" + cast + " shot=" + what + " width " + size[1] + " -> " + size[0] + " damage=" + lost);
                    if (!cast || !what.isEmpty() && size[0] <= size[1] * 1.5f || lost < 60) bad.add(kind);
                    d.discard(); victim.discard();
                });
            });
        }
        h.runAfterDelay(20 + kinds.length * 90, () -> { h.assertTrue(bad.isEmpty(), "These did not cast, grow or hit: " + bad); h.succeed(); });
    }

    @GameTest(template = "flight_floor", timeoutTicks = 500, batch = "dragon_person_spells")
    public static void personSpellsWork(GameTestHelper h) {
        String[] kinds = {"storm", "frost", "scorch", "chaos", "elemental", "elemental_earth"};
        List<String> bad = new ArrayList<>();
        for (int k = 0; k < kinds.length; k++) {
            String kind = kinds[k];
            h.runAfterDelay(5 + k * 60, () -> {
                TrueDragonEntity d = dragon(h, kind, 10, 40, 12);
                d.setNoAi(true); d.setNoGravity(true); d.setHumanoidForm(true);
                var victim = EntityType.IRON_GOLEM.create(h.getLevel());
                victim.setNoAi(true); victim.setNoGravity(true);
                victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100000); victim.setHealth(100000);
                Vec3 p = h.absoluteVec(new Vec3(22, 40, 12)); victim.moveTo(p.x, p.y, p.z, 0, 0);
                h.getLevel().addFreshEntity(victim); d.setTarget(victim);
                int cast = 0; for (int i = 0; i < 6; i++) if (DragonCombatSpellPolicy.tryHumanSpell(d, victim)) cast++;
                log(kind + " person cast " + cast + " of 6");
                if (cast < 6) bad.add(kind);
                h.runAfterDelay(50, () -> { d.discard(); victim.discard(); });
            });
        }
        h.runAfterDelay(20 + kinds.length * 60, () -> { h.assertTrue(bad.isEmpty(), "These could not cast as a person: " + bad); h.succeed(); });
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
}
