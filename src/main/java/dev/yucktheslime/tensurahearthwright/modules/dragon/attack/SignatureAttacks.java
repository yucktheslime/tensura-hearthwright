package dev.yucktheslime.tensurahearthwright.modules.dragon.attack;

import dev.yucktheslime.tensurahearthwright.compat.learned.DragonCombatSpellPolicy;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.DragonMeteorEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.DragonSpikeEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TornadoEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The True Dragons' own big attacks, on top of the boss brain's normal moves. They also work for a bonded dragon, whose boss brain is off.
 * A signature waits for a quiet moment. After five seconds it cuts in on a light move, but never on a breath, an ultimate or a form change.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class SignatureAttacks {
    public enum Signature {
        LIGHTNING_STORM("magic_cast_aoe", 50, 22, 40), CHAIN_LIGHTNING("claw_swipe_right", 26, 12, 30),
        ICE_SPIKES("claw_swipe_left", 26, 12, 34), BLIZZARD("magic_cast_aoe", 50, 22, 40),
        METEORS("magic_cast_aoe", 50, 22, 44), FIRE_TORNADO("wing_buffet", 33, 18, 44),
        HUGE_TORNADO("wing_buffet", 33, 18, 48), WIND_BLADES("claw_swipe_right", 26, 12, 40),
        STONE_SPIKES("claw_swipe_left", 26, 12, 34), BOULDERS("magic_cast_aoe", 50, 22, 40),
        VOID_VORTEX("magic_cast_aoe", 50, 22, 40), VOID_CRYSTALS("claw_swipe_left", 26, 12, 36),
        WATERSPOUT("wing_buffet", 33, 18, 48), GEYSERS("magic_cast_aoe", 50, 22, 40), TIDAL_WAVE("tail_whip", 36, 17, 34),
        TSUNAMI("ultimate_roar_cast", 63, 26, 64); // a special move, see SPECIAL

        final String clip;
        final int ticks, release, reach;

        Signature(String clip, int ticks, int release, int reach) {
            this.clip = clip; this.ticks = ticks; this.release = release; this.reach = reach;
        }
    }

    static final int COOLDOWN = 260, PATIENCE = 100;
    /** The special move: first after 20 seconds of fighting, then once every 70 seconds at most. */
    static final int SPECIAL_FIRST = 400, SPECIAL = 1400;

    private static final class State {
        int cooldown = 120, waited, casting = -1, special = SPECIAL_FIRST;
        Signature last, now;
        java.util.UUID aim;
    }

    private static final Map<TrueDragonEntity, State> STATES = new WeakHashMap<>();

    private SignatureAttacks() {}

    /** What each dragon knows. Chaos borrows from the others. */
    static List<Signature> known(String species) {
        return switch (species == null ? "" : species) {
            case "storm" -> List.of(Signature.LIGHTNING_STORM, Signature.CHAIN_LIGHTNING);
            case "frost" -> List.of(Signature.ICE_SPIKES, Signature.BLIZZARD);
            case "scorch" -> List.of(Signature.METEORS, Signature.FIRE_TORNADO);
            case "elemental" -> List.of(Signature.HUGE_TORNADO, Signature.WIND_BLADES, Signature.STONE_SPIKES);
            case "elemental_wind" -> List.of(Signature.HUGE_TORNADO, Signature.WIND_BLADES);
            case "elemental_earth" -> List.of(Signature.STONE_SPIKES, Signature.BOULDERS);
            case "elemental_sky" -> List.of(Signature.WIND_BLADES, Signature.LIGHTNING_STORM);
            case "elemental_water" -> List.of(Signature.WATERSPOUT, Signature.GEYSERS, Signature.TIDAL_WAVE);
            case "chaos" -> List.of(Signature.VOID_VORTEX, Signature.VOID_CRYSTALS, Signature.VOID_VORTEX, Signature.VOID_CRYSTALS,
                Signature.LIGHTNING_STORM, Signature.METEORS, Signature.BLIZZARD);
            default -> List.of(Signature.WIND_BLADES);
        };
    }

    /** The one big move a dragon saves up for, or null. */
    static Signature special(String species) { return "elemental_water".equals(species) ? Signature.TSUNAMI : null; }

    static List<Signature> choices(String species, double distance, Signature last) {
        List<Signature> out = new ArrayList<>();
        for (Signature s : known(species)) if (s != last && distance <= s.reach) out.add(s);
        return out;
    }

    static boolean quiet(String clip) {
        return clip == null || clip.isEmpty() || clip.equals("idle") || clip.equals("flight_hover") || clip.equals("flight");
    }

    static boolean mayInterrupt(String clip) {
        return quiet(clip) || clip.startsWith("bite") || clip.startsWith("claw") || clip.startsWith("tail") || clip.equals("stagger_hit") || clip.equals("roar");
    }

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof TrueDragonEntity dragon) || !(dragon.level() instanceof ServerLevel level)) return;
        if (!SuperPatchConfig.BOSS_AI_ENABLED.get()) return;
        State s = STATES.computeIfAbsent(dragon, d -> new State());
        LivingEntity target = dragon.getTarget();
        boolean fighting = target != null && target.isAlive() && dragon.isAlive() && !dragon.isHumanoidForm() && !dragon.isChangingForm();
        if (fighting && s.special > 0) s.special--;
        if (s.casting >= 0) {
            if (++s.casting < s.now.release) return;
            s.casting = -1;
            // it hits the one it was aimed at, not whoever came next
            if (fighting && level.getEntity(s.aim) instanceof LivingEntity aimed && DragonCombatSpellPolicy.mayTarget(dragon, aimed, true)) release(s.now, level, dragon, aimed);
            return;
        }
        if (s.cooldown > 0) { s.cooldown--; return; }
        if (dev.yucktheslime.tensurahearthwright.modules.dragon.flight.DragonDuel.fighting(dragon)) return; // the flight comes first
        if (!fighting || !DragonCombatSpellPolicy.mayTarget(dragon, target, true)) { s.waited = 0; return; }
        String clip = dragon.getActiveClip();
        s.waited++;
        if (!quiet(clip) && !(s.waited > PATIENCE && mayInterrupt(clip))) return;
        List<Signature> options = choices(dragon.getSpecies(), dragon.distanceTo(target), s.last);
        if (options.isEmpty()) return;
        s.now = s.last = options.get(dragon.getRandom().nextInt(options.size()));
        Signature special = special(dragon.getSpecies());
        if (special != null && s.special <= 0) {
            s.now = special;
            s.special = SPECIAL;
        }
        s.cooldown = COOLDOWN;
        s.waited = 0;
        s.casting = 0;
        s.aim = target.getUUID();
        dragon.setActiveClip(s.now.clip, s.now.ticks);
        DragonAttacks.sound(level, dragon.position(), s.now.clip.equals("wing_buffet") ? SoundEvents.ENDER_DRAGON_FLAP : SoundEvents.ENDER_DRAGON_GROWL, 4f, 0.7f);
    }

    public static boolean isCasting(TrueDragonEntity dragon) {
        State s = STATES.get(dragon);
        return s != null && s.casting >= 0;
    }

    static void release(Signature what, ServerLevel level, TrueDragonEntity dragon, LivingEntity target) {
        float power = (float) dragon.getTacticalBrain().currentPhase().damageMultiplier();
        switch (what) {
            case LIGHTNING_STORM -> DragonAttacks.lightningStorm(level, dragon, target, power);
            case CHAIN_LIGHTNING -> DragonAttacks.chainLightning(level, dragon, target, power);
            case ICE_SPIKES -> DragonAttacks.spikeLanes(level, dragon, target, DragonSpikeEntity.Kind.ICE, 3, 17, 6.5f, 9 * power);
            case BLIZZARD -> DragonAttacks.blizzard(level, dragon, target, power);
            case METEORS -> DragonAttacks.meteors(level, dragon, target, DragonMeteorEntity.Kind.FIRE, 12, 3.6f, 11 * power);
            case FIRE_TORNADO -> DragonAttacks.tornado(level, dragon, target, TornadoEntity.Style.FIRE, 24f, 7f, 200, 4 * power, 0.26);
            case HUGE_TORNADO -> DragonAttacks.tornado(level, dragon, target, TornadoEntity.Style.WIND, 36f, 12f, 260, 4 * power, 0.30);
            case WIND_BLADES -> DragonAttacks.windBlades(level, dragon, target, 5, 42, 8 * power);
            case STONE_SPIKES -> DragonAttacks.spikeLanes(level, dragon, target, DragonSpikeEntity.Kind.STONE, 3, 17, 6f, 9 * power);
            case BOULDERS -> DragonAttacks.meteors(level, dragon, target, DragonMeteorEntity.Kind.ROCK, 9, 4.4f, 12 * power);
            case VOID_VORTEX -> DragonAttacks.tornado(level, dragon, target, TornadoEntity.Style.VOID, 9f, 10f, 130, 3 * power, 0.08);
            case WATERSPOUT -> DragonAttacks.tornado(level, dragon, target, TornadoEntity.Style.WATER, 30f, 9f, 240, 4 * power, 0.28);
            case GEYSERS -> WaterAttacks.geysers(level, dragon, target, power);
            case TSUNAMI -> WaterAttacks.tsunami(level, dragon, target, power);
            case TIDAL_WAVE -> WaterAttacks.tidalWave(level, dragon, target, power);
            case VOID_CRYSTALS -> DragonAttacks.spikeRing(level, dragon, target, DragonSpikeEntity.Kind.CRYSTAL, 7f, 10 * power);
        }
    }
}
