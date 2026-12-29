package dev.yucktheslime.tensurahearthwright.client.crossreverie;

import dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;
import static dev.yucktheslime.tensurahearthwright.client.crossreverie.CrossReverieCinematicTimeline.*;

/** Per-page stage direction. The silhouettes are world-space visual cues, not extra attacks. */
public record CrossReverieCinematicStyle(int color, int core, double size, int glyphPoints,
                                         String title,String charge,String release,String aftermath) {
    public static CrossReverieCinematicStyle of(Page p) {
        if(p==null)return null;
        return switch(p){
            case FLIGHT -> null;
            case LIGHTNING_BULLET -> new CrossReverieCinematicStyle(0xF182D8,0xFFF5FE,1.25,5,"LIGHTNING BULLET","Gather the light","Piercing bolt","Compact discharge");
            case AERO_SHREDDER -> new CrossReverieCinematicStyle(0xA9D754,0xF4FFDA,3.1,5,"AERO SHREDDER","Gather the wind","Sweeping gusts","Cyclone dispersal");
            case MAGIC_MINE -> new CrossReverieCinematicStyle(0xC8EBFF,0xFFFFFF,1.3,6,"MAGIC MINE / SUPER MINE","Inscribe; hold to scatter","Wait for contact","White detonation");
            case FREEZE_ZONE -> new CrossReverieCinematicStyle(0x6AD2FF,0xF4FEFF,.68,6,"FREEZE ZONE","Crossed rune","Ice dart","Jagged crystal");
            case CROSS_BLIZZARD -> new CrossReverieCinematicStyle(0x48AFFF,0xF4FEFF,1.8,6,"CROSS BLIZZARD","Cross Blizzard!","Frozen beam","Frozen frontier");
            case MATOI_IZUNA -> new CrossReverieCinematicStyle(0x7661EE,0xFAF5FF,2.4,8,"MATOI IZUNA","Raise the lightning sigil","Forked discharge","Electrical aftershock");
            case HEAVENS_FALL -> new CrossReverieCinematicStyle(0x696152,0xD7CCB9,.55,3,"HEAVEN’S FALL","Gather black stone","Stone volley","Shatter");
            case DARK_BULLET -> new CrossReverieCinematicStyle(0x45205D,0xD49AFF,.36,3,"DARK BULLET","Gather a pellet","Dark shot","Disperse");
            case MULTIPLEX_MAGIC -> new CrossReverieCinematicStyle(0x8E2BA6,0xF0B6FF,2.7,8,"MULTIPLEX MAGIC  /  BOSS-BUSTER","Gather one dark spell","The spell splits into copies","Each copy's abyss crushes");
            case DARK_ARC_SEEK -> new CrossReverieCinematicStyle(0x7335BD,0xD9B2FF,.85,3,"DARK ARC SEEK","Chant to the sky","Open the sky vortex","Lingering void");
            case BLACK_HOLE_ARROW -> new CrossReverieCinematicStyle(0x482187,0xC5ABFF,1.3,6,"BLACK HOLE ARROW","Touch the ground seal","Arrow released","Gravity collapse");
            case ABSOLUTE_ZERO -> new CrossReverieCinematicStyle(0x48BFF1,0xD8FAFF,1.35,6,"ABSOLUTE ZERO","Brace the wrist","Icy blast","Crystal sculpture");
            case FLARE_BURST -> new CrossReverieCinematicStyle(0xFF5420,0xFFCA63,1.2,8,"FLARE BURST","Concentrating fire","Flame released","Ember rain");
            case GRAVITY_ABYSS -> new CrossReverieCinematicStyle(0xA62B75,0xF0B6FF,2.7,8,"GRAVITY ABYSS  /  BOSS-BUSTER","Gather the abyss","Seer, arrow, Black Well and blast","The abyss crushes");
            case BLACK_WELL -> new CrossReverieCinematicStyle(0x3827A7,0xB98EFF,1.7,5,"BLACK WELL","Tear open the void","The Black Well opens","The well collapses");
            case WHITE_NOVA -> new CrossReverieCinematicStyle(0xB2DFFF,0xE9F5FF,2.2,8,"WHITE NOVA  /  BIOME-BUSTER","Gathering a spark","Quiet descent","The widening nova");
            case SHINING_LANCE -> new CrossReverieCinematicStyle(0xF6BB48,0xFFF2B7,1.05,4,"SHINING LANCE","Forging the light","Lance released","Light fracture");
            case DARKNESS_LANCE -> new CrossReverieCinematicStyle(0x83246E,0xEB81CB,1.1,4,"DARKNESS LANCE","Forging the dark","Lance released","Dark fracture");
            case ANNIHILATION_SPHERE -> new CrossReverieCinematicStyle(0xB75BDA,0xF2A0FF,1.8,8,"ANNIHILATION SPHERE  /  BOSS-BUSTER","Twin lances raised","Light and dark collide","Annihilation");
            case INFINITY_DETONATION -> new CrossReverieCinematicStyle(0xFF384F,0xFFD47B,2,8,"INFINITY DETONATION","Three detonations converge","Recursive compression","Successive detonations");
            case DARK_PRESS -> new CrossReverieCinematicStyle(0x6944BD,0xB8A0FF,1.2,4,"DARK PRESS","Gathering pressure","Descending pressure","Pressure collapse");
            case NARAKU -> new CrossReverieCinematicStyle(0x146D9B,0x87DDF9,1.5,4,"NARAKU","Opening the dark prison","Abyssal enclosure","Prison collapse");
            case ABYSSAL_THRONE -> new CrossReverieCinematicStyle(0xC4001E,0xFFB0B8,3.2,8,"ABYSSAL THRONE  /  WORLD BUSTER","Raise the staff","The domain closes","The false world shatters");
            case APOCALYPSE_ABYSS -> new CrossReverieCinematicStyle(0xD960EE,0xFFF0FF,2.6,8,"APOCALYPSE ABYSS  /  BOSS BUSTER","Plant the anchors","Thirteen pillars","The sky seal shatters");
        };
    }
    /** Maximum motion stays modest and fades continuously to baseline. */
    public double fov(Page p,boolean charge,boolean impact,double age,int ticks,double allowed){
        if(!p.grand||!Double.isFinite(age)||age<0||age>=ticks)return 0;
        // Distinct camera rhythms, all restoring vanilla FOV at phase boundaries.
        double amplitude=switch(p){
            case WHITE_NOVA -> charge?-2:impact?8:4;
            case ANNIHILATION_SPHERE -> charge?-3:impact?5:-7;
            case INFINITY_DETONATION -> charge?-2.5:impact?7:-4;
            case ABYSSAL_THRONE -> charge?-3:impact?6:-5;
            case APOCALYPSE_ABYSS -> charge?-3.5:impact?6:-6;
            default -> 0;
        };
        double motion=envelope(age,ticks,impact?2:5,8);
        if(impact&&p==Page.INFINITY_DETONATION)motion=Math.max(motion*.60,Math.max(echo(age,3,3),Math.max(echo(age,11,3),echo(age,19,3)))*.8);
        return amplitude*motion*clamp(allowed);
    }
    public static double delayedProgress(double age, double offset,double duration){
        return duration<=0?0:smooth((age-offset)/duration);
    }
    public static double echo(double age,int tick,double width){
        return width<=0?0:smooth(1-Math.abs(age-tick)/width);
    }
}
