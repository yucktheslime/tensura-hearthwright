package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import java.util.List;
import java.util.Map;

/**
 * Authored Minecraft-native character choreography. Angles are degrees in model-local space.
 * Arms are authored destinations; body, head and leg angles are additive accents over native
 * movement. All cast times are visual only: the server's validated spell cue/debit/hit remains
 * authoritative. No renderer, camera, camera-facing angle, position or player input is modified.
 */
public final class CrossReveriePoseTimeline {
    private CrossReveriePoseTimeline() {}

    public record Arm(double pitch,double yaw,double roll) {
        public Arm mirror(){return new Arm(pitch,-yaw,-roll);}
        public Arm lerp(Arm to,double t){return new Arm(mix(pitch,to.pitch,t),mix(yaw,to.yaw,t),mix(roll,to.roll,t));}
        public Arm withPitch(double delta){return new Arm(pitch+delta,yaw,roll);}
    }
    private static final Arm ZERO=new Arm(0,0,0);
    public record Pose(Arm dominant,Arm support,Arm torso,Arm head,Arm dominantLeg,Arm supportLeg) {
        public Pose(Arm dominant,Arm support){this(dominant,support,ZERO,ZERO,ZERO,ZERO);}
        public Pose lerp(Pose to,double t){
            return new Pose(dominant.lerp(to.dominant,t),support.lerp(to.support,t),torso.lerp(to.torso,t),
                head.lerp(to.head,t),dominantLeg.lerp(to.dominantLeg,t),supportLeg.lerp(to.supportLeg,t));
        }
        /** Convert dominant/support to physical right/left order; center joints mirror too. */
        public Pose forRightDominant(boolean right){
            return right?this:new Pose(support.mirror(),dominant.mirror(),torso.mirror(),head.mirror(),
                supportLeg.mirror(),dominantLeg.mirror());
        }
    }
    public record Frame(Pose pose,double weight){}
    /** Weight per limb group, allowing native locomotion and flight poses to keep precedence. */
    public record Influence(double arms,double torso,double head,double legs){}
    private record Beat(int tick,Pose pose){}
    private record Gesture(Pose chamber,Pose gather,Pose ready,List<Beat> release,int recovery){
        int end(){return release.get(release.size()-1).tick();}
        int duration(){return end()+recovery;}
    }
    private static Arm j(double p,double y,double r){return new Arm(p,y,r);}
    // Each group of 3 degrees belongs to a named physical joint, not to a world transformation.
    private static Pose p(double rx,double ry,double rz, double lx,double ly,double lz,
                          double tx,double ty,double tz, double hx,double hy,double hz,
                          double dx,double dy,double dz, double sx,double sy,double sz){
        return new Pose(j(rx,ry,rz),j(lx,ly,lz),j(tx,ty,tz),j(hx,hy,hz),j(dx,dy,dz),j(sx,sy,sz));
    }
    private static Beat b(int t,Pose pose){return new Beat(t,pose);}
    private static Gesture g(Pose chamber,Pose gather,Pose ready,int recovery,Beat... beats){
        int previous=0;
        for(Beat beat:beats){
            if(beat.tick()<=previous)throw new IllegalArgumentException("unordered casting beats");
            previous=beat.tick();
        }
        if(beats.length==0||recovery<1||previous+recovery>100)throw new IllegalArgumentException("unbounded casting gesture");
        return new Gesture(chamber,gather,ready,List.of(beats),recovery);
    }

    // 1. DARK ARC SEEK: economical flick from the shoulder, lean from hip, point and recoil.
    private static final Gesture ARC=g(
        p(-12,18,26, -10,12,-10, -3,-8,3, 2,5,-2, -8,-5,6, 10,5,-5),
        p(-60,26,38, -35,30,-17, -8,-15,5, -5,11,-3, -12,-5,8, 15,6,-7),
        p(-96,-30,26, -42,22,-19, -6,-12,4, 0,8,-2, -14,-4,8, 14,5,-6),9,
        b(3,p(-112,4,8, -18,15,-12, 10,10,-3, 5,-6,1, 12,-4,10, -16,6,-8)),
        b(7,p(-76,16,24, -28,20,-17, -3,5,2, -2,-2,-1, 5,-3,6, -7,4,-5)),
        b(11,p(-35,4,8, -18,8,-9, 1,1,0, 0,-1,0, 2,-1,3, -2,2,-2)));

