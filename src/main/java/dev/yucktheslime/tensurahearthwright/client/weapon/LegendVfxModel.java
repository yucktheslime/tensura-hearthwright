package dev.yucktheslime.tensurahearthwright.client.weapon;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Plays one of Tensura's own effect models. The model and its movement are read from the installed mod while the game runs; nothing of them is in
 * our mod. If a file is missing or looks different one day, reading fails, and the caller uses our own drawing.
 * Takes plain Maps, Lists, Doubles and Strings (what Gson gives for Object.class). No Minecraft classes.
 */
public final class LegendVfxModel {
    private interface Num { double at(double t); }
    private static final class Key { double t; Num[] v, pre; boolean smooth; }
    private static final class Channel {
        Key[] keys;
        void at(double t, double[] out) {
            int n = keys.length, i = 0;
            if (n == 1 || t <= keys[0].t) { for (int c = 0; c < 3; c++) out[c] = keys[0].v[c].at(t); return; }
            if (t >= keys[n - 1].t) { for (int c = 0; c < 3; c++) out[c] = keys[n - 1].v[c].at(t); return; }
            while (i < n - 2 && t > keys[i + 1].t) i++;
            Key a = keys[i], b = keys[i + 1]; double f = b.t - a.t < 1e-9 ? 1 : (t - a.t) / (b.t - a.t);
            for (int c = 0; c < 3; c++) {
                double p = a.v[c].at(t), q = (b.pre != null ? b.pre : b.v)[c].at(t);
                if (!a.smooth && !b.smooth) { out[c] = p + (q - p) * f; continue; }
                double o = i > 0 ? keys[i - 1].v[c].at(t) : p, r = i + 2 < n ? keys[i + 2].v[c].at(t) : q;
                out[c] = .5 * (2 * p + (q - o) * f + (2 * o - 5 * p + 4 * q - r) * f * f + (3 * p - o - 3 * q + r) * f * f * f);
            }
        }
    }
    private static final class Clip { double length; Channel[][] of; }

    private final int n;
    private final int[] parent;
    private final double[][] pivot, turn;
    /** Per bone: x, y, z, u, v for each corner. */
    private final float[][] quads;
    private final Map<String, Clip> clips = new HashMap<>();
    private final double[][] at;
    private final boolean[] gone;
    private int count;

    private LegendVfxModel(int bones) { n = bones; parent = new int[n]; pivot = new double[n][]; turn = new double[n][]; quads = new float[n][]; at = new double[n][12]; gone = new boolean[n]; }

    public int size() { return count; }
    public boolean has(String clip) { return clips.containsKey(clip); }
    public double length(String clip) { Clip c = clips.get(clip); return c == null ? 0 : c.length; }

    /** Which of Tensura's models we play, and where their files are inside its jar. */
    public static String name(int i) { return LegendVfxArt.MODELS[i]; }
    public static String geo(String name) { return "assets/tensura/geo/entity/misc/" + name + ".geo.json"; }
    public static String animation(String name) { return "assets/tensura/animations/entity/misc/" + name + ".animation.json"; }

    // ---------------------------------------------------------------- reading
    /** Throws a RuntimeException when the files are not what we expect. */
    public static LegendVfxModel read(Object geo, Object animations) {
        Map<?, ?> g = map(list(map(geo).get("minecraft:geometry")).get(0)), d = map(g.get("description"));
        double tw = num(d.get("texture_width")), th = num(d.get("texture_height"));
        List<?> bones = list(g.get("bones"));
        if (bones.isEmpty() || bones.size() > 400 || !(tw > 0) || !(th > 0)) throw new IllegalArgumentException("model");
        LegendVfxModel m = new LegendVfxModel(bones.size());
        Map<String, Integer> names = new HashMap<>();
        for (int i = 0; i < m.n; i++) {
            Map<?, ?> b = map(bones.get(i));
            Integer up = b.get("parent") == null ? null : names.get(String.valueOf(b.get("parent")));
            m.parent[i] = up == null ? -1 : up; // Blockbench writes parents before their children
            double[] p = vec(b.get("pivot")), r = vec(b.get("rotation"));
            m.pivot[i] = new double[] {-p[0] / 16, p[1] / 16, p[2] / 16}; m.turn[i] = r;
            names.put(String.valueOf(b.get("name")), i);
            List<float[]> q = new ArrayList<>();
            if (b.get("cubes") != null) for (Object c : list(b.get("cubes"))) cube(map(c), b, tw, th, q);
            float[] all = new float[q.size() * 20];
            for (int k = 0; k < q.size(); k++) System.arraycopy(q.get(k), 0, all, k * 20, 20);
            m.quads[i] = all; m.count += q.size();
        }
        if (m.count == 0 || m.count > 3000) throw new IllegalArgumentException("size");
        if (animations != null) for (Map.Entry<?, ?> e : map(map(animations).get("animations")).entrySet()) {
            Map<?, ?> a = map(e.getValue()); Clip clip = new Clip(); clip.of = new Channel[m.n][];
            Object len = a.get("animation_length"); clip.length = len == null ? 0 : num(len);
            if (a.get("bones") != null) for (Map.Entry<?, ?> b : map(a.get("bones")).entrySet()) {
                Integer i = names.get(String.valueOf(b.getKey()));
                if (i == null) continue;
                Map<?, ?> c = map(b.getValue());
                clip.of[i] = new Channel[] {channel(c.get("position")), channel(c.get("rotation")), channel(c.get("scale"))};
            }
            m.clips.put(String.valueOf(e.getKey()), clip);
        }
        return m;
    }
    private static Map<?, ?> map(Object o) { if (o instanceof Map<?, ?> m) return m; throw new IllegalArgumentException("expected an object"); }
    private static List<?> list(Object o) { if (o instanceof List<?> l) return l; throw new IllegalArgumentException("expected a list"); }
    private static double num(Object o) { if (o instanceof Number v) return v.doubleValue(); if (o instanceof String s) return expression(s).at(0); throw new IllegalArgumentException("expected a number"); }
    private static double[] vec(Object o) { double[] v = new double[3]; if (o != null) for (int i = 0; i < 3; i++) v[i] = num(list(o).get(i)); return v; }

