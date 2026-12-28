package dev.yucktheslime.tensurahearthwright.client.shadow;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import dev.yucktheslime.tensurahearthwright.client.ShadowRenderPose;
import dev.yucktheslime.tensurahearthwright.client.AnimationDiagnostics;
import io.github.manasmods.tensura.entity.monster.SlimeEntity;
import io.github.manasmods.tensura.entity.variant.SlimeColor;
import io.github.manasmods.tensura.registry.entity.MonsterEntityTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * The slime form of players is Tensura's own slime in the color they picked, moving the way Tensura made it move. A slime that is in no world stands
 * in for the player and is drawn in their place. Only loaded when Tensura is installed.
 */
public final class TensuraSlimeLook {
    private TensuraSlimeLook() {}

    /** In the order of RaceColorLock's slime colors; null are the two metal ones. */
    private static final SlimeColor[] COLORS = {SlimeColor.DEFAULT, SlimeColor.BLACK, SlimeColor.BLUE, SlimeColor.BROWN, SlimeColor.CYAN, SlimeColor.GRAY, SlimeColor.GREEN, SlimeColor.LIGHT_GRAY,
        SlimeColor.LIME, SlimeColor.MAGENTA, null, null, SlimeColor.ORANGE, SlimeColor.PINK, SlimeColor.PURPLE, SlimeColor.RED, SlimeColor.WHITE, SlimeColor.YELLOW};
    private static final int GOLD = 11;
    private static final ResourceLocation OPAQUE_BLACK = ResourceLocation.fromNamespaceAndPath("tensura_hearthwright","textures/entity/shadow/native_opaque_slime.png");
    /** Tensura's sizes: 3 is a common slime, a little wider than one block. */
    private static final float SIZE = 2.6f;

    private record Body(SlimeEntity slime, int color) {}
    private static final Map<LivingEntity, Body> BODIES = new WeakHashMap<>();

    private static SlimeEntity body(LivingEntity e, int color) {
        Body b = BODIES.get(e);
        if (b != null && b.color == color && b.slime.level() == e.level()) return b.slime;
        SlimeColor c = COLORS[Math.floorMod(color, COLORS.length)];
        SlimeEntity s = c == null ? MonsterEntityTypes.METAL_SLIME.get().create(e.level()) : MonsterEntityTypes.SLIME.get().create(e.level());
        if (s == null) return null;
        if (c != null) s.setColor(c);
        else if (color == GOLD) s.setCustomName(Component.literal("Minh")); // the name that turns Tensura's metal slime golden
        BODIES.put(e, new Body(s, color));
        return s;
    }

    /** Once per tick: how fast it walks decides how it bounces. */
    public static void tick(LivingEntity e, int color) {
        SlimeEntity s = body(e, color);
        if (s == null) return;
        s.tickCount = e.tickCount;
        s.walkAnimation.update((float) Math.min(1, 4 * Math.hypot(e.getX() - e.xo, e.getZ() - e.zo)), 0.4f);
    }

    /** At the origin of the pose, which is where the feet are. dark: as black as it can be. False when there is nothing to draw. */
    public static boolean draw(LivingEntity e, int color, boolean dark, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        SlimeEntity s = body(e, color);
        if (s == null) return false;
        s.setPosRaw(e.getX(), e.getY(), e.getZ());
        s.xo = s.xOld = e.xo;
        s.yo = s.yOld = e.yo;
        s.zo = s.zOld = e.zo;
        s.setYRot(e.yBodyRot);
        s.yRotO = s.yBodyRotO = s.yHeadRotO = e.yBodyRotO;
        s.yBodyRot = s.yHeadRot = e.yBodyRot;
        s.setOnGround(e.onGround());
        s.setDeltaMovement(e.getDeltaMovement());
        s.hurtTime = e.hurtTime;
        s.hurtDuration = e.hurtDuration;
        float size = SIZE / Math.max(0.1f, s.getSize());
        PoseStack local = ShadowRenderPose.copy(pose);
        local.scale(size, size, size);
        EntityRenderer<? super SlimeEntity> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(s);
        try(var diagnostic=AnimationDiagnostics.begin(dark?"native-oil-slime":"native-race-slime",e,local,renderer)) {
            renderer.render(s, e.yBodyRot, partial, local, dark ? type -> type.format() == DefaultVertexFormat.NEW_ENTITY ? new Dark(buffers.getBuffer(RenderType.entityCutoutNoCull(OPAQUE_BLACK))) : buffers.getBuffer(type) : buffers, light);
            diagnostic.complete();
        }
        return true;
    }

    /** The real Tensura geometry and animation, with a body-only opaque oil-black UV mask. No transparent face, inner props, seasonal accessories or armor. */
    private record Dark(VertexConsumer out) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { out.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { out.setColor(255, 255, 255, 255); return this; }
        @Override public VertexConsumer setUv(float u, float v) { out.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { out.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { out.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { out.setNormal(x, y, z); return this; }
    }
}
