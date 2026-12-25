package dev.yucktheslime.tensurahearthwright.body;

/**
 * Pure common math resolving:
 * 1. Visibility conflict between HearthwrightBodyLayer (which hides vanilla body/limbs for its
 *    morphed voxel swap) and RaceTraitRenderer (which must NOT skip body/limb-anchored traits
 *    just because vanilla parts were swapped out).
 * 2. Live morphed anchor offsets (in model pixels, +Z = back, +Y = down) so tails, wings,
 *    and torso/limb traits sit flush on the morphed covered back/hips across 1..500 (0x..5x).
 */
public final class HearthwrightAnchorMath {
    public static final float VANILLA_TORSO_HALF_DEPTH = 2.0f;
    public static final float VANILLA_ARM_X = 5.0f;
    public static final float VANILLA_LEG_X = 1.9f;

    public record AnchorOffset(float dxPx, float dyPx, float dzPx) {
        public static final AnchorOffset ZERO = new AnchorOffset(0f, 0f, 0f);
    }

    private HearthwrightAnchorMath() {}

    /**
     * Resolves whether an anchor should render its attached racial traits.
     * - Genuinely invisible entities never render.
     * - Visible parent parts always render.
     * - Hidden body/limb parts STILL render when hidden solely by HearthwrightBodyLayer's swap.
     */
    public static boolean shouldRenderAnchor(boolean partVisible, boolean hearthwrightBodySwapped, boolean entityInvisible) {
        if (entityInvisible) return false;
        return partVisible || hearthwrightBodySwapped;
    }

    /**
     * Computes live translation offset (in model pixels) to attach a body-anchored trait flush
     * onto the morphed covered torso surface instead of burying inside or floating behind it.
     */
    public static AnchorOffset computeBodyTraitOffset(HearthwrightBodyProfile.Geometry g, String slot, String traitId) {
        if (g == null || g.torso() == null || g.torso().length < 8) {
            return AnchorOffset.ZERO;
        }
        String s = slot == null ? "" : slot;
        String id = traitId == null ? "" : traitId;

        // Tails anchor to lower-back / hip crest ring (torso[7], y = 9.75)
        if (s.equals("tail") || id.contains("tail")) {
            float rearDepth = g.torso()[7].rearDepth();
            float dz = rearDepth - VANILLA_TORSO_HALF_DEPTH;
            return new AnchorOffset(0f, 0f, dz);
        }

        // Wings, capes, back crests, auras anchor to upper-back ring (torso[2], y ~ 3.15)
        if (s.equals("wings") || s.equals("back") || s.equals("aura")
                || id.contains("wing") || id.contains("aura") || id.contains("crest_back")) {
            float rearDepth = g.torso()[2].rearDepth();
            float dz = rearDepth - VANILLA_TORSO_HALF_DEPTH;
            return new AnchorOffset(0f, 0f, dz);
        }

        // Front-chest / mane traits shift subtly forward with ribcage depth
        if (id.contains("mane") || s.equals("chest")) {
            float frontDelta = g.torso()[1].frontDepth() - VANILLA_TORSO_HALF_DEPTH;
            return new AnchorOffset(0f, 0f, -Math.max(0f, frontDelta * 0.5f));
        }

        return AnchorOffset.ZERO;
    }

    /**
     * Computes live X translation offset (in model pixels) for limb-anchored traits.
     * @param leftSide true for leftArm/leftLeg (+X), false for rightArm/rightLeg (-X)
     * @param isArm true for arms, false for legs
     */
    public static AnchorOffset computeLimbTraitOffset(HearthwrightBodyProfile.Geometry g, boolean leftSide, boolean isArm) {
        if (g == null) return AnchorOffset.ZERO;
        float sign = leftSide ? 1f : -1f;
        if (isArm) {
            return new AnchorOffset(sign * (g.armX() - VANILLA_ARM_X), 0f, 0f);
        }
        return new AnchorOffset(sign * (g.legX() - VANILLA_LEG_X), 0f, 0f);
    }
}