    // 2. BLACK HOLE ARROW: deliberate archer stance, pull string, release, absorb recoil.
    private static final Gesture ARROW=g(
        p(-32,-16,12, -62,26,-18, -3,-11,3, 0,8,-1, -10,-5,9, 12,7,-7),
        p(-96,-55,32, -108,2,-7, -6,-20,4, -2,14,-3, -16,-6,10, 18,9,-8),
        p(-72,-61,46, -99,6,-8, -9,-20,6, -4,15,-2, -18,-8,11, 20,10,-9),10,
        b(3,p(-95,22,30, -99,6,-8, 4,-4,-3, 3,3,1, -10,-5,10, 12,7,-8)),
        b(9,p(-110,5,12, -78,19,-15, 1,1,0, 0,-1,-1, -9,-4,7, 10,5,-6)),
        b(17,p(-57,-8,12, -43,10,-12, -2,0,0, 1,0,0, -3,-2,3, 4,3,-2)));

    // 3. ABSOLUTE ZERO: crossed guard, slow crystallization, broad symmetrical freeze wall.
    private static final Gesture ICE=g(
        p(-40,-16,13, -40,16,-13, -4,0,0, 3,0,0, -7,-5,6, -7,5,-6),
        p(-78,-54,3, -65,52,-3, -9,5,2, -4,-4,-1, -12,-6,10, 8,6,-10),
        p(-108,-35,13, -105,35,-13, -7,0,0, -8,0,0, -13,-8,12, -13,8,-12),12,
        b(3,p(-106,28,41, -106,-28,-41, 12,0,0, 5,0,0, 14,-8,12, -16,8,-12)),
        b(12,p(-92,23,29, -92,-23,-29, 5,0,0, 0,0,0, 10,-6,10, -12,6,-10)),
        b(16,p(-52,9,17, -52,-9,-17, -2,0,0, 1,0,0, 3,-3,4, -4,3,-4)));

    // ABSOLUTE ZERO encase: right arm thrust out, left hand bracing the right wrist.
    private static final Gesture BRACE=g(
        p(-30,-8,10, -25,20,-10, -2,-6,2, 2,4,0, -6,-4,6, 8,4,-6),
        p(-70,-12,4, -60,40,-4, 2,-10,2, 0,8,0, -12,-5,8, 12,5,-8),
        p(-90,-14,0, -84,48,0, 5,-12,2, 2,10,0, -14,-5,9, 14,5,-9),12,
        b(3,p(-96,-14,0, -90,48,0, 9,-12,2, 4,10,0, -16,-5,10, 16,5,-10)),
        b(14,p(-90,-14,0, -84,48,0, 6,-12,2, 2,10,0, -14,-5,9, 14,5,-9)),
        b(20,p(-60,-10,4, -55,30,-4, 2,-6,1, 1,5,0, -6,-3,5, 6,3,-5)));
    // FLARE BURST: palm thrust forward for the fire beam.
    private static final Gesture PALM=g(
        p(-30,10,15, -15,10,-10, -2,-6,2, 2,4,0, -6,-4,6, 8,4,-6),
        p(-70,-5,8, -25,15,-12, 0,-10,2, 0,8,0, -10,-5,8, 12,5,-8),
        p(-90,-8,0, -30,15,-14, 4,-12,2, 2,10,0, -14,-5,9, 14,5,-9),12,
        b(3,p(-98,-8,0, -25,10,-16, 8,-12,2, 4,10,0, -16,-5,10, 16,5,-10)),
        b(12,p(-90,-8,0, -28,12,-14, 5,-12,2, 2,10,0, -14,-5,9, 14,5,-9)),
        b(16,p(-55,-5,6, -20,10,-10, 2,-6,1, 1,5,0, -6,-3,5, 6,3,-5)));

