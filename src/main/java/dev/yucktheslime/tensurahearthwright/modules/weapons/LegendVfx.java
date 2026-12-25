package dev.yucktheslime.tensurahearthwright.modules.weapons;

import dev.yucktheslime.tensurahearthwright.network.LegendVfxPayload;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Tells nearby players what a legendary power just did, so their game can draw it. Never changes damage, targets or timing.
 * Server thread only. All positions are read when the power begins, because it may kill, push or teleport what it touches.
 */
final class LegendVfx {
    private LegendVfx() {}

    private static final class Cast {
        ServerLevel level; LivingEntity holder, target; String power; int phase;
        Vec3 from, to; final List<Vec3> touched = new ArrayList<>();
    }
    private static Cast current;
    private record Recent(UUID holder, String power) {}
    private static final LinkedHashMap<Recent, Long> RECENT = new LinkedHashMap<>(64, .75f, true);
    private static long budgetTick;
    private static int budget;

    static boolean enabled() { return WeaponTraitConfig.get(WeaponTraitConfig.VFX); }

    // ---- while a power is working
    static void begin(ServerLevel level, LivingEntity holder, LivingEntity target, String power, int phase) {
        current = null;
        if (!enabled()) return;
        Cast c = new Cast();
        c.level = level; c.holder = holder; c.target = target; c.power = power; c.phase = phase;
        c.from = holder.position(); c.to = target.position();
        current = c;
    }
    /** Called for everything the power in progress affects. */
    static void touch(LivingEntity e) {
        Cast c = current;
        if (c != null && e != c.target && c.touched.size() < LegendVfxCue.MAX_POINTS) c.touched.add(middle(e));
    }
    static void end() {
        Cast c = current;
        current = null;
        if (c == null) return;
        // These two may find nothing to do: no safe place to step to, or the fallen was no boss.
        if (c.touched.isEmpty() && ("shadow_step".equals(c.power) || "world_eaters_echo".equals(c.power) && !WeaponTraitHandler.boss(c.target))) return;
        send(c.level, c.power, c.phase, c.holder, c.target, c.from, c.to, c.touched);
    }

    // ---- single moments
    static void play(LivingEntity holder, LivingEntity target, String power, int phase) { play(holder, target, power, phase, List.of()); }
    static void play(LivingEntity holder, LivingEntity target, String power, int phase, List<Vec3> points) {
        if (holder.level() instanceof ServerLevel level && enabled()) send(level, power, phase, holder, target, holder.position(), target.position(), points);
    }
    static Vec3 middle(LivingEntity e) { return new Vec3(e.getX(), e.getY() + Math.min(e.getBbHeight() * .5, 3), e.getZ()); }

