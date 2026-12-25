package dev.yucktheslime.tensurahearthwright.client.dragon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TornadoRegistry;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TsunamiEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TsunamiShape;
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

/** One curling sheet of water, deep blue at the foot and white at the lip. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TsunamiRenderer extends EntityRenderer<TsunamiEntity> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "textures/entity/tsunami.png");
    private static final int COLUMNS = 40, ROWS = 28;

    public TsunamiRenderer(EntityRendererProvider.Context context) { super(context); }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(TornadoRegistry.tsunami(), TsunamiRenderer::new);
    }

    @Override
    public ResourceLocation getTextureLocation(TsunamiEntity entity) { return TEXTURE; }

    @Override
    public void render(TsunamiEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float t = e.tickCount + partial, tall = (float) (e.waveHeight() * TsunamiShape.strength(t, e.life()));
        if (tall < 0.05f) return;
        double[][] line = new double[ROWS + 1][];
        for (int r = 0; r <= ROWS; r++) line[r] = TsunamiShape.point(r / (double) ROWS, TsunamiShape.curl(t));
        float dx = (float) Math.cos(e.heading()), dz = (float) Math.sin(e.heading()), half = e.waveWidth() / 2;
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(TEXTURE));
        PoseStack.Pose p = pose.last();
        for (int c = 0; c < COLUMNS; c++) {
            for (int r = 0; r < ROWS; r++) {
                corner(out, p, line, c, r, t, tall, half, dx, dz, light);
                corner(out, p, line, c + 1, r, t, tall, half, dx, dz, light);
                corner(out, p, line, c + 1, r + 1, t, tall, half, dx, dz, light);
                corner(out, p, line, c, r + 1, t, tall, half, dx, dz, light);
            }
        }
        super.render(e, yaw, partial, pose, buffers, light);
    }

    private static void corner(VertexConsumer out, PoseStack.Pose p, double[][] line, int c, int r, float t, float tall, float half, float dx, float dz, int light) {
        float side = c / (float) COLUMNS * 2f - 1f, v = r / (float) ROWS, h = tall * (float) TsunamiShape.along(side, t);
        float forward = (float) line[r][0] * h, up = (float) line[r][1] * h - 0.3f, s = side * half;
        double[] a = line[Math.max(0, r - 1)], b = line[Math.min(ROWS, r + 1)];
        float nf = (float) -(b[1] - a[1]), nu = (float) (b[0] - a[0]), len = (float) Math.max(1e-4, Math.sqrt(nf * nf + nu * nu));
        nf /= len;
        nu /= len;
        float foam = Math.max(0f, 1f - Math.abs(v - 0.44f) * 7f) + Math.max(0f, (v - 0.9f) * 6f); // the lip, and the churn at the front foot
        foam = Math.min(1f, foam);
        float high = (float) line[r][1];
        out.addVertex(p, dx * forward - dz * s, up, dz * forward + dx * s)
            .setColor(mix(mix(24, 70, high), 240, foam), mix(mix(92, 178, high), 250, foam), mix(mix(128, 204, high), 252, foam), mix(225, 245, foam))
            .setUv(side * half / 8f, v * 3f - t * 0.035f)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, dx * nf, Math.max(0.35f, nu), dz * nf);
    }

    private static int mix(int a, int b, float k) { return Math.round(a + (b - a) * k); }
}
