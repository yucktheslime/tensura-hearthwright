package dev.yucktheslime.tensurahearthwright.client.story;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** While the talking window is open the camera glides up to the face of whoever speaks, a little to the side, so the words at the right don't cover it. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, value = Dist.CLIENT)
public final class TalkCamera {
    private static final int TICKS = 8;
    private static int now, before;
    private static LivingEntity who;

    private TalkCamera() {}

    public record View(Vec3 at, float yaw, float pitch) {}

    private static boolean open() { return Minecraft.getInstance().screen instanceof StoryTalkScreen; }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        before = now;
        LivingEntity e = mc.screen instanceof StoryTalkScreen talk ? talk.speaker() : null;
        // a dragon that turns back into a dragon, or one far away, is not filmed up close
        boolean want = e != null && mc.player != null && e.getBbHeight() < 4f && e.distanceToSqr(mc.player) < 144 && mc.player.hurtTime == 0 && mc.getCameraEntity() == mc.player;
        if (want) who = e;
        now = Mth.clamp(now + (want ? 1 : -2), 0, TICKS);
        if (now == 0) who = null;
    }

    private static float share(float partial) {
        float t = Mth.lerp(partial, before, now) / TICKS;
        return t * t * (3 - 2 * t);
    }

    /** Where the camera goes from here, or null to leave it alone. */
    public static View view(Vec3 at, float yaw, float pitch, float partial) {
        LivingEntity e = who;
        float share = share(partial);
        if (e == null || share <= 0.001f || e.isRemoved()) return null;
        Vec3 face = e.getEyePosition(partial);
        Vec3 way = new Vec3(face.x - at.x, 0, face.z - at.z);
        way = way.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, yaw) : way.normalize();
        Vec3 right = new Vec3(-way.z, 0, way.x);
        double tall = Mth.clamp(e.getEyeHeight() / 1.62, 0.5, 1.8);
        Vec3 goal = face.subtract(way.scale(2.0 * Math.sqrt(tall))).add(right.scale(0.3));
        var wall = e.level().clip(new ClipContext(face, goal, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, e));
        if (wall.getType() != HitResult.Type.MISS) goal = wall.getLocation().add(face.subtract(wall.getLocation()).normalize().scale(0.2));
        Vec3 look = face.add(right.scale(0.45 * Math.sqrt(tall))).add(0, -0.3 * tall, 0).subtract(goal);
        float toYaw = (float) Math.toDegrees(Math.atan2(look.z, look.x)) - 90f, toPitch = (float) -Math.toDegrees(Math.atan2(look.y, Math.hypot(look.x, look.z)));
        return new View(at.lerp(goal, share), Mth.rotLerp(share, yaw, toYaw), Mth.lerp(share, pitch, Mth.clamp(toPitch, -50f, 50f)));
    }

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov event) {
        float share = share((float) event.getPartialTick());
        if (share > 0.001f) event.setFOV(Math.max(30, event.getFOV() - 10 * share));
    }

    /** Hearts, hotbar, boss bars and chat only stand in the way of a talk, or of the menu for a dragon's looks. */
    private static boolean window() { return open() || Minecraft.getInstance().screen instanceof dev.yucktheslime.tensurahearthwright.client.dragon.DragonLookScreen; }

    @SubscribeEvent
    public static void onHud(RenderGuiEvent.Pre event) { if (window()) event.setCanceled(true); }

    /** The name is in the window already; over the head it would cover the picture. */
    @SubscribeEvent
    public static void onName(net.neoforged.neoforge.client.event.RenderNameTagEvent event) { if (window()) event.setCanRender(net.neoforged.neoforge.common.util.TriState.FALSE); }

    @SubscribeEvent
    public static void onHand(RenderHandEvent event) { if (window()) event.setCanceled(true); }
}
