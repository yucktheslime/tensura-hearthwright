package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import java.util.Map;

/** Minecraft-sized casting gesture keyframes. Pure math; does not read or mutate a game object.
 * Canon-inspired silhouettes, not frame-for-frame reconstructions of any specific animation.
 * Angles are degrees in HumanoidModel local space. Dominant hand is right in the authored poses.
 */
public final class CrossReveriePoseTimeline {
    private CrossReveriePoseTimeline() {}

    public record Arm(double pitch, double yaw, double roll) {
        public Arm mirror() { return new Arm(pitch, -yaw, -roll); }
        public Arm lerp(Arm to, double a) {
            return new Arm(mix(pitch,to.pitch,a), mix(yaw,to.yaw,a), mix(roll,to.roll,a));
        }
    }
    public record Pose(Arm dominant, Arm support) {
        public Pose lerp(Pose to, double a) {
            return new Pose(dominant.lerp(to.dominant,a), support.lerp(to.support,a));
        }
        /** Convert to physical right/left arm order while preserving handedness. */
        public Pose forRightDominant(boolean right) {
            return right ? this : new Pose(support.mirror(), dominant.mirror());
        }
    }
    public record Frame(Pose pose, double weight) {}
    private record Gesture(Pose chamber, Pose ready, Pose strike, int snap, int hold, int recover) {
        int duration() { return snap + hold + recover; }
    }

    private static Pose pose(double rx,double ry,double rz,double lx,double ly,double lz) {
        return new Pose(new Arm(rx,ry,rz), new Arm(lx,ly,lz));
    }
    private static Gesture gesture(Pose chamber,Pose ready,Pose strike,int snap,int hold,int recover) {
        return new Gesture(chamber,ready,strike,snap,hold,recover);
    }

    private static final Map<String,Gesture> GESTURES = Map.ofEntries(
        // Quick one-hand command, hand held low before a sudden forward extension.
        Map.entry("dark_arc_seek",gesture(
            pose(-24,-25,12,-12,8,-8),pose(-57,-30,8,-16,12,-10),
            pose(-101,-5,6,-20,18,-12),3,3,7)),
        // Dark Press: one high hand gathers weight, then emphatically drives it downward.
        // The support hand stays low; deliberately distinct from two-handed Gravity Abyss.
        Map.entry("dark_press",gesture(
            pose(-36,18,24,-18,16,-12),pose(-148,15,28,-24,20,-14),
            pose(-34,-16,7,-22,16,-14),5,5,9)),
        // Draw an invisible bow, point the opposing hand toward the target and release.
        Map.entry("black_hole_arrow",gesture(
            pose(-60,-44,26,-55,32,-10),pose(-72,-52,40,-94,5,-6),
            pose(-93,12,22,-94,5,-8),3,4,8)),
        // Crossed gathering into a symmetrical ice-wall gesture.
        Map.entry("absolute_zero",gesture(
            pose(-62,-48,4,-62,48,-4),pose(-82,-28,14,-82,28,-14),
            pose(-112,16,20,-112,-16,-20),4,5,8)),
        // A pronounced dominant-arm sweep and an opposing guard.
        Map.entry("flare_burst",gesture(
            pose(-22,18,28,-45,24,-22),pose(-145,18,20,-47,26,-12),
            pose(-100,18,35,-24,14,-14),5,4,8)),
        // Lift both hands high, then visibly press inward and down.
        Map.entry("gravity_abyss",gesture(
            pose(-54,22,22,-54,-22,-22),pose(-137,18,36,-137,-18,-36),
            pose(-52,-26,14,-52,26,-14),6,6,10)),
        Map.entry("gravity_abyssal",gesture(
            pose(-54,22,22,-54,-22,-22),pose(-137,18,36,-137,-18,-36),
            pose(-52,-26,14,-52,26,-14),6,6,10)),
        // A single decisive overhead summoning gesture; asymmetric and restrained.
        Map.entry("white_nova",gesture(
            pose(-45,-20,12,-26,15,-10),pose(-170,6,10,-65,24,-10),
            pose(-102,-5,8,-35,14,-12),5,7,12)),
        Map.entry("shining_lance",gesture(
            pose(-38,-32,22,-53,28,-20),pose(-88,8,10,-48,28,-17),
            pose(-112,5,4,-40,18,-20),3,5,8)),
        Map.entry("darkness_lance",gesture(
            pose(-42,22,20,-38,22,-18),pose(-116,30,28,-58,20,-12),
            pose(-98,-12,8,-12,-12,-30),4,5,9)),
        // Two-handed sphere compression followed by the dominant-hand launch.
        Map.entry("annihilation_sphere",gesture(
            pose(-60,-48,8,-60,48,-8),pose(-98,-32,8,-98,32,-8),
            pose(-120,5,12,-40,12,-18),5,7,12)),
        Map.entry("annihilation_spear",gesture(
            pose(-64,-30,12,-55,32,-12),pose(-125,30,20,-57,23,-14),
            pose(-119,-4,5,-28,15,-22),5,7,12)),
        // Full-body silhouette from arms only: do not take over legs or flying transforms.
        Map.entry("infinity_detonation",gesture(
            pose(-66,-25,22,-66,25,-22),pose(-152,18,37,-152,-18,-37),
            pose(-128,40,40,-128,-40,-40),6,8,14)),
        // Apocalypse Abyss: ceremonial asymmetric cross-guard, then mark targets in
        // succession before the closing two-handed seal. The held section is articulated below.
        Map.entry("apocalypse_abyss",gesture(
            pose(-67,-38,12,-45,32,-16),pose(-162,13,22,-105,33,-14),
            pose(-100,-6,8,-142,-24,-32),8,36,12)),
        // Naraku: frame the focused prison with a staggered pair of hands, then close inward.
        // No broad outward push like Absolute Zero; the closing hands remain near its axis.
        Map.entry("naraku",gesture(
            pose(-44,28,22,-68,-25,-20),pose(-104,18,18,-69,-20,-18),
            pose(-83,-33,4,-108,32,-6),5,21,11)),
        Map.entry("magic_reflection",gesture(
            pose(-48,-28,16,-52,32,-16),pose(-100,-20,10,-100,20,-10),
            pose(-110,8,12,-110,-8,-12),3,4,8))
    );