    private static void cube(Map<?, ?> c, Map<?, ?> bone, double tw, double th, List<float[]> out) {
        double[] o = vec(c.get("origin")), s = vec(c.get("size")), r = vec(c.get("rotation")), p = vec(c.get("pivot"));
        double f = c.get("inflate") != null ? num(c.get("inflate")) : bone.get("inflate") != null ? num(bone.get("inflate")) : 0;
        boolean mirror = Boolean.TRUE.equals(c.get("mirror") != null ? c.get("mirror") : bone.get("mirror"));
        double x0 = (-(o[0] + s[0]) - f) / 16, y0 = (o[1] - f) / 16, z0 = (o[2] - f) / 16, x1 = (-o[0] + f) / 16, y1 = (o[1] + s[1] + f) / 16, z1 = (o[2] + s[2] + f) / 16;
        // west, east, north, south, up, down, each from its top left corner around
        double[][][] face = {{{x0, y1, z1}, {x0, y1, z0}, {x0, y0, z0}, {x0, y0, z1}}, {{x1, y1, z0}, {x1, y1, z1}, {x1, y0, z1}, {x1, y0, z0}}, {{x0, y1, z0}, {x1, y1, z0}, {x1, y0, z0}, {x0, y0, z0}},
            {{x1, y1, z1}, {x0, y1, z1}, {x0, y0, z1}, {x1, y0, z1}}, {{x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}, {x0, y1, z0}}, {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}}};
        double[][] uv = new double[6][];
        Object t = c.get("uv");
        if (t instanceof List<?> l) {
            double u = num(l.get(0)), v = num(l.get(1)), sx = Math.floor(s[0]), sy = Math.floor(s[1]), sz = Math.floor(s[2]);
            double[] w = {u + sz + sx, v + sz, sz, sy}, e = {u, v + sz, sz, sy};
            uv[0] = mirror ? e : w; uv[1] = mirror ? w : e; uv[2] = new double[] {u + sz, v + sz, sx, sy}; uv[3] = new double[] {u + 2 * sz + sx, v + sz, sx, sy};
            uv[4] = new double[] {u + sz, v, sx, sz}; uv[5] = new double[] {u + sz + sx, v + sz, sx, -sz};
        } else {
            String[] names = {"west", "east", "north", "south", "up", "down"};
            for (int i = 0; i < 6; i++) if (map(t).get(names[i]) != null) {
                Map<?, ?> q = map(map(t).get(names[i]));
                if (q.get("uv") == null || q.get("uv_size") == null) continue;
                uv[i] = new double[] {num(list(q.get("uv")).get(0)), num(list(q.get("uv")).get(1)), num(list(q.get("uv_size")).get(0)), num(list(q.get("uv_size")).get(1))};
            }
        }
        double[] size = {x1 - x0, y1 - y0, z1 - z0}; int[][] across = {{1, 2}, {1, 2}, {0, 1}, {0, 1}, {0, 2}, {0, 2}};
        double[] turn = matrix(new double[] {-p[0] / 16, p[1] / 16, p[2] / 16}, r, null, null);
        for (int i = 0; i < 6; i++) {
            if (uv[i] == null || uv[i][2] == 0 || uv[i][3] == 0 || size[across[i][0]] < 1e-7 || size[across[i][1]] < 1e-7) continue; // flat pieces keep both sides: often only one is painted
            double u0 = uv[i][0] / tw, u1 = (uv[i][0] + uv[i][2]) / tw, v0 = uv[i][1] / th, v1 = (uv[i][1] + uv[i][3]) / th;
            if (!mirror) { double q = u0; u0 = u1; u1 = q; }
            double[][] st = {{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};
            float[] q = new float[20];
            for (int k = 0; k < 4; k++) {
                double[] a = face[i][k];
                for (int e = 0; e < 3; e++) q[k * 5 + e] = (float) (turn[e * 4] * a[0] + turn[e * 4 + 1] * a[1] + turn[e * 4 + 2] * a[2] + turn[e * 4 + 3]);
                q[k * 5 + 3] = (float) Math.max(0, Math.min(1, st[k][0])); q[k * 5 + 4] = (float) Math.max(0, Math.min(1, st[k][1]));
            }
            out.add(q);
        }
    }
    /** Moves by pos, then turns and scales around the pivot. Three rows of four numbers. */
    private static double[] matrix(double[] pv, double[] r, double[] pos, double[] sc) {
        double x = -Math.toRadians(r[0]), y = -Math.toRadians(r[1]), z = Math.toRadians(r[2]), cx = Math.cos(x), sx = Math.sin(x), cy = Math.cos(y), sy = Math.sin(y), cz = Math.cos(z), sz = Math.sin(z);
        double[] m = {cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx, 0, sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx, 0, -sy, cy * sx, cy * cx, 0};
        if (sc != null) for (int i = 0; i < 3; i++) for (int k = 0; k < 3; k++) m[i * 4 + k] *= sc[k];
        for (int i = 0; i < 3; i++) m[i * 4 + 3] = pv[i] - m[i * 4] * pv[0] - m[i * 4 + 1] * pv[1] - m[i * 4 + 2] * pv[2];
        if (pos != null) { m[3] -= pos[0] / 16; m[7] += pos[1] / 16; m[11] += pos[2] / 16; }
        return m;
    }

