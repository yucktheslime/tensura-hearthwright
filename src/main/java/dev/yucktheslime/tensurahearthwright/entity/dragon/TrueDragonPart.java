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
 * Hittable body section of a True Dragon. Together the sections follow the drawn body, legs and whole tail included, so a blow lands where the
 * dragon is seen; only the wings are left out. Hits and clicks are passed to the dragon itself, so health, threat, the rolling DPS cap and
 * pacts behave as before. Positions are measured from the v0.6.7 rigs in blocks per unit visual scale.
 */
public final class TrueDragonPart extends PartEntity<TrueDragonEntity> {
    private enum Section {
        // width, height, then forward, height of the middle and side (right is positive) for: idle, breath, airborne, rearing, asleep
        HEAD(      3.0f, 2.4f,  7.67f, 9.31f, 0f,  9.31f, 3.44f, 0f,  5.24f, 12.13f, 0f,  2.43f, 13.59f, 0f,  7.26f, 1.68f, -4.31f),
        NECK_HIGH( 2.6f, 2.6f,  5.42f, 9.08f, 0f,  7.72f, 5.24f, 0f,  3.04f, 12.5f, 0f,  0.43f, 13.56f, 0f,  6.77f, 2.3f, -2.45f),
        NECK_LOW(  3.2f, 3.8f,  3.93f, 6.49f, 0f,  4.73f, 5.16f, 0f,  1.64f, 9.93f, 0f,  0.27f, 10.62f, 0f,  4.52f, 3.03f, -0.61f),
        BREAST(    4.2f, 4.6f,  2.6f, 4.77f, 0f,  2.6f, 4.36f, 0f,  1.2f, 7.4f, 0f,  0.4f, 8.3f, 0f,  2.6f, 2.49f, 0f),
        CHEST(     4.2f, 4.6f,  0.3f, 4.77f, 0f,  0.3f, 4.36f, 0f,  -0.6f, 6.7f, 0f,  -1.3f, 7f, 0f,  0.3f, 2.49f, 0f),
        HIPS(      4.2f, 4.0f,  -2.14f, 4.49f, 0f,  -2.14f, 4.15f, 0f,  -2.52f, 4.75f, 0f,  -2.89f, 4.95f, 0f,  -2.14f, 2.22f, 0f),
        ARM_LEFT(  2.6f, 5.4f,  2.01f, 2.87f, -1.65f,  1.75f, 2.62f, -1.65f,  1.6f, 6.25f, -1.65f,  1.82f, 7.13f, -1.65f,  3.05f, 1.23f, -1.67f),
        ARM_RIGHT( 2.6f, 5.4f,  2.01f, 2.87f, 1.65f,  1.75f, 2.62f, 1.65f,  1.6f, 6.25f, 1.65f,  1.82f, 7.13f, 1.65f,  3.05f, 1.23f, 1.67f),
        LEG_LEFT(  2.8f, 5.2f,  -2.63f, 2.64f, -1.38f,  -2.55f, 2.46f, -1.38f,  -2.7f, 2.03f, -1.38f,  -2.83f, 2.7f, -1.38f,  -2.41f, 1.4f, -1.38f),
        LEG_RIGHT( 2.8f, 5.2f,  -2.63f, 2.64f, 1.38f,  -2.55f, 2.46f, 1.38f,  -2.7f, 2.03f, 1.38f,  -2.83f, 2.7f, 1.38f,  -2.41f, 1.4f, 1.38f),
        TAIL_1(    3.2f, 3.4f,  -5.95f, 3.49f, 0f,  -5.96f, 3.15f, 0f,  -5.18f, 1.8f, 0f,  -5.74f, 2.44f, 0f,  -5.98f, 1.77f, 0.09f),
        TAIL_2(    3.2f, 2.8f,  -9.71f, 2.13f, 0f,  -9.7f, 1.74f, 0f,  -7.88f, -0.94f, 0f,  -9.5f, 1.4f, 0f,  -9.9f, 1.39f, 0.93f),
        TAIL_3(    3.0f, 2.0f,  -13.71f, 1.17f, -0.26f,  -13.71f, 0.75f, 0f,  -11.39f, -3f, 0f,  -13.49f, 1.72f, 0f,  -13.58f, 0.85f, 2.7f),
        TAIL_4(    3.0f, 1.6f,  -17.57f, 0.65f, -0.54f,  -17.57f, 0.23f, 0f,  -15.12f, -4.13f, 0f,  -16.72f, 3.65f, 0f,  -16.44f, 0.4f, 5.21f);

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
    private float forward, center, side;
    private float sizedFor = -1.0f;

    private TrueDragonPart(TrueDragonEntity parent, Section section) {
        super(parent);
        this.section = section;
        this.forward = section.pose[0];
        this.center = section.pose[1];
        this.side = section.pose[2];
        this.refreshDimensions();
    }

    /** The middle of the body above its feet, in blocks at scale 1. It turns round this point. */
    public static final double MIDDLE = 4.3;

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
        double pitch = Math.toRadians(dragon.tilt().pitch), roll = Math.toRadians(dragon.tilt().roll);
        double cp = Math.cos(pitch), sp = Math.sin(pitch), cr = Math.cos(roll), sr = Math.sin(roll);
        for (TrueDragonPart part : parts) {
            if (part.sizedFor != scale) {
                part.sizedFor = scale;
                part.refreshDimensions();
            }
            part.forward = Mth.lerp(0.25f, part.forward, part.section.pose[pose * 3]);
            part.center = Mth.lerp(0.25f, part.center, part.section.pose[pose * 3 + 1]);
            part.side = Mth.lerp(0.25f, part.side, part.section.pose[pose * 3 + 2]);
            part.xo = part.getX();
            part.yo = part.getY();
            part.zo = part.getZ();
            part.xOld = part.xo;
            part.yOld = part.yo;
            part.zOld = part.zo;
            // roll, then pitch, round the middle of the body, the same as the picture
            double high = part.center - MIDDLE, side = part.side * cr + high * sr, up = high * cr - part.side * sr;
            double forward = part.forward * cp + up * sp;
            up = up * cp - part.forward * sp + MIDDLE;
            part.setPos(
                dragon.getX() + (dirX * forward - dirZ * side) * scale,
                dragon.getY() + (up - part.section.height * 0.5) * scale,
                dragon.getZ() + (dirZ * forward + dirX * side) * scale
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
        TrueDragonEntity dragon = this.getParent();
        // An explosion or a wide swing reaches several sections at once. It is still one blow, and a dragon can't hit itself through its own legs.
        if (source.getEntity() == dragon || dragon.alreadyHitBy(source, amount)) return false;
        return this.isPickable() && !this.isInvulnerableTo(source) && dragon.hurt(source, amount);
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