    public static boolean supports(String page) { return page != null && GESTURES.containsKey(page); }

    public static int releaseLength(String page) {
        return require(page).duration();
    }

    public static Frame charge(String page,double age,int chargeTicks) {
        Gesture g=require(page);
        age=Math.max(0,age);
        double chargeDuration=Math.max(1,chargeTicks);
        double progress=ease(age/Math.max(3,chargeDuration*.72));
        Pose base=g.chamber().lerp(g.ready(),progress);
        // Small held-charge motion; fades in smoothly rather than jittering at the wind-up.
        double pulse=ease(age/8)*Math.sin(age*.18)*1.6;
        base=new Pose(new Arm(base.dominant().pitch()+pulse,base.dominant().yaw(),base.dominant().roll()),
                      new Arm(base.support().pitch()-pulse*.55,base.support().yaw(),base.support().roll()));
        return new Frame(base,ease(age/5));
    }

    public static Frame release(String page,double age,Frame from) {
        Gesture g=require(page);
        age=Math.max(0,age);
        Frame start=from==null?new Frame(g.ready(),0):from;
        double thrust=ease(age/g.snap());
        Pose result=start.pose().lerp(g.strike(),thrust);
        // The grand seal's three marker gestures occupy its own held window. No extra
        // casting authority, no second release on impact, and no change to other pages.
        if("apocalypse_abyss".equals(page)&&age>g.snap()){
            double holdAge=age-g.snap();
            // Server's four visual cardinal marks appear at descent ticks 8,16,24,32.
            Pose secondMarker=pose(-138,26,30,-97,9,-8);
            Pose thirdMarker=pose(-91,50,29,-130,-24,-24);
            Pose fourthMarker=pose(-137,19,24,-91,-48,-29);
            Pose closingSeal=pose(-75,15,27,-75,-15,-27);
            if(holdAge<=8)result=g.strike().lerp(secondMarker,ease(holdAge/8));
            else if(holdAge<=16)result=secondMarker.lerp(thirdMarker,ease((holdAge-8)/8));
            else if(holdAge<=24)result=thirdMarker.lerp(fourthMarker,ease((holdAge-16)/8));
            else if(holdAge<=32)result=fourthMarker.lerp(closingSeal,ease((holdAge-24)/8));
            else result=closingSeal;
        }
        double gain=mix(start.weight(),1,thrust);
        double recover=ease((age-g.snap()-g.hold())/g.recover());
        return new Frame(result,clamp(gain*(1-recover)));
    }

    /** A cancelled/undercharged spell simply lowers the arms. It never plays a successful cast. */
    public static Frame cancel(double age,Frame from) {
        return new Frame(from.pose(),clamp(from.weight()*(1-ease(Math.max(0,age)/6))));
    }

    private static Gesture require(String page) {
        Gesture g=GESTURES.get(page);
        if(g==null)throw new IllegalArgumentException("No casting pose for "+page);
        return g;
    }
    private static double clamp(double a){return Math.max(0,Math.min(1,a));}
    private static double ease(double a){a=clamp(a);return a*a*(3-2*a);}
    private static double mix(double a,double b,double t){return a+(b-a)*t;}
}
