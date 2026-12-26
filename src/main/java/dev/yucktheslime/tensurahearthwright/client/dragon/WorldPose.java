package dev.yucktheslime.tensurahearthwright.client.dragon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.dragon.IafPerson;
import dev.yucktheslime.tensurahearthwright.modules.dragon.IafSoftAccess;
import dev.yucktheslime.tensurahearthwright.modules.dragon.attack.GiantShots;
import dev.yucktheslime.tensurahearthwright.modules.dragon.flight.DragonDuel;
import dev.yucktheslime.tensurahearthwright.modules.dragon.flight.DuelPath;
import dev.yucktheslime.tensurahearthwright.modules.dragon.flight.FlightTilt;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** Changes how something stands in the world just before its own renderer draws it. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, value = Dist.CLIENT)
public final class WorldPose {
    private static final Map<LivingEntity, FlightTilt> LEANING = new WeakHashMap<>();

    private WorldPose() {}

    public static void before(Entity e, float partial, PoseStack pose) {
        float big = GiantShots.size(e);
        if (big != 1f) { pose.scale(big, big, big); return; }
        if (LEANING.isEmpty() || !(e instanceof LivingEntity living)) return;
        FlightTilt tilt = LEANING.get(living);
        if (tilt == null || tilt.level()) return;
        float turn = 180f - Mth.rotLerp(partial, living.yBodyRotO, living.yBodyRot), middle = living.getBbHeight() * 0.5f;
        pose.translate(0, middle, 0);
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        pose.mulPose(Axis.ZP.rotationDegrees(-tilt.roll(partial)));
        pose.mulPose(Axis.YP.rotationDegrees(-turn));
        pose.translate(0, -middle, 0);
    }

    /** Ice and Fire points the nose up and down itself; the lean is ours. */
    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity e) || !e.level().isClientSide || !DragonDuel.isIafDragon(e)) return;
        boolean flying = IafSoftAccess.flying(e) && !e.isVehicle() && !IafPerson.is(e);
        FlightTilt tilt = LEANING.get(e);
        if (tilt == null) {
            if (!flying) return;
            LEANING.put(e, tilt = new FlightTilt());
        }
        tilt.tick(flying, false, DuelPath.Pose.FLY, e.getX() - e.xo, e.getY() - e.yo, e.getZ() - e.zo, Mth.wrapDegrees(e.yBodyRot - e.yBodyRotO));
    }
}
