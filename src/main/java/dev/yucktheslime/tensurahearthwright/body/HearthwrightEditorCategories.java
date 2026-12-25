package dev.yucktheslime.tensurahearthwright.body;

import java.util.EnumSet;
import java.util.List;
import static dev.yucktheslime.tensurahearthwright.body.HearthwrightDirectSliders.Axis;

/**
 * UI metadata for the 6-category, no-preset Hearthwright body editor.
 * All body sliders are direct integers 1..500.
 * Thigh/leg link defaults to 100%; global proportion link defaults to 0%.
 */
public final class HearthwrightEditorCategories {
    public record Entry(Axis axis, String label, String help) {}
    public record Category(String id, String title, List<Entry> controls) {}

    private static Entry e(Axis a, String label, String help) {
        return new Entry(a, label, help);
    }

    public static final List<Category> CATEGORIES = List.of(
            new Category("bust", "Bust", List.of(
                    e(Axis.UPPER_VOLUME, "Fullness / projection", "Forward shape of the fully covered upper torso"),
                    e(Axis.UPPER_FRONT_WIDTH, "Width", "Lateral front width independent of chest size"),
                    e(Axis.UPPER_ANGLE, "Angle", "Slope of the upper-front facets"),
                    e(Axis.EXTENDED_FIT, "Extended fit", "Optional broader upper fit range")
            )),
            new Category("chest", "Chest", List.of(
                    e(Axis.CHEST_SIZE, "Ribcage size", "Chest width and depth independent of front fullness")
            )),
            new Category("body", "Body", List.of(
                    e(Axis.BUILD, "Overall build", "Overall frame and body mass"),
                    e(Axis.CURVES, "Silhouette", "Degree of silhouette shaping"),
                    e(Axis.WAIST, "Waist width", "Independent midsection width")
            )),
            new Category("hips", "Hips", List.of(
                    e(Axis.HIP_WIDTH, "Hip width", "Lateral pelvis width"),
                    e(Axis.HIP_DEPTH, "Hip depth", "Front-to-back hip profile")
            )),
            new Category("thighs", "Thighs", List.of(
                    e(Axis.THIGH_FULLNESS, "Thigh fullness", "Upper-leg volume and taper")
            )),
            new Category("legs", "Legs", List.of(
                    e(Axis.LEG_FULLNESS, "Lower-leg fullness", "Calf and lower-leg volume")
            ))
    );

    private HearthwrightEditorCategories() {}

    public static void validate() {
        var seen = EnumSet.noneOf(Axis.class);
        for (var c : CATEGORIES) {
            for (var e : c.controls()) {
                if (!seen.add(e.axis())) {
                    throw new IllegalStateException("Duplicate slider: " + e.axis());
                }
            }
        }
        if (seen.size() != Axis.values().length) {
            throw new IllegalStateException("Uncategorized slider");
        }
    }
}