    // 4. FLARE BURST: large rising sweep, crown the fire, release downward and away.
    private static final Gesture FIRE=g(
        p(-14,34,42, -55,28,-18, 1,13,5, 4,-10,-2, 6,-7,9, -10,6,-8),
        p(-83,34,45, -95,19,-20, -8,17,6, -7,-12,-3, -10,-7,11, 14,8,-9),
        p(-160,16,34, -61,21,-18, -12,13,6, -11,-9,-3, -18,-6,10, 20,9,-9),12,
        b(4,p(-119,-15,37, -35,-17,-27, 14,-13,-4, 6,9,3, 18,-5,10, -20,8,-8)),
        b(8,p(-95,18,42, -51,12,-15, 6,-4,3, 1,3,0, 10,-4,8, -12,6,-6)),
        b(13,p(-46,5,16, -22,9,-10, -1,2,0, 1,-1,0, 3,-2,4, -3,3,-3)));

    // 5. GRAVITY ABYSS: symmetrical lifted field, deliberate compress at 24-tick field end.
    private static final Gesture GRAVITY=g(
        p(-46,26,28, -46,-26,-28, -3,0,0, 0,0,0, -10,-5,9, -10,5,-9),
        p(-110,32,42, -110,-32,-42, -10,0,0, -10,0,0, -14,-7,11, -14,7,-11),
        p(-158,21,43, -158,-21,-43, -14,0,0, -13,0,0, -15,-8,12, -15,8,-12),12,
        b(6,p(-126,8,29, -126,-8,-29, -5,0,0, -5,0,0, -8,-7,10, -8,7,-10)),
        b(14,p(-89,-20,22, -89,20,-22, 8,0,0, 5,0,0, 8,-6,10, -8,6,-10)),
        b(24,p(-44,-26,13, -44,26,-13, 15,0,0, 10,0,0, 17,-8,12, -16,8,-12)),
        b(27,p(-63,-7,17, -63,7,-17, 4,0,0, 2,0,0, 7,-4,7, -8,4,-7)));

    // 6. WHITE NOVA: authoritative overhead lift, sustained descent to 36, shockwave recoil.
    private static final Gesture WHITE=g(
        p(-24,-13,23, -57,27,-17, -3,-9,4, 3,6,-1, -10,-4,8, 12,6,-6),
        p(-114,15,22, -85,32,-22, -12,-13,5, -13,10,-3, -18,-6,10, 20,8,-8),
        p(-174,4,12, -84,26,-20, -15,-10,3, -17,7,0, -20,-6,11, 22,8,-9),14,
        b(6,p(-169,-3,7, -64,21,-18, -10,-6,3, -17,4,0, -15,-6,10, 17,7,-8)),
        b(20,p(-152,11,16, -76,25,-18, -5,-5,2, -10,4,-1, -10,-5,9, 12,6,-7)),
        b(36,p(-103,-10,13, -94,14,-16, 10,0,0, 8,0,0, 14,-6,11, -15,6,-10)),
        b(41,p(-125,24,36, -113,-24,-34, -11,0,0, -5,0,0, -12,-8,11, 13,8,-11)),
        b(52,p(-66,12,22, -55,0,-16, -2,0,0, 1,0,0, 3,-4,6, -4,4,-6)));

    // 7. SHINING LANCE: narrow sightline, almost instantaneous thrust, clear recoil.
    private static final Gesture SHINING=g(
        p(-30,-10,18, -59,31,-15, -4,-9,3, -3,7,-1, -10,-5,8, 11,5,-7),
        p(-103,-25,19, -93,16,-12, -9,-14,2, -5,10,-1, -12,-7,10, 16,7,-8),
        p(-104,2,4, -73,30,-13, -6,-10,2, -2,7,0, -15,-6,10, 16,5,-8),9,
        b(2,p(-116,2,3, -48,22,-15, 13,9,-3, 3,-5,1, 15,-4,8, -19,7,-9)),
        b(5,p(-92,9,10, -66,21,-12, -7,4,1, -3,-2,0, -7,-4,7, 8,5,-6)),
        b(9,p(-61,3,12, -31,12,-9, 0,1,0, 1,-1,0, 2,-2,3, -3,2,-3)));

