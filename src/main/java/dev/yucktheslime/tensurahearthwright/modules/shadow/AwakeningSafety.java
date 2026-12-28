package dev.yucktheslime.tensurahearthwright.modules.shadow;

/** Small deterministic policy for awakening-only safety. No Minecraft dependencies. */
public final class AwakeningSafety {
    private AwakeningSafety() {}
    public static final int GRACE_TICKS=200, ABSORPTION_TICKS=600, ABSORPTION_AMPLIFIER=3;
    public static final int MAX_REMEMBERED=64, MAX_PULSE_TARGETS=16;
    public static final double PULSE_RADIUS=6, KNOCKBACK=.75;
    public static long deadline(long now){return now+GRACE_TICKS;}
    public static boolean active(long now,long expires){return expires>now && expires-now<=GRACE_TICKS;}
    public static float pulseDamage(float health){return Float.isFinite(health)?Math.min(4f,Math.max(0,health-1f)):0f;}
}
