package dev.yucktheslime.tensurahearthwright.entity.dragon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.entity.PartEntity;
import net.minecraft.world.phys.AABB;

/**
 * Hittable body section of a True Dragon. Hits and clicks are passed to the dragon itself, so health, threat,
 * the rolling DPS cap and pacts behave as before. Positions are measured from the v0.6.7 rigs in blocks per unit
 * visual scale (forward from the entity centre, height above its feet).
 */
public final class TrueDragonPart extends PartEntity<TrueDragonEntity> {
    private enum Section {
        //      width height   idle            breath         airborne        rearing        asleep
        HEAD   (2.4f, 2.0f,  7.72f, 9.31f,  9.34f, 3.89f,  5.26f, 12.18f,  2.34f, 14.33f,  7.56f, 1.80f),
        NECK   (2.6f, 2.8f,  5.15f, 7.95f,  6.60f, 5.27f,  2.51f, 11.79f,  0.23f, 12.48f,  5.99f, 2.17f),
        CHEST  (4.2f, 4.4f,  0.80f, 4.30f,  0.80f, 3.98f,  0.20f,  5.85f, -0.60f,  6.80f,  0.80f, 1.99f),
        HIPS   (3.6f, 3.8f, -2.87f, 4.07f, -2.87f, 3.75f, -2.87f,  4.12f, -3.24f,  4.21f, -2.87f, 1.76f),
        TAIL_1 (2.4f, 2.0f, -7.55f, 2.60f, -7.54f, 2.24f, -6.16f,  0.46f, -7.17f,  1.32f, -7.74f, 1.20f),
        TAIL_2 (1.8f, 1.4f, -11.75f, 1.27f, -11.71f, 0.79f, -9.81f, -2.02f, -11.56f, 0.96f, -11.94f, 0.83f);

        final float width, height;
        final float[] pose;

        Section(float width, float height, float... pose) {
            this.width = width;
            this.height = height;
            this.pose = pose;
        }
    }

    private static final int IDLE = 0, BREATH = 1, AIR = 2, REAR = 3, SLEEP = 4;

    private final Section section;
    private float forward, center;
    private float sizedFor = -1.0f;

    private TrueDragonPart(TrueDragonEntity parent, Section section) {
        super(parent);
        this.section = section;
        this.forward = section.pose[0];
        this.center = section.pose[1];
        this.refreshDimensions();
    }

    static TrueDragonPart[] createAll(TrueDragonEntity parent) {
        Section[] all = Section.values();
        TrueDragonPart[] out = new TrueDragonPart[all.length];
        for (int i = 0; i < all.length; i++) out[i] = new TrueDragonPart(parent, all[i]);
        return out;
    }

    /** Call once per tick on both sides, after the dragon has moved. */
    static void positionAll(TrueDragonEntity dragon, TrueDragonPart[] parts) {
        if (dragon.isHumanoidForm() || !dragon.isAlive()) {
            // NeoForge tracks multipart IDs on tracking start/end, not on a form change.
            // Keep the IDs stable, but collapse and park inactive parts at their parent.
            for (TrueDragonPart part : parts) {
                part.sizedFor = Float.NaN; // force a dimension refresh when dragon-form resumes
                part.setPos(dragon.getX(), dragon.getY(), dragon.getZ());
                part.setBoundingBox(new AABB(dragon.getX(), dragon.getY(), dragon.getZ(),
                                            dragon.getX(), dragon.getY(), dragon.getZ()));
            }
            return;
        }
        int pose = poseIndex(dragon);
        float scale = dragon.getVisualScale();
        double yaw = Math.toRadians(dragon.yBodyRot);
        double dirX = -Math.sin(yaw), dirZ = Math.cos(yaw);
        for (TrueDragonPart part : parts) {
            if (part.sizedFor != scale) {
                part.sizedFor = scale;
                part.refreshDimensions();
            }
            part.forward = Mth.lerp(0.25f, part.forward, part.section.pose[pose * 2]);
            part.center = Mth.lerp(0.25f, part.center, part.section.pose[pose * 2 + 1]);
            part.xo = part.getX();
            part.yo = part.getY();
            part.zo = part.getZ();
            part.xOld = part.xo;
            part.yOld = part.yo;
            part.zOld = part.zo;
            part.setPos(
                dragon.getX() + dirX * part.forward * scale,
                dragon.getY() + (part.center - part.section.height * 0.5) * scale,
                dragon.getZ() + dirZ * part.forward * scale
            );
        }
    }

    private static int poseIndex(TrueDragonEntity dragon) {
        String clip = dragon.getActiveClip();
        if (clip == null) return dragon.isAirborne() ? AIR : IDLE;
        return switch (clip) {
            case "breath_loop", "bite_lunge" -> BREATH;
            case "roar", "ultimate_roar_cast", "wing_buffet" -> REAR;
            case "sleep_curled" -> SLEEP;
            default -> dragon.isAirborne() ? AIR : IDLE;
        };
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        // The Entity constructor asks for a size before the fields above are set.
        if (this.section == null) return EntityDimensions.fixed(1.0f, 1.0f);
        float scale = Math.max(0.5f, this.getParent().getVisualScale());
        return EntityDimensions.fixed(this.section.width * scale, this.section.height * scale);
    }

    @Override
    public boolean isPickable() { return this.getParent().isAlive() && !this.getParent().isHumanoidForm(); }

    @Override
    public boolean is(Entity entity) { return this == entity || this.getParent() == entity; }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return this.isPickable() && !this.isInvulnerableTo(source) && this.getParent().hurt(source, amount);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        return this.isPickable() ? this.getParent().interact(player, hand) : InteractionResult.PASS;
    }

    @Override
    public boolean shouldBeSaved() { return false; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