    // 8. DARKNESS LANCE: load opposite shoulder, diagonal thrust, longer return to guard.
    private static final Gesture DARK_LANCE=g(
        p(-42,22,24, -37,26,-15, -4,12,5, 0,-9,-1, -12,-6,9, 14,7,-7),
        p(-125,37,46, -85,31,-14, -12,20,6, -7,-13,-4, -17,-6,11, 20,8,-9),
        p(-136,24,33, -66,23,-16, -9,18,5, -4,-12,-3, -15,-5,10, 18,7,-8),11,
        b(4,p(-104,-23,9, -18,-20,-29, 16,-15,-5, 6,10,2, 19,-6,11, -20,8,-9)),
        b(10,p(-110,6,20, -48,17,-16, -5,-4,3, -3,3,-1, -7,-3,7, 9,4,-6)),
        b(16,p(-50,14,16, -29,12,-11, 1,1,0, 1,-1,0, 3,-2,4, -3,3,-3)));

    // 9. ANNIHILATION SPHERE: gather massive sphere, targeted descent 24 ticks, snap at impact.
    private static final Gesture SPHERE=g(
        p(-39,22,23, -39,-22,-23, -6,0,0, -2,0,0, -12,-7,11, -12,7,-11),
        p(-100,29,38, -100,-29,-38, -12,0,0, -10,0,0, -16,-8,12, -16,8,-12),
        p(-145,-22,17, -139,22,-17, -15,0,0, -14,0,0, -20,-8,12, -20,8,-12),14,
        b(5,p(-126,4,11, -111,13,-20, 8,4,-2, 4,-3,0, 12,-6,11, -14,7,-10)),
        b(15,p(-104,0,12, -68,22,-19, 3,3,0, 5,-2,0, 7,-6,9, -9,7,-8)),
        b(24,p(-116,-8,6, -45,-8,-17, 14,-5,-3, 9,4,1, 17,-6,11, -19,7,-10)),
        b(29,p(-139,24,27, -69,-16,-27, -10,3,4, -8,-1,-2, -10,-7,11, 12,7,-9)),
        b(34,p(-56,9,16, -36,12,-12, -1,1,1, 1,-1,0, 3,-3,5, -4,3,-4)));

    // 10. INFINITY DETONATION: asymmetric pulse calls on native 19/27/35/42 release ticks.
    private static final Gesture INFINITY=g(
        p(-53,-43,15, -53,43,-15, -6,0,0, 4,0,0, -12,-5,10, -12,5,-10),
        p(-110,-26,26, -110,26,-26, -10,0,0, -8,0,0, -15,-7,11, -15,7,-11),
        p(-166,22,36, -166,-22,-36, -15,0,0, -16,0,0, -19,-8,12, -19,8,-12),14,
        b(6,p(-146,23,37, -146,-23,-37, -8,0,0, -11,0,0, -13,-7,11, -13,7,-11)),
        b(19,p(-109,35,44, -131,-10,-24, 9,9,-4, 6,-7,2, 12,-8,11, -14,6,-10)),
        b(27,p(-131,10,24, -109,-35,-44, 9,-9,4, 6,7,-2, -14,-6,10, 12,8,-11)),
        b(35,p(-105,45,42, -105,-45,-42, 11,0,0, 8,0,0, 17,-8,12, -16,8,-12)),
        b(42,p(-136,36,38, -136,-36,-38, -12,0,0, -6,0,0, -12,-8,12, 13,8,-12)),
        b(50,p(-67,17,23, -67,-17,-23, -2,0,0, 1,0,0, 4,-4,6, -4,4,-6)));