    /** Powers that only change how a blow lands have no moment of their own, so they show on the hit itself. */
    static void edge(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !enabled() || !WeaponTraitHandler.majorEnabled() || WeaponTraitHandler.chaining() || !(event.getNewDamage() > 0)
            || !(event.getSource().getEntity() instanceof LivingEntity holder)) return;
        var traits = WeaponTraitHandler.active(WeaponTraitHandler.weaponOf(event.getSource(), holder));
        if (traits == null || !WeaponTraitHandler.eligibleEnemy(holder, victim)) return;
        if (traits.level("absolute_severance") > 0) play(holder, victim, "absolute_severance", LegendVfxCue.HIT);
        else if (traits.level("true_edge") > 0) play(holder, victim, "true_edge", LegendVfxCue.HIT);
        if (traits.level("spirit_bane") > 0 && LegendarySignaturePowers.spirit(victim)) play(holder, victim, "spirit_bane", LegendVfxCue.HIT);
    }

    /** The quiet look while the weapon is in hand. Hidden wielders stay hidden. */
    static void held(LivingEntity holder, WeaponTraitsComponent traits) {
        if (holder.tickCount % 48 != 0 || !(holder.level() instanceof ServerLevel level) || !enabled() || !WeaponTraitConfig.get(WeaponTraitConfig.HELD_VFX)
            || holder.isInvisible() || holder.isSpectator()) return;
        for (String power : List.of("sovereign_vitality", "skyfall", "sovereign_rally", "demon_lords_ambition", "all_seeing", "warlords_banner", "blood_tempo", "predators_gluttony")) {
            if (traits.level(power) <= 0 || !LegendarySignaturePowers.showsWhileHeld(holder, power)) continue;
            List<LivingEntity> around = switch (power) {
                case "sovereign_rally" -> LegendarySignaturePowers.allies(level, holder, 12);
                case "warlords_banner" -> LegendarySignaturePowers.allies(level, holder, 14);
                case "demon_lords_ambition" -> LegendarySignaturePowers.enemies(level, holder, holder, 10, false);
                default -> List.of();
            };
            play(holder, holder, power, LegendVfxCue.HELD, around.stream().map(LegendVfx::middle).toList());
        }
    }

    private static float radius(String power) {
        return switch (power) {
            case "world_eaters_echo" -> 16;
            case "storm_vortex", "seismic_pulse" -> 12;
            case "void_rift" -> 14;
            case "gravity_well", "rulers_command", "demon_lords_ambition" -> 10;
            case "inferno_eruption" -> 9;
            case "sovereign_rally" -> 12;
            case "warlords_banner" -> 14;
            case "all_seeing" -> 28;
            case "tidal_cage", "plague_bearer" -> 8;
            case "starfall", "law_of_collapse" -> 6;
            default -> 5;
        };
    }

    private static void send(ServerLevel level, String power, int phase, LivingEntity holder, LivingEntity target, Vec3 from, Vec3 to, List<Vec3> points) {
        long now = level.getServer().getTickCount();
        if (phase == LegendVfxCue.HIT) { // a wide swing hits many at once: one picture per power is enough
            Long last = RECENT.put(new Recent(holder.getUUID(), power), now);
            if (last != null && now >= last && now - last < 4) { RECENT.put(new Recent(holder.getUUID(), power), last); return; }
            while (RECENT.size() > 1024) { var it = RECENT.entrySet().iterator(); it.next(); it.remove(); }
        }
        if (now != budgetTick) { budgetTick = now; budget = 48; }
        if (budget-- <= 0) return;
        double[] p = new double[Math.min(LegendVfxCue.MAX_POINTS, points.size()) * 3];
        for (int i = 0; i < p.length / 3; i++) { Vec3 v = points.get(i); p[i * 3] = v.x; p[i * 3 + 1] = v.y; p[i * 3 + 2] = v.z; }
        double dx = to.x - from.x, dz = to.z - from.z;
        if (holder == target || dx * dx + dz * dz < 1e-4) { Vec3 look = Vec3.directionFromRotation(0, holder.getYRot()); dx = look.x; dz = look.z; }
        int follow = phase == LegendVfxCue.HELD ? holder.getId() : switch (power) {
            case "death_sentence" -> phase == LegendVfxCue.HIT ? target.getId() : -1;
            case "adaptive_aegis", "death_ward", "second_dawn", "blood_tempo", "bulwark" -> holder.getId();
            default -> -1;
        };
        LegendVfxCue cue = new LegendVfxCue(power, phase, follow, from.x, from.y, from.z, holder.getBbHeight(), to.x, to.y, to.z,
            target.getBbHeight(), target.getBbWidth(), radius(power), (float) Math.toDegrees(Math.atan2(dz, dx)), level.random.nextInt(), p);
        LegendVfxPayload.sendNear(level, cue);
        hear(level, holder.getUUID(), cue);
    }

    /** Tensura's ability sounds, by name. Nothing plays when Tensura is not there or the name is gone. */
    static String sound(String power, int phase) {
        String id = switch (power) {
            case "predators_gluttony" -> "ability.mist.release";
            case "abyssal_feast" -> "ability.eater.start";
            case "absolute_severance" -> "ability.swipe.start";
            case "void_rift", "starfall", "gravity_well" -> "ability.cast.space_cast";
            case "shadow_step" -> "ability.instant_move.start";
            case "mirage" -> "ability.cast.presence_concealment";
            case "mirror_reflection" -> "ability.reflection.reverse";
            case "adaptive_aegis" -> "ability.defence.activate";
            case "aegis_shatter", "law_of_collapse" -> "ability.barrier.break";
            case "final_judgment" -> "ability.disintegration.start";
            case "genocide" -> "ability.haki.start";
            case "rulers_command" -> "ability.coercion.start";
            case "death_sentence" -> phase == LegendVfxCue.SECOND ? "ability.cast.dark_cast" : "ability.debuff.activate";
            case "inferno_eruption", "ashen_wake", "world_eaters_echo" -> "ability.cast.fire_cast";
            case "glacial_prison", "winters_grasp" -> "ability.cast.ice_cast";
            case "thunder_chain", "stormcaller" -> "ability.cast.lightning_cast";
            case "storm_vortex" -> "ability.cast.wind_cast";
            case "tidal_cage" -> "ability.cast.water_cast";
            case "seismic_pulse" -> "ability.earthshatter_kick.start";
            case "second_dawn" -> "ability.cast.light_cast";
            case "death_ward", "eternal_oath", "life_reaver" -> "ability.cast.generic_heal";
            case "magicule_feedback", "crimson_pact" -> "ability.cast.energy_drain";
            case "bulwark", "blood_tempo" -> "ability.buff.activate";
            case "plague_bearer" -> phase == LegendVfxCue.SECOND ? "ability.breath.poison" : "effect.acid.sizzle";
            default -> "";
        };
        return id.isEmpty() ? "" : "tensura:" + id;
    }
    private static final LinkedHashMap<Recent, Long> HEARD = new LinkedHashMap<>(64, .75f, true);
    private static void hear(ServerLevel level, UUID holder, LegendVfxCue c) {
        if (c.phase() == LegendVfxCue.HELD || !WeaponTraitConfig.get(WeaponTraitConfig.VFX_SOUNDS)) return;
        String name = sound(c.power(), c.phase());
        if (name.isEmpty()) return;
        long now = level.getServer().getTickCount();
        Long last = HEARD.get(new Recent(holder, name));
        if (last != null && now >= last && now - last < 12) return; // fast weapons should not turn it into noise
        var event = BuiltInRegistries.SOUND_EVENT.getOptional(ResourceLocation.parse(name));
        if (event.isEmpty()) return;
        HEARD.put(new Recent(holder, name), now);
        while (HEARD.size() > 512) { var it = HEARD.entrySet().iterator(); it.next(); it.remove(); }
        level.playSound(null, c.tx(), c.ty() + 1, c.tz(), event.get(), SoundSource.PLAYERS, .55f, .95f + level.random.nextFloat() * .1f);
    }

    // ---- /hearthwright legend vfx: look at the effects without needing the weapon or a victim
    private static final class Show { UUID player; ArrayDeque<String> left; long next; }
    private static final Map<UUID, Show> SHOWS = new LinkedHashMap<>();

    static int show(ServerPlayer player, String power) {
        if (power.equals("stop")) return SHOWS.remove(player.getUUID()) == null ? 0 : 1;
        if (!power.equals("all") && !LegacyWeaponRules.isMajor(power)) return 0;
        Show s = new Show();
        s.player = player.getUUID(); s.left = new ArrayDeque<>(power.equals("all") ? LegacyWeaponRules.MAJOR_IDS : List.of(power));
        SHOWS.put(s.player, s);
        return s.left.size();
    }
    static void tick(MinecraftServer server) {
        if (SHOWS.isEmpty()) return;
        long now = server.getTickCount();
        SHOWS.values().removeIf(s -> {
            if (now < s.next) return false;
            ServerPlayer player = server.getPlayerList().getPlayer(s.player);
            if (player == null || s.left.isEmpty()) return true;
            String power = s.left.poll();
            boolean second = power.startsWith(":");
            if (second) power = power.substring(1);
            player.displayClientMessage(Component.literal(LegacyWeaponRules.displayName(power) + (second ? " (the finish)" : "")).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
            s.next = now + demo(player, power, second) + 14;
            if (!second && List.of("death_sentence", "winters_grasp", "plague_bearer").contains(power)) s.left.addFirst(":" + power);
            return s.left.isEmpty();
        });
    }
    private static int demo(ServerPlayer player, String power, boolean second) {
        Vec3 look = Vec3.directionFromRotation(0, player.getYRot()), at = player.position(), side = new Vec3(-look.z, 0, look.x);
        boolean held = List.of("sovereign_vitality", "skyfall", "sovereign_rally", "demon_lords_ambition", "all_seeing", "warlords_banner").contains(power);
        // Stand it a few steps ahead so that the player sees it from outside, also the ones that normally surround the wielder.
        Vec3 from = held || List.of("adaptive_aegis", "death_ward", "second_dawn", "blood_tempo", "mirage", "bulwark").contains(power) ? at.add(look.scale(5)) : at.add(look.scale(3.5)).add(side.scale(-2.2));
        Vec3 to = held || List.of("death_ward", "second_dawn", "blood_tempo", "mirage", "bulwark", "adaptive_aegis").contains(power) ? from : at.add(look.scale(6.5)).add(side.scale(1.2));
        double[] p = new double[12];
        for (int i = 0; i < 4; i++) { double q = i * Math.PI / 2 + .6; p[i * 3] = to.x + Math.cos(q) * 2.8; p[i * 3 + 1] = to.y + .95; p[i * 3 + 2] = to.z + Math.sin(q) * 2.8; }
        if (power.equals("shadow_step")) p = new double[] {from.x, from.y + .9, from.z, to.x, to.y + .9, to.z};
        int phase = held ? LegendVfxCue.HELD : second ? LegendVfxCue.SECOND : LegendVfxCue.HIT;
        double dx = from == to ? look.x : to.x - from.x, dz = from == to ? look.z : to.z - from.z;
        LegendVfxCue cue = new LegendVfxCue(power, phase, -1, from.x, from.y, from.z, 1.8f, to.x, to.y, to.z, 1.95f, .6f, Math.min(radius(power), 10),
            (float) Math.toDegrees(Math.atan2(dz, dx)), player.getRandom().nextInt(), p);
        LegendVfxPayload.sendNear(player.serverLevel(), cue);
        hear(player.serverLevel(), player.getUUID(), cue);
        return LegendVfxCue.life(power, phase);
    }
}
