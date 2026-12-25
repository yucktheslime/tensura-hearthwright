package dev.yucktheslime.tensurahearthwright.client.dragon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TornadoEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TornadoRegistry;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TornadoShape;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Three see-through funnels, one inside the other, spinning at different speeds. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TornadoRenderer extends EntityRenderer<TornadoEntity> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/entity/tornado.png");
    private static final int SIDES = 20, ROWS = 14;
    /** size, spin per tick, climb per tick, alpha */
    private static final float[][] SHELLS = {{0.55f, 0.050f, 0.012f, 0.95f}, {0.80f, 0.036f, 0.009f, 0.75f}, {1.00f, 0.026f, 0.006f, 0.60f}};

    public TornadoRenderer(EntityRendererProvider.Context context) { super(context); }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(TornadoRegistry.type(), TornadoRenderer::new);
    }

    @Override
    public ResourceLocation getTextureLocation(TornadoEntity entity) { return TEXTURE; }

    @Override
    public void render(TornadoEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float t = e.tickCount + partial, height = e.funnelHeight(), top = e.funnelRadius();
        float strength = (float) TornadoShape.strength(t, e.life());
        if (strength <= 0) return;
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(TEXTURE));
        PoseStack.Pose p = pose.last();
        // color at the top, then at the foot
        int[] tint = switch (e.style()) {
            case WIND -> new int[] {232, 242, 240, 160, 138, 110};
            case FIRE -> new int[] {255, 120, 40, 255, 225, 120};
            case WATER -> new int[] {150, 226, 232, 24, 96, 132};
            case VOID -> new int[] {150, 70, 225, 40, 12, 70};
        };
        if (e.style() != TornadoEntity.Style.WIND && e.style() != TornadoEntity.Style.WATER) light = net.minecraft.client.renderer.LightTexture.FULL_BRIGHT;
        for (float[] shell : SHELLS) {
            for (int row = 0; row < ROWS; row++) {
                for (int side = 0; side < SIDES; side++) {
                    corner(out, p, row, side, shell, t, height, top, strength, light, tint);
                    corner(out, p, row, side + 1, shell, t, height, top, strength, light, tint);
                    corner(out, p, row + 1, side + 1, shell, t, height, top, strength, light, tint);
                    corner(out, p, row + 1, side, shell, t, height, top, strength, light, tint);
                }
            }
        }
        super.render(e, yaw, partial, pose, buffers, light);
    }

    private static void corner(VertexConsumer out, PoseStack.Pose p, int row, int side, float[] shell, float t, float height, float top, float strength, int light, int[] tint) {
        float h = row / (float) ROWS, around = side / (float) SIDES;
        double angle = around * Math.PI * 2, r = TornadoShape.radius(h, top) * shell[0] * (0.3 + 0.7 * strength);
        float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
        float x = (float) (cos * r + TornadoShape.bendX(h, top, t)), z = (float) (sin * r + TornadoShape.bendZ(h, top, t));
        float fade = Math.min(1f, Math.min(h * 8f + 0.35f, (1f - h) * 4f)); // soft top and foot
        float dust = Math.max(0f, 1f - h * 2.2f); // earth colored at the foot, pale higher up
        out.addVertex(p, x, h * height, z)
            .setColor((int) (tint[0] + (tint[3] - tint[0]) * dust), (int) (tint[1] + (tint[4] - tint[1]) * dust), (int) (tint[2] + (tint[5] - tint[2]) * dust), (int) (255 * Math.max(0f, fade) * shell[3] * strength))
            .setUv(around * 2f - t * shell[1], h * 2f + around + t * shell[2])
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, cos, 0.2f, sin);
    }
}