    // 11. DARK PRESS: one elevated palm drives the pressure down at the 14-tick impact.
    private static final Gesture PRESS=g(
        p(-22,20,33, -32,20,-12, 0,9,4, 0,-7,-1, -8,-6,9, 10,7,-7),
        p(-102,28,39, -54,32,-19, -8,14,6, -10,-10,-3, -12,-7,11, 14,8,-8),
        p(-158,16,29, -38,28,-14, -13,12,4, -15,-9,-2, -18,-7,11, 19,8,-9),11,
        b(5,p(-105,4,24, -34,26,-13, 4,2,2, 5,-1,0, 8,-6,10, -10,7,-8)),
        b(14,p(-42,-17,10, -23,18,-16, 17,-8,-4, 12,5,1, 19,-6,11, -20,8,-9)),
        b(18,p(-65,-3,19, -36,22,-12, -4,2,1, -2,-1,0, -7,-4,7, 8,5,-6)));

    // 12. NARAKU: staggered enclosing frame, lock prison at 26, controlled withdrawal.
    private static final Gesture PRISON=g(
        p(-46,28,22, -70,-24,-22, -4,-9,3, -1,7,-1, -10,-5,10, 12,7,-8),
        p(-125,24,32, -77,-28,-26, -9,-13,5, -7,10,-2, -15,-7,11, 18,8,-9),
        p(-144,16,22, -99,24,-12, -11,-10,4, -9,7,-1, -19,-6,11, 20,7,-8),13,
        b(5,p(-114,13,24, -86,-13,-18, -5,-4,3, -3,3,-1, -9,-5,9, 10,6,-8)),
        b(18,p(-92,-27,7, -111,28,-8, 8,4,-2, 7,-3,0, 11,-6,11, -14,7,-9)),
        b(26,p(-82,-37,5, -109,36,-5, 12,0,0, 10,0,0, 15,-7,11, -16,7,-10)),
        b(31,p(-61,-15,16, -79,14,-17, -3,0,1, 0,0,0, 5,-4,6, -6,4,-6)));

    // 13. APOCALYPSE ABYSS: four actual rune marker beats at ticks 8/16/24/32; close
    // at 40, impact at 44. A monumental ritual silhouette; no artificial extra hits.
    private static final Gesture APOCALYPSE=g(
        p(-69,-43,12, -42,34,-17, -5,-11,4, 3,8,-1, -12,-7,11, 14,8,-9),
        p(-103,-36,29, -140,34,-32, -11,-12,5, -10,9,-3, -18,-7,11, 20,8,-10),
        p(-172,15,26, -139,-23,-32, -15,-14,5, -15,10,-3, -20,-8,12, 22,9,-11),14,
        b(8,p(-111,-7,8, -149,-25,-35, -6,-14,3, -6,10,-2, -13,-7,10, 15,7,-9)),
        b(16,p(-145,29,34, -106,14,-9, -5,14,-3, -5,-10,2, 15,-7,9, -13,7,-10)),
        b(24,p(-89,46,34, -136,-30,-32, 6,16,-5, 5,-12,3, 14,-8,11, -12,8,-10)),
        b(32,p(-141,25,31, -90,-46,-34, 6,-16,5, 5,12,-3, -12,-8,10, 14,8,-11)),
        b(40,p(-72,-19,16, -72,19,-16, 13,0,0, 10,0,0, 17,-8,12, -18,8,-12)),
        b(44,p(-120,32,41, -120,-32,-41, -11,0,0, -5,0,0, -12,-8,12, 13,8,-12)),
        b(52,p(-68,9,20, -68,-9,-20, -2,0,0, 2,0,0, 4,-4,6, -5,4,-6)));

    private static final Gesture REFLECT=g(
        p(-40,-24,15,-40,24,-15,-4,0,0,2,0,0,-8,-5,8,-8,5,-8),
        p(-80,-34,18,-80,34,-18,-7,0,0,-4,0,0,-12,-6,10,-12,6,-10),
        p(-108,-12,12,-108,12,-12,-8,0,0,-8,0,0,-15,-7,11,-15,7,-11),10,
        b(4,p(-112,6,15,-112,-6,-15,8,0,0,4,0,0,12,-6,10,-12,6,-10)),
        b(10,p(-78,0,14,-78,0,-14,1,0,0,0,0,0,3,-3,5,-3,3,-5)));

