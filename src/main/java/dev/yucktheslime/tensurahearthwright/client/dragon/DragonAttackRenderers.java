package dev.yucktheslime.tensurahearthwright.client.dragon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.entity.dragon.DragonMeteorEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.DragonSpikeEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TornadoRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Spikes and meteors. Both use vanilla block textures, so there are no new texture files. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class DragonAttackRenderers {
    private DragonAttackRenderers() {}

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(TornadoRegistry.spike(), Spike::new);
        event.registerEntityRenderer(TornadoRegistry.meteor(), Meteor::new);
    }

    /** Part of a block's look: a sprite and its tint, such as biome green for grass. Without a sprite the whole texture is used. */
    record Skin(TextureAtlasSprite sprite, int rgb) {
        static final Skin PLAIN = new Skin(null, 0xFFFFFF);
        float u(float u) { return sprite == null ? u : sprite.getU(u); }
        float v(float v) { return sprite == null ? v : sprite.getV(v); }
    }

    /** What the block shows on top (grass), or when dug (dirt). For most blocks both are the same. */
    static Skin skin(BlockState state, BlockPos pos, boolean top) {
        var mc = Minecraft.getInstance();
        var model = mc.getBlockRenderer().getBlockModel(state);
        if (top) {
            var quads = model.getQuads(state, Direction.UP, RandomSource.create(42L));
            if (!quads.isEmpty()) {
                var q = quads.get(0);
                return new Skin(q.getSprite(), q.isTinted() ? mc.getBlockColors().getColor(state, mc.level, pos, q.getTintIndex()) : 0xFFFFFF);
            }
        }
        return new Skin(model.getParticleIcon(), 0xFFFFFF);
    }

    static final class Spike extends EntityRenderer<DragonSpikeEntity> {
        /** x, z, lean x, lean z, width, height */
        private static final float[][] SHARDS = {{0, 0, 0.10f, -0.06f, 0.62f, 1f}, {0.55f, 0.2f, 0.42f, 0.10f, 0.42f, 0.66f},
            {-0.5f, 0.3f, -0.38f, 0.16f, 0.40f, 0.72f}, {-0.1f, -0.55f, 0.02f, -0.40f, 0.44f, 0.6f}, {0.3f, 0.6f, 0.16f, 0.46f, 0.34f, 0.48f}};

        Spike(EntityRendererProvider.Context context) { super(context); }

        @Override
        public ResourceLocation getTextureLocation(DragonSpikeEntity e) {
            if (e.kind() == DragonSpikeEntity.Kind.STONE) return TextureAtlas.LOCATION_BLOCKS;
            return ResourceLocation.withDefaultNamespace("textures/block/" + e.kind().block + ".png");
        }

        @Override
        public void render(DragonSpikeEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float out = e.out(partial);
            if (out <= 0) return;
            VertexConsumer v = buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(e)));
            int glow = e.kind() == DragonSpikeEntity.Kind.STONE ? light : LightTexture.FULL_BRIGHT;
            boolean earth = e.kind() == DragonSpikeEntity.Kind.STONE;
            Skin body = earth ? skin(e.ground(), e.blockPosition(), false) : Skin.PLAIN, tip = earth ? skin(e.ground(), e.blockPosition(), true) : Skin.PLAIN;
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(e.getId() * 73 % 360));
            for (float[] s : SHARDS) shard(v, pose.last(), s, e.spikeHeight(), out, glow, body, tip);
            pose.popPose();
        }

        /** A four-sided shard that narrows to a point. The texture repeats about once a block, so it never stretches. */
        private static void shard(VertexConsumer v, PoseStack.Pose p, float[] s, float height, float out, int light, Skin body, Skin tip) {
            float h = height * s[5], drop = (out - 1) * h;
            int rows = rows(h), tipFrom = tipFrom(rows);
            for (int k = 0; k < rows; k++) {
                Skin skin = k >= tipFrom ? tip : body;
                float low = (float) k / rows, high = (float) (k + 1) / rows;
                for (int side = 0; side < 4; side++) {
                    double a = side * Math.PI / 2 + Math.PI / 4, b = a + Math.PI / 2, mid = (a + b) / 2;
                    float face = side % 2 == 0 ? 1f : 0.74f;
                    float nx = (float) Math.cos(mid), nz = (float) Math.sin(mid);
                    point(v, p, s, a, low, h, drop, -1, 1, nx, nz, light, skin, face);
                    point(v, p, s, b, low, h, drop, 1, 1, nx, nz, light, skin, face);
                    point(v, p, s, b, high, h, drop, 1, 0, nx, nz, light, skin, face);
                    point(v, p, s, a, high, h, drop, -1, 0, nx, nz, light, skin, face);
                }
            }
        }

        /** One row of texture for each block of height. */
        static int rows(float h) { return Math.max(2, Math.round(h)); }

        /** The top third or so shows the block's top, such as grass. */
        static int tipFrom(int rows) { return rows - Math.max(1, Math.round(rows * 0.35f)); }

        /** 1 at the foot, a little over half way up, a point at the top. */
        static float wide(float t) { return t < 0.55f ? 1f - 0.38f * t / 0.55f : 0.62f - 0.58f * (t - 0.55f) / 0.45f; }

        /** Dark at the foot, full color near the point. Without it, spikes made of the ground vanish into the ground. */
        static float shade(float t) { return 0.45f + 0.55f * Math.min(1f, t / 0.7f); }

        private static void point(VertexConsumer v, PoseStack.Pose p, float[] s, double angle, float t, float h, float drop, int edge, float down, float nx, float nz, int light, Skin skin, float face) {
            float r = s[4] * 0.7f * wide(t), y = Math.max(0f, t * h + drop); // anything still underground is flattened to the surface
            float x = s[0] + s[2] * t * h * 0.5f + (float) Math.cos(angle) * r, z = s[1] + s[3] * t * h * 0.5f + (float) Math.sin(angle) * r;
            float u = 0.5f + edge * Math.min(0.5f, r * 0.7071f); // a face half a block wide shows half the texture
            float shade = shade(t) * face;
            v.addVertex(p, x, y, z).setColor((int) ((skin.rgb() >> 16 & 255) * shade), (int) ((skin.rgb() >> 8 & 255) * shade), (int) ((skin.rgb() & 255) * shade), 255).setUv(skin.u(u), skin.v(down)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, 0.3f, nz);
        }
    }

    static final class Meteor extends EntityRenderer<DragonMeteorEntity> {
        Meteor(EntityRendererProvider.Context context) { super(context); }

        @Override
        public ResourceLocation getTextureLocation(DragonMeteorEntity e) { return TextureAtlas.LOCATION_BLOCKS; }

        @Override
        public void render(DragonMeteorEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float size = e.size(), t = e.tickCount + partial;
            Vec3 off = e.pathAt(t).subtract(e.getPosition(partial)); // exact spot on the path between two ticks
            var blocks = Minecraft.getInstance().getBlockRenderer();
            var state = e.madeOf();
            var model = blocks.getBlockModel(state);
            int tint = Minecraft.getInstance().getBlockColors().getColor(state, e.level(), e.blockPosition(), 0); // biome green for grass
            float r = (tint >> 16 & 255) / 255f, g = (tint >> 8 & 255) / 255f, b = (tint & 255) / 255f;
            int glow = e.kind() == DragonMeteorEntity.Kind.FIRE ? LightTexture.FULL_BRIGHT : light;
            for (int i = 0; i < 3; i++) { // three turned cubes read as one rough rock
                float k = size * (1f - i * 0.12f);
                pose.pushPose();
                pose.translate(off.x, off.y, off.z);
                pose.mulPose(Axis.YP.rotationDegrees(t * 14 + i * 40));
                pose.mulPose(Axis.XP.rotationDegrees(t * 19 + i * 55));
                pose.scale(k, k, k);
                pose.translate(-0.5, -0.5, -0.5);
                blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), state, model, r, g, b, glow, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        }
    }
}
