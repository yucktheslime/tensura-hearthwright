package dev.yucktheslime.tensurahearthwright.modules.dragon.attack;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

/** Runs the later parts of an attack: the second meteor, the next snow pulse. Everything stops when the dragon dies or unloads. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class AttackQueue {
    private static final class Job {
        final LivingEntity caster;
        final int every, times;
        final IntPredicate step;
        int wait, done;

        Job(LivingEntity caster, int wait, int every, int times, IntPredicate step) {
            this.caster = caster; this.wait = wait; this.every = Math.max(1, every); this.times = times; this.step = step;
        }
    }

    private static final List<Job> JOBS = new ArrayList<>();

    private AttackQueue() {}

    public static void later(LivingEntity caster, int ticks, Runnable action) {
        JOBS.add(new Job(caster, ticks, 1, 1, i -> { action.run(); return true; }));
    }

    /** step gets 0, 1, 2... and returns false to stop early. */
    public static void repeat(LivingEntity caster, int start, int every, int times, IntPredicate step) {
        JOBS.add(new Job(caster, start, every, times, step));
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (JOBS.isEmpty()) return;
        List<Job> over = new ArrayList<>();
        for (Job job : List.copyOf(JOBS)) {
            if (!job.caster.isAlive() || job.caster.isRemoved() || !(job.caster.level() instanceof ServerLevel)) { over.add(job); continue; }
            if (job.wait-- > 0) continue;
            job.wait = job.every - 1;
            if (!job.step.test(job.done++) || job.done >= job.times) over.add(job);
        }
        JOBS.removeAll(over);
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) { JOBS.clear(); }

    static int size() { return JOBS.size(); }
}