    // Rapid, short upper-body recoil only. Repeats without a grand-motion windup.
    private static final Gesture BULLET=g(
        new Pose(j(-72,-8,8),j(-15,8,-4)),
        new Pose(j(-82,-6,8),j(-17,8,-5)),
        new Pose(j(-90,-3,7),j(-16,8,-4)),2,
        b(1,new Pose(j(-101,2,8),j(-17,8,-5))),
        b(3,new Pose(j(-85,-3,8),j(-16,8,-4))));
    private static final Gesture LIGHTNING=g(
        p(-36,12,18,-38,24,-14,-4,-8,2,3,5,0,-8,-5,8,10,6,-7),
        p(-125,-5,13,-70,23,-16,-10,-6,3,-12,5,0,-13,-6,8,14,7,-8),
        p(-168,-8,10,-65,24,-18,-8,-7,2,-12,5,0,-15,-7,9,14,7,-8),12,
        b(3,p(-115,4,11,-44,15,-15,11,7,-4,3,-5,0,12,-7,10,-14,8,-8)),
        b(12,p(-96,8,18,-42,15,-16,4,4,0,1,-2,0,7,-5,7,-8,6,-6)),
        b(18,p(-45,7,12,-25,10,-12,-1,0,0,1,0,0,3,-2,3,-3,3,-2)));
    private static final Gesture EARTH_VOLLEY=g(p(-25,-2,20,-40,15,-18,-5,-3,2,3,0,0,-8,-5,7,10,5,-7),p(-72,14,32,-58,20,-30,-8,8,0,-5,-3,0,-10,-6,8,12,6,-8),p(-114,8,18,-65,18,-28,-5,6,0,0,-3,0,-11,-6,8,13,7,-8),4,b(2,p(-105,-4,12,-45,13,-18,8,-7,0,3,4,0,10,-6,8,-12,7,-8)),b(4,p(-72,8,18,-45,15,-18,-2,3,0,1,0,0,-3,-3,4,4,3,-3)));
    // MULTIPLEX: one hand raised straight up to fire the Black Hole Arrow into the overhead gate.
    private static final Gesture MULTIPLEX=g(
        p(-20,-12,25,-54,24,-22,-4,-8,4,4,5,-1,-10,-6,8,14,7,-8),
        p(-105,10,25,-80,22,-22,-10,-12,5,-12,8,-3,-15,-8,11,17,8,-9),
        p(-120,4,12,-60,20,-17,-8,-8,4,-14,6,0,-14,-8,10,16,8,-9),12,
        b(10,p(-176,0,4,-40,15,-20,-6,0,0,-22,0,0,-12,-7,9,14,8,-8)),
        b(20,p(-178,0,2,-42,15,-22,-8,0,0,-24,0,0,-13,-7,9,15,8,-8)),
        b(24,p(-166,0,6,-45,15,-22,-4,0,0,-22,0,0,-12,-7,9,14,8,-8)),
        b(34,p(-174,0,4,-40,15,-20,-6,0,0,-20,0,0,-12,-7,9,14,8,-8)),
        b(48,p(-110,-8,12,-48,16,-15,4,6,-2,2,-3,0,7,-6,7,-9,6,-6)),
        b(64,p(-95,6,13,-45,12,-13,-3,4,0,1,-1,0,4,-4,5,-4,4,-4)));
    private static final Map<String,Gesture> GESTURES=Map.ofEntries(
        Map.entry("multiplex_magic",MULTIPLEX),
        Map.entry("abyssal_throne",APOCALYPSE),
        Map.entry("heavens_fall",EARTH_VOLLEY),
        Map.entry("matoi_izuna",LIGHTNING),Map.entry("lightning_bullet",BULLET),Map.entry("aero_shredder",GRAVITY),Map.entry("freeze_zone",ICE),Map.entry("cross_blizzard",ICE),Map.entry("magic_mine",FIRE),
        Map.entry("dark_bullet",BULLET),Map.entry("dark_arc_seek",ARC),Map.entry("black_hole_arrow",ARROW),
        Map.entry("absolute_zero",BRACE),Map.entry("flare_burst",PALM),
        Map.entry("gravity_abyss",MULTIPLEX),Map.entry("black_well",GRAVITY),Map.entry("gravity_abyssal",GRAVITY),
        Map.entry("white_nova",WHITE),Map.entry("shining_lance",SHINING),
        Map.entry("darkness_lance",DARK_LANCE),Map.entry("annihilation_sphere",SPHERE),
        Map.entry("annihilation_spear",SPHERE),Map.entry("infinity_detonation",INFINITY),
        Map.entry("dark_press",PRESS),Map.entry("naraku",PRISON),
        Map.entry("apocalypse_abyss",APOCALYPSE),Map.entry("magic_reflection",REFLECT));