    private static Channel channel(Object o) {
        if (o == null) return null;
        Channel c = new Channel();
        if (!(o instanceof Map<?, ?> m) || m.containsKey("vector")) { Key k = new Key(); k.v = three(o); c.keys = new Key[] {k}; return c; }
        TreeMap<Double, Key> keys = new TreeMap<>();
        for (Map.Entry<?, ?> e : m.entrySet()) {
            double t;
            try { t = Double.parseDouble(String.valueOf(e.getKey())); } catch (NumberFormatException x) { continue; }
            Key k = new Key(); k.t = t; k.v = three(e.getValue());
            if (e.getValue() instanceof Map<?, ?> v) { k.smooth = "catmullrom".equals(v.get("lerp_mode")); if (v.get("pre") != null) k.pre = three(v.get("pre")); }
            keys.put(t, k);
        }
        if (keys.isEmpty()) return null;
        c.keys = keys.values().toArray(new Key[0]);
        return c;
    }
    private static Num[] three(Object o) {
        while (o instanceof Map<?, ?> m) o = m.get("vector") != null ? m.get("vector") : m.get("post") != null ? m.get("post") : m.get("pre");
        Num[] v = new Num[3];
        for (int i = 0; i < 3; i++) { Object q = o instanceof List<?> l ? l.get(Math.min(i, l.size() - 1)) : o; if (q instanceof String s) v[i] = expression(s); else { double d = num(q); v[i] = t -> d; } }
        return v;
    }
    /** The little sums some keyframes hold: numbers, + - * /, brackets, math.sin, math.cos (degrees) and query.anim_time. */
    private static Num expression(String s) {
        List<String> w = new ArrayList<>();
        var find = java.util.regex.Pattern.compile("\\d+\\.?\\d*|\\.\\d+|math\\.sin|math\\.cos|query\\.anim_time|[-+*/()]").matcher(s);
        while (find.find()) w.add(find.group());
        int[] p = {0};
        Num r = w.isEmpty() ? t -> 0 : sum(w, p);
        return r;
    }
    private static Num sum(List<String> w, int[] p) {
        Num a = product(w, p);
        while (p[0] < w.size() && (w.get(p[0]).equals("+") || w.get(p[0]).equals("-"))) { boolean plus = w.get(p[0]++).equals("+"); Num l = a, r = product(w, p); a = plus ? t -> l.at(t) + r.at(t) : t -> l.at(t) - r.at(t); }
        return a;
    }
    private static Num product(List<String> w, int[] p) {
        Num a = single(w, p);
        while (p[0] < w.size() && (w.get(p[0]).equals("*") || w.get(p[0]).equals("/"))) { boolean times = w.get(p[0]++).equals("*"); Num l = a, r = single(w, p); a = times ? t -> l.at(t) * r.at(t) : t -> { double d = r.at(t); return d == 0 ? 0 : l.at(t) / d; }; }
        return a;
    }
    private static Num single(List<String> w, int[] p) {
        if (p[0] >= w.size()) return t -> 0;
        String s = w.get(p[0]++);
        switch (s) {
            case "-": { Num a = single(w, p); return t -> -a.at(t); }
            case "+": return single(w, p);
            case "(": { Num a = sum(w, p); if (p[0] < w.size()) p[0]++; return a; }
            case "math.sin": { Num a = single(w, p); return t -> Math.sin(Math.toRadians(a.at(t))); }
            case "math.cos": { Num a = single(w, p); return t -> Math.cos(Math.toRadians(a.at(t))); }
            case "query.anim_time": return t -> t;
            default: { double d = s.matches("[\\d.]+") ? Double.parseDouble(s) : 0; return t -> d; }
        }
    }

