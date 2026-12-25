package dev.yucktheslime.tensurahearthwright.body;

import java.util.TreeSet;

/**
 * Generates fitted covered clothing & armor shells around the resolved Hearthwright geometry.
 */
public final class HearthwrightLayerProfile {
    public record Panel(String id, String part, float startY, float endY, float outset, String style) {}
    public record Layer(HearthwrightBodyProfile.Ring[] rings, float outwardAnchorShift) {}

    public static final Panel[] PANELS = {
            new Panel("fitted_tunic", "body", 0f, 12f, .10f, "shell"),
            new Panel("fitted_sleeves", "arm", 0f, 12f, .08f, "shell"),
            new Panel("fitted_trousers", "leg", 0f, 12f, .08f, "shell")
    };

    private HearthwrightLayerProfile() {}

    private static float at(HearthwrightBodyProfile.Ring[] a, float y, int field) {
        int j = 1;
        while (j < a.length - 1 && a[j].y() < y) j++;
        var lo = a[j - 1];
        var hi = a[j];
        float denom = hi.y() - lo.y();
        float t = denom > 1e-6f ? Math.max(0f, Math.min(1f, (y - lo.y()) / denom)) : 0f;
        float x = switch (field) {
            case 0 -> lo.halfWidth();
            case 1 -> lo.frontDepth();
            case 2 -> lo.rearDepth();
            default -> lo.frontWidth();
        };
        float z = switch (field) {
            case 0 -> hi.halfWidth();
            case 1 -> hi.frontDepth();
            case 2 -> hi.rearDepth();
            default -> hi.frontWidth();
        };
        return x + (z - x) * t;
    }

    public static Layer geometry(HearthwrightBodyProfile.Geometry g, Panel p) {
        var a = switch (p.part()) {
            case "body" -> g.torso();
            case "arm" -> g.arm();
            default -> g.leg();
        };
        float len = p.endY() - p.startY();
        float bevel = Math.min(.48f, len * .26f);
        TreeSet<Float> ys = new TreeSet<>();
        ys.add(p.startY());
        ys.add(p.startY() + bevel);
        for (var r : a) {
            if (r.y() > p.startY() && r.y() < p.endY()) ys.add(r.y());
        }
        ys.add(p.endY() - bevel);
        ys.add(p.endY());
        float shift = p.part().equals("leg") ? p.outset() * .5f : 0f;
        var result = new HearthwrightBodyProfile.Ring[ys.size()];
        int i = 0;
        for (float y : ys) {
            float d = .045f + (p.outset() - .045f) * Math.min(1f, Math.min((y - p.startY()) / bevel, (p.endY() - y) / bevel));
            float w = at(a, y, 0) + d;
            if (p.part().equals("leg")) {
                w = Math.min(w, g.legX() + shift - .045f);
            }
            result[i++] = new HearthwrightBodyProfile.Ring(
                    y, w, at(a, y, 1) + d, at(a, y, 2) + d,
                    p.part().equals("body") ? at(a, y, 3) + d : w);
        }
        return new Layer(result, shift);
    }
}