    public static boolean supports(String page){return page!=null&&GESTURES.containsKey(page);}
    public static int releaseLength(String page){return require(page).duration();}

    /** Chamber -> visible draw/wind-up -> fully held casting silhouette. */
    public static Frame charge(String page,double age,int chargeTicks){
        Gesture g=require(page);
        age=nonnegative(age);
        double duration=Math.max(1,chargeTicks);
        double mid=Math.max(1,duration*.28), ready=Math.max(mid+1,duration*.87);
        Pose base=age<mid?curve(null,g.chamber(),g.gather(),g.ready(),0,mid,ready-mid,age/mid):
            curve(g.chamber(),g.gather(),g.ready(),null,mid,ready-mid,0,(age-mid)/(ready-mid));
        // A subtle held breath is intentionally not the authored motion; each spell establishes
        // a distinct stance and large gesture before it reaches its prepared hold.
        double pulse=Math.sin(nonnegative(age-ready)*.13)*ease((age-ready)/8)*1.2;
        base=new Pose(base.dominant().withPitch(pulse),base.support().withPitch(-pulse*.45),
            base.torso().withPitch(pulse*.22),base.head().withPitch(-pulse*.16),
            base.dominantLeg(),base.supportLeg());
        return new Frame(base,ease(age/Math.min(5,Math.max(1,duration*.40))));
    }

    /** Distinct multi-beat trajectory; transitions start from the actual most recent charged pose. */
    public static Frame release(String page,double age,Frame from){
        Gesture g=require(page);
        age=nonnegative(age);
        Frame start=from==null?new Frame(g.ready(),0):from;
        Beat first=g.release().get(0);
        Pose result=start.pose();
        double gain=mix(start.weight(),1,ease(age/first.tick()));
        int previous=0;
        for(int i=0;i<g.release().size();i++){
            Beat beat=g.release().get(i);
            if(age<=beat.tick()){
                Pose prior=i==0?null:i==1?start.pose():g.release().get(i-2).pose();
                Pose next=i+1<g.release().size()?g.release().get(i+1).pose():null;
                double before=i==0?0:previous-(i==1?0:g.release().get(i-2).tick());
                double after=next==null?0:g.release().get(i+1).tick()-beat.tick();
                result=curve(prior,result,beat.pose(),next,before,beat.tick()-previous,after,(age-previous)/(beat.tick()-previous));
                return new Frame(result,clamp(gain));
            }
            result=beat.pose();previous=beat.tick();
        }
        return new Frame(result,clamp(gain*(1-ease((age-g.end())/g.recovery()))));
    }
    /** A stopped or invalid cast lowers the silhouette without playing a successful strike. */
    public static Frame cancel(double age,Frame from){
        return new Frame(from.pose(),clamp(from.weight()*(1-ease(nonnegative(age)/6))));
    }