    // ---------------------------------------------------------------- playing
    /** x, y, z relative to the camera. The model's front (-z in its file) looks toward yaw, counted like in our other effects, and up by pitch. */
    void draw(LegendVfxMesh m, int file, String clip, double t, double x, double y, double z, double yaw, double pitch, double roll, double size, int rgb, float alpha) {
        Clip c = clips.get(clip);
        double a = Math.toRadians(270 - yaw), b = Math.toRadians(-pitch), e = Math.toRadians(roll), ca = Math.cos(a), sa = Math.sin(a), cb = Math.cos(b), sb = Math.sin(b), ce = Math.cos(e), se = Math.sin(e);
        // roll around z, then pitch around x, then yaw around y
        double[] q = {ca * ce - sa * sb * se, -ca * se - sa * sb * ce, sa * cb, cb * se, cb * ce, sb, -sa * ce - ca * sb * se, sa * se - ca * sb * ce, ca * cb};
        double[] pos = new double[3], rot = new double[3], sc = new double[3], w = new double[12];
        for (int i = 0; i < n; i++) {
            pos[0] = pos[1] = pos[2] = rot[0] = rot[1] = rot[2] = 0; sc[0] = sc[1] = sc[2] = 1;
            Channel[] of = c == null ? null : c.of[i];
            if (of != null) { if (of[0] != null) of[0].at(t, pos); if (of[1] != null) of[1].at(t, rot); if (of[2] != null) of[2].at(t, sc); }
            for (int k = 0; k < 3; k++) rot[k] += turn[i][k];
            double[] own = matrix(pivot[i], rot, pos, sc), up = parent[i] < 0 ? null : at[parent[i]], to = at[i];
            gone[i] = parent[i] >= 0 && gone[parent[i]] || Math.abs(sc[0]) + Math.abs(sc[1]) + Math.abs(sc[2]) < .02;
            if (up == null) System.arraycopy(own, 0, to, 0, 12);
            else for (int r = 0; r < 3; r++) for (int k = 0; k < 4; k++) to[r * 4 + k] = up[r * 4] * own[k] + up[r * 4 + 1] * own[4 + k] + up[r * 4 + 2] * own[8 + k] + (k == 3 ? up[r * 4 + 3] : 0);
            float[] p = quads[i];
            if (gone[i]) continue;
            for (int k = 0; k < p.length; k += 20) {
                for (int v = 0; v < 4; v++) {
                    float px = p[k + v * 5], py = p[k + v * 5 + 1], pz = p[k + v * 5 + 2];
                    double mx = (to[0] * px + to[1] * py + to[2] * pz + to[3]) * size, my = (to[4] * px + to[5] * py + to[6] * pz + to[7]) * size, mz = (to[8] * px + to[9] * py + to[10] * pz + to[11]) * size;
                    w[v * 3] = x + q[0] * mx + q[1] * my + q[2] * mz; w[v * 3 + 1] = y + q[3] * mx + q[4] * my + q[5] * mz; w[v * 3 + 2] = z + q[6] * mx + q[7] * my + q[8] * mz;
                }
                m.add(LegendVfxMesh.OWN + file, (float) w[0], (float) w[1], (float) w[2], p[k + 3], p[k + 4], (float) w[3], (float) w[4], (float) w[5], p[k + 8], p[k + 9],
                    (float) w[6], (float) w[7], (float) w[8], p[k + 13], p[k + 14], (float) w[9], (float) w[10], (float) w[11], p[k + 18], p[k + 19], rgb, alpha);
            }
        }
    }
}
