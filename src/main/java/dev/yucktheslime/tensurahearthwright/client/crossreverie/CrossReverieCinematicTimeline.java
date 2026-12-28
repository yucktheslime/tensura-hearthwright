package dev.yucktheslime.tensurahearthwright.client.crossreverie;

/** Pure, bounded animation clock. Does not infer when a server spell has actually hit. */
public final class CrossReverieCinematicTimeline {
    private CrossReverieCinematicTimeline() {}
    public static double clamp(double n) {
        return Double.isFinite(n) ? Math.max(0, Math.min(1, n)) : 0;
    }
    public static double smooth(double n) { n=clamp(n); return n*n*(3-2*n); }
    public static double progress(double age, int duration) {
        return duration <= 0 ? 0 : clamp(age/duration);
    }
    public static double envelope(double age, int duration, double attack, double release) {
        if (!Double.isFinite(age) || duration<=0 || age<0 || age>=duration) return 0;
        return smooth(Math.min(age/Math.max(1, attack), (duration-age)/Math.max(1, release)));
    }
    /** Subtle relative FOV motion, only after authoritative release; always returns to normal. */
    public static double fovDelta(boolean nova, boolean impact, double age, int duration, double allowed) {
        double e=envelope(age,duration,5,8);
        return (nova ? (impact?4.0:3.0) : (impact?1.5:-4.0))*e*clamp(allowed);
    }
    /** White Nova's tiny star travels from sky to the confirmed impact point. */
    public static double novaAltitude(double age, int duration) {
        double p=progress(age,duration); return .55 + 18.0*(1-p);
    }
    /** The focused orb compresses inward; never expands to a biome-sized effect. */
    public static double sphereRadius(double age, int duration) {
        return 2.3 - 1.45*smooth(progress(age,duration));
    }
    /** Exponential-looking smooth wave; visual maximum is bounded to server cue's distance. */
    public static double novaWave(double age, int duration, double radius) {
        double r=Double.isFinite(radius)?Math.max(.6,Math.min(64,radius)):.6;
        return .6 + (r-.6)*smooth(progress(age,duration));
    }
    /** Apocalypse Abyss's four confirmed cardinal marker phases, tied to its 44-tick server cue. */
    public static double abyssMarkerVisibility(double age, int duration, int marker) {
        if(marker<0||marker>=4||age<0||age>=duration||duration<=0)return 0;
        double local=44*progress(age,duration)-8*(marker+1);
        return smooth(local/4);
    }
    /** Four markers hold seven blocks out until the final twelve server ticks, then close. */
    public static double abyssMarkerRadius(double age, int duration) {
        return 7.0-6.6*smooth((44*progress(age,duration)-32)/12);
    }
    /** Focused impact aftermath collapses inward, never simulating an area of damage. */
    public static double abyssImpactRadius(double age,int duration) {
        return 4.0-3.45*smooth(progress(age,duration));
    }
    public static double abyssFovDelta(boolean impact,double age,int duration,double allowed) {
        return (impact?3.0:-2.5)*envelope(age,duration,5,8)*clamp(allowed);
    }
}
