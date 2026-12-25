package dev.yucktheslime.tensurahearthwright.modules.dragon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * In quiet times a dragon that can take human form lives some days as a dragon and some days as a person, by itself. The day it changes is
 * saved with the dragon. Nothing happens in a fight, in the air, in water, or while someone rides it.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class DragonLife {
    private static final int EVERY = 100, DAY = 24000, TRY_AGAIN = 600, CALM = 300;

    private DragonLife() {}

    public static boolean isPerson(LivingEntity e) { return e instanceof TrueDragonEntity d ? d.isHumanoidForm() : IafPerson.is(e); }

    static long stay(boolean person) {
        return (long) ((person ? SuperPatchConfig.PERSON_FORM_DAYS.get() : SuperPatchConfig.DRAGON_FORM_DAYS.get()) * DAY);
    }

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob e) || (e.tickCount + e.getId()) % EVERY != 0 || !(e.level() instanceof ServerLevel level)) return;
        if (!DragonHumanizationService.supported(e) || !e.isAlive()) return;
        if (IafWyvernAscension.permanentlyAscended(e)) DragonThrones.claim(level, DragonState.species(e).affinity, e);
        if (SuperPatchConfig.DRAGON_FORM_DAYS.get() <= 0) return;
        boolean person = isPerson(e);
        if (!person && !DragonHumanizationService.mayEnterHumanoid(e)) return;
        CompoundTag d = DragonState.read(e);
        long now = level.getGameTime();
        // a change by the owner or in a fight starts the count again
        if (!d.contains("lifeNext") || d.getBoolean("lifePerson") != person) { note(e, now + stay(person), person); return; }
        if (now < d.getLong("lifeNext") || !quiet(e)) return;
        boolean done = DragonHumanizationService.changeByItself(e, !person);
        note(e, now + (done ? stay(!person) : TRY_AGAIN), done != person);
    }

    private static void note(LivingEntity e, long next, boolean person) {
        CompoundTag d = DragonState.read(e);
        d.putLong("lifeNext", next);
        d.putBoolean("lifePerson", person);
        DragonState.write(e, d);
    }

    private static boolean quiet(Mob e) {
        return e.getTarget() == null && e.onGround() && !e.isInWater() && !e.isVehicle() && !e.isPassenger() && !e.isLeashed()
            && (e.getLastHurtByMob() == null || e.tickCount - e.getLastHurtByMobTimestamp() > CALM);
    }
}
