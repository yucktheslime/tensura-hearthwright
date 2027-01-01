package dev.yucktheslime.tensurahearthwright.client.dragon;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.dragon.DragonState;
import dev.yucktheslime.tensurahearthwright.modules.dragon.IafPerson;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** Draws an ascended Ice and Fire dragon as a person. The entity renderer lookup asks {@link #forEntity} first, see IafPersonRendererMixin. */
public final class IafPersonRenderer extends EntityRenderer<LivingEntity> {
    private static IafPersonRenderer instance;
    private final DragonHumanForm human = new DragonHumanForm();

    private IafPersonRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.5f;
    }

    @EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    static final class Setup {
        @SubscribeEvent
        public static void onLayers(EntityRenderersEvent.AddLayers event) { instance = new IafPersonRenderer(event.getContext()); } // again after every resource reload
    }

    /** True while we ask Ice and Fire's own renderer to draw the dragon. */
    private static boolean asDragon;

    /** How far it walked. Ice and Fire moves its dragons its own way, so the steps are measured here and the legs always move. */
    private static final class Steps {
        int tick = -1;
        double x, z;
        float speed, lastSpeed, walk;
    }

    private final Map<LivingEntity, Steps> steps = new WeakHashMap<>();

    /** Null when the entity should be drawn as usual. */
    public static IafPersonRenderer forEntity(Entity e) {
        if (instance == null || asDragon || !IafPerson.is(e) && IafPerson.change(e) == null) return null;
        return instance.human.available(look((LivingEntity) e)) ? instance : null;
    }

    static DragonHumanLook look(LivingEntity e) {
        var species = DragonState.species(e);
        return DragonHumanLook.wyvern(species == null ? "storm" : species.affinity, IafPerson.isWoman(e));
    }

    @Override
    public void render(LivingEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        IafPerson.Change change = IafPerson.change(e);
        float size = 1f;
        if (change != null) {
            float t = e.tickCount - change.tick() + partial, p = Math.min(1f, t / DragonFormTiming.TICKS), form = change.toHuman() ? p : 1f - p;
            var species = DragonState.species(e);
            DragonTransformSpellVfx.render(pose, buffers, Minecraft.getInstance().gameRenderer.getMainCamera(),
                species == null ? "storm" : species.affinity, change.width() * 1.2f, DragonTransformVfxTiming.sample(t, change.toHuman()), true);
            if (!DragonFormTiming.showsHuman(form)) {
                drawDragon(e, DragonFormTiming.dragonScale(form), yaw, partial, pose, buffers, light);
                return;
            }
            size = DragonFormTiming.humanScale(form);
        }
        Steps s = steps.computeIfAbsent(e, k -> new Steps());
        if (s.tick != e.tickCount) {
            double dx = e.getX() - s.x, dz = e.getZ() - s.z;
            float moved = s.tick < 0 ? 0f : (float) Math.min(1.0, Math.sqrt(dx * dx + dz * dz) / Math.max(1, e.tickCount - s.tick) * 4.0);
            s.lastSpeed = s.speed;
            s.speed += (moved - s.speed) * 0.4f; // the same smoothing vanilla uses
            s.walk += s.speed;
            s.x = e.getX();
            s.z = e.getZ();
            s.tick = e.tickCount;
        }
        float speed = e.isAlive() ? s.lastSpeed + (s.speed - s.lastSpeed) * partial : 0f;
        if (!e.isInvisible()) human.render(e, look(e), false, partial, size, s.walk - s.speed * (1f - partial), speed, pose, buffers, light);
        super.render(e, yaw, partial, pose, buffers, light); // name tag
    }

    @SuppressWarnings("unchecked")
    private static void drawDragon(LivingEntity e, float scale, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        asDragon = true;
        pose.pushPose();
        try {
            pose.scale(scale, scale, scale);
            ((EntityRenderer<LivingEntity>) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e)).render(e, yaw, partial, pose, buffers, light);
        } finally {
            pose.popPose();
            asDragon = false;
        }
    }

    @Override
    public ResourceLocation getTextureLocation(LivingEntity e) { return ResourceLocation.fromNamespaceAndPath("mca", "skins/skin/" + look(e).skin() + ".png"); }
}