    /** No movement mutation: stationary ground poses can brace, moving players keep native
     * stride, mounted/airborne players keep native leg pose, gliding/swimming also reduce arms. */
    public static Influence influence(boolean onGround,boolean gliding,boolean swimming,boolean riding,
                                      boolean crouching,double horizontalSpeed){
        if(gliding||swimming)return new Influence(.70,.18,.42,0);
        if(riding)return new Influence(.88,.40,.65,0);
        if(!onGround)return new Influence(1,.38,.70,0);
        double steady=Double.isFinite(horizontalSpeed)?1-ease((nonnegative(horizontalSpeed)-.018)/.20):0;
        return new Influence(1,.72+.28*steady,.82+.18*steady,steady*(crouching?.30:1));
    }

    /** Used by the native model hook to undo only its own last rotation write. Another mod
     * may have changed a rotation in the meantime; in that case preserve that current value. */
    static float restoreAxis(float baseline,float written,float current){
        return Float.isFinite(written)&&Float.floatToRawIntBits(current)==Float.floatToRawIntBits(written)?baseline:current;
    }

    /** Monotone cubic Hermite: carries angular velocity through a beat while preventing
     * overextension beyond authored endpoints. Opposing movements naturally ease at reversal.
     * Uses time-weighted secants so a short release beat follows a long anticipation smoothly. */
    private static double tangent(double a,double b,double dtA,double dtB){
        if(dtA<=0||dtB<=0||a*b<=0)return 0;
        double w1=2*dtB+dtA,w2=dtB+2*dtA;
        return (w1+w2)/(w1/a+w2/b);
    }
    private static double cubic(Double prior,double from,double to,Double next,double before,double span,double after,double u){
        u=clamp(u);if(u==0)return from;if(u==1)return to;
        double slope=(to-from)/span;
        double m0=prior==null?0:tangent((from-prior)/before,slope,before,span)*span;
        double m1=next==null?0:tangent(slope,(next-to)/after,span,after)*span;
        double u2=u*u,u3=u2*u;
        double out=(2*u3-3*u2+1)*from+(u3-2*u2+u)*m0+(-2*u3+3*u2)*to+(u3-u2)*m1;
        return Math.max(Math.min(from,to),Math.min(Math.max(from,to),out));
    }
    private static Arm curveArm(Arm prev,Arm a,Arm b,Arm next,double before,double span,double after,double u){
        return new Arm(cubic(prev==null?null:prev.pitch(),a.pitch(),b.pitch(),next==null?null:next.pitch(),before,span,after,u),
            cubic(prev==null?null:prev.yaw(),a.yaw(),b.yaw(),next==null?null:next.yaw(),before,span,after,u),
            cubic(prev==null?null:prev.roll(),a.roll(),b.roll(),next==null?null:next.roll(),before,span,after,u));
    }
    private static Pose curve(Pose prev,Pose a,Pose b,Pose next,double before,double span,double after,double u){
        return new Pose(curveArm(prev==null?null:prev.dominant(),a.dominant(),b.dominant(),next==null?null:next.dominant(),before,span,after,u),
            curveArm(prev==null?null:prev.support(),a.support(),b.support(),next==null?null:next.support(),before,span,after,u),
            curveArm(prev==null?null:prev.torso(),a.torso(),b.torso(),next==null?null:next.torso(),before,span,after,u),
            curveArm(prev==null?null:prev.head(),a.head(),b.head(),next==null?null:next.head(),before,span,after,u),
            curveArm(prev==null?null:prev.dominantLeg(),a.dominantLeg(),b.dominantLeg(),next==null?null:next.dominantLeg(),before,span,after,u),
            curveArm(prev==null?null:prev.supportLeg(),a.supportLeg(),b.supportLeg(),next==null?null:next.supportLeg(),before,span,after,u));
    }

    private static Gesture require(String page){
        Gesture g=GESTURES.get(page);
        if(g==null)throw new IllegalArgumentException("No casting pose for "+page);
        return g;
    }
    private static double nonnegative(double v){return Double.isFinite(v)?Math.max(0,v):0;}
    private static double clamp(double v){return Double.isFinite(v)?Math.max(0,Math.min(1,v)):0;}
    private static double ease(double v){v=clamp(v);return v*v*(3-2*v);}
    private static double mix(double a,double b,double t){return a+(b-a)*t;}
}
