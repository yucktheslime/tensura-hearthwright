package dev.yucktheslime.tensurahearthwright.client.hersummon;

import static dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.EarthItem;
import static dev.yucktheslime.tensurahearthwright.modules.hersummon.HerSummonContract.LearnedMove;

/**
 * Authored visual-only choreography. Angles are radians in Minecraft model coordinates;
 * positive arm X winds back, negative X reaches forward. Every clip has a measured
 * windup, accented contact and follow-through, then a soft return to locomotion.
 * No combat decisions, damage, item use or entity state are performed here.
 */
public final class JinkyungCombatChoreography {
    public record Pose(float torsoX,float torsoY,float rightX,float rightY,float rightZ,
                       float leftX,float leftY,float leftZ,float rightLegX,float leftLegX) {
        public Pose blend(Pose b,float t) {
            return new Pose(lerp(torsoX,b.torsoX,t),lerp(torsoY,b.torsoY,t),
                lerp(rightX,b.rightX,t),lerp(rightY,b.rightY,t),lerp(rightZ,b.rightZ,t),
                lerp(leftX,b.leftX,t),lerp(leftY,b.leftY,t),lerp(leftZ,b.leftZ,t),
                lerp(rightLegX,b.rightLegX,t),lerp(leftLegX,b.leftLegX,t));
        }
        public Pose mirror() {
            return new Pose(torsoX,-torsoY,leftX,-leftY,-leftZ,rightX,-rightY,-rightZ,leftLegX,rightLegX);
        }
    }
    public record Frame(Pose pose,float weight) {}
    private record Gesture(Pose draw,Pose ready,Pose contact,Pose follow,float recoverTicks) {}
    private JinkyungCombatChoreography(){}
    private static float clamp(double x){return (float)Math.max(0,Math.min(1,Double.isFinite(x)?x:0));}
    private static float lerp(float a,float b,float t){return a+(b-a)*t;}
    private static float ease(double x){float t=clamp(x);return t*t*(3-2*t);}
    private static Pose p(float bx,float by,float rx,float ry,float rz,float lx,float ly,float lz,float rl,float ll){
        return new Pose(bx,by,rx,ry,rz,lx,ly,lz,rl,ll);
    }
    private static final Pose REST=p(0,0,-.10f,0,.06f,-.10f,0,-.06f,0,0);
    private static final Pose BLADE_GUARD=p(.035f,.11f,-.55f,.14f,.25f,-.30f,.22f,-.13f,-.10f,.13f);
    private static final Pose FIST_GUARD=p(.07f,.13f,-.70f,-.21f,.16f,-.60f,.25f,-.13f,-.13f,.15f);
    public static Pose guard(boolean armed){return armed?BLADE_GUARD:FIST_GUARD;}
    private static final Gesture SWORD=new Gesture(
        p(.005f,.26f,-.85f,.39f,.38f,-.38f,.16f,-.13f,-.12f,.16f),
        p(-.06f,.42f,-1.48f,.74f,.61f,-.24f,.19f,-.21f,-.16f,.20f),
        p(.13f,-.24f,-1.18f,-.26f,.24f,-.50f,.24f,-.16f,-.20f,.07f),
        p(.16f,-.36f,-.72f,-.62f,-.09f,-.27f,.12f,-.20f,-.13f,.07f),14);
    private static final Gesture FIST=new Gesture(
        p(.08f,.19f,-.34f,.17f,.31f,-.72f,.19f,-.12f,-.13f,.14f),
        p(.03f,.35f,-.20f,.32f,.35f,-.78f,.24f,-.14f,-.17f,.16f),
        p(.14f,-.22f,-1.32f,-.16f,.02f,-.55f,.30f,-.10f,-.18f,.05f),
        p(.16f,-.27f,-1.00f,-.25f,.07f,-.51f,.24f,-.13f,-.15f,.08f),12);

    /** Native attackTime remains authoritative: this only shapes the swing seen by players. */
    public static Frame melee(double progress,boolean armed){
        float t=clamp(progress);Gesture g=armed?SWORD:FIST;Pose base=guard(armed);
        Pose pose=t<.24f?base.blend(g.ready,ease(t/.24f)):
            t<.46f?g.ready.blend(g.contact,ease((t-.24f)/.22f)):
            t<.68f?g.contact.blend(g.follow,ease((t-.46f)/.22f)):
            g.follow.blend(base,ease((t-.68f)/.32f));
        return new Frame(pose,ease(t/.09f)*ease((1-t)/.13f));
    }

    private static final Gesture SPRAY=new Gesture(
        p(.02f,.14f,-.48f,-.28f,.17f,-.26f,.13f,-.10f,-.08f,.09f),
        p(.065f,.12f,-1.10f,-.15f,.10f,-.46f,.20f,-.09f,-.15f,.14f),
        p(.13f,-.05f,-1.38f,-.13f,.13f,-.58f,.15f,-.15f,-.13f,.08f),
        p(.07f,.00f,-1.22f,-.16f,.14f,-.36f,.15f,-.10f,-.10f,.07f),13);
    private static final Gesture BATTERY=new Gesture(
        p(.035f,.09f,-.80f,-.31f,.09f,-.61f,.37f,-.07f,-.08f,.10f),
        p(-.065f,.20f,-1.62f,.35f,.35f,-.79f,.57f,-.13f,-.16f,.18f),
        p(.13f,-.13f,-1.36f,-.12f,.11f,-.45f,.16f,-.18f,-.19f,.10f),
        p(.08f,-.20f,-1.05f,-.25f,.10f,-.31f,.10f,-.19f,-.13f,.11f),17);
    private static final Gesture LIGHTER=new Gesture(
        p(.045f,.16f,-.65f,-.24f,.11f,-.60f,.38f,-.11f,-.10f,.11f),
        p(.03f,.31f,-.94f,.46f,.43f,-.46f,.22f,-.18f,-.12f,.15f),
        p(.13f,-.18f,-1.35f,-.10f,.23f,-.52f,.17f,-.20f,-.18f,.08f),
        p(.12f,-.32f,-1.02f,-.48f,.08f,-.28f,.15f,-.15f,-.13f,.08f),16);
    private static final Gesture BANDAGE=new Gesture(
        p(.05f,.03f,-.46f,-.39f,.05f,-.48f,.35f,-.06f,0,.04f),
        p(.10f,-.02f,-.85f,-.42f,.03f,-.80f,.41f,-.04f,-.04f,.05f),
        p(.14f,.05f,-1.10f,-.18f,.07f,-.88f,.39f,-.08f,-.08f,.06f),
        p(.10f,.01f,-.80f,-.27f,.08f,-.68f,.25f,-.09f,-.04f,.05f),15);
    private static final Gesture PHARMACY=new Gesture(
        p(.04f,.04f,-.64f,-.32f,.06f,-.51f,.29f,-.08f,-.07f,.07f),
        p(.08f,-.02f,-.91f,-.36f,.04f,-.84f,.33f,-.06f,-.05f,.09f),
        p(.11f,.02f,-1.27f,-.12f,.09f,-1.12f,.24f,-.09f,-.10f,.05f),
        p(.06f,.04f,-.86f,-.16f,.10f,-.74f,.16f,-.10f,-.05f,.05f),17);
    private static final Gesture COIL=new Gesture(
        p(.12f,.11f,-.48f,-.19f,.10f,-.31f,.26f,-.13f,-.09f,.11f),
        p(.18f,.21f,-.69f,.28f,.30f,-.69f,.29f,-.11f,-.13f,.14f),
        p(.25f,-.07f,-.48f,-.15f,.08f,-.44f,.12f,-.18f,-.20f,.12f),
        p(.09f,-.10f,-.41f,-.09f,.13f,-.30f,.14f,-.14f,-.09f,.10f),17);
    private static final Gesture TONIC=new Gesture(
        p(.015f,.10f,-.76f,-.21f,.08f,-.26f,.20f,-.09f,-.06f,.07f),
        p(-.06f,.05f,-1.73f,-.32f,.07f,-.45f,.25f,-.13f,-.09f,.10f),
        p(-.08f,.03f,-1.77f,-.30f,.11f,-.47f,.18f,-.18f,-.07f,.12f),
        p(.035f,-.05f,-.76f,-.12f,.14f,-.30f,.10f,-.21f,-.05f,.09f),17);
    private static final Gesture MANA=new Gesture(
        p(.015f,.13f,-.71f,-.30f,.13f,-.66f,.34f,-.14f,-.10f,.11f),
        p(-.04f,.27f,-.61f,.20f,.29f,-.91f,.30f,-.08f,-.16f,.14f),
        p(.14f,-.16f,-1.47f,-.15f,.07f,-.60f,.15f,-.17f,-.18f,.07f),
        p(.16f,-.25f,-1.10f,-.26f,.11f,-.37f,.18f,-.18f,-.13f,.08f),16);
    private static Gesture earth(EarthItem kind){
        return switch(kind){
            case SPRAY->SPRAY;case BATTERY_MOUSE->BATTERY;case LIGHTER->LIGHTER;
            case BANDAGE->BANDAGE;case PHARMACY_KIT->PHARMACY;case MOSQUITO_COIL->COIL;
            case ENERGY_TONIC->TONIC;case LASER_POINTER->null; // Claude owns the existing laser presentation.
        };
    }
    private static Frame clip(Gesture g,int phase,double age,int length){
        if(g==null)return null;
        if(phase==0){
            float t=clamp(age/Math.max(1,length));
            Pose pose=t<.45f?REST.blend(g.draw,ease(t/.45f)):
                g.draw.blend(g.ready,ease((t-.45f)/.55f));
            return new Frame(pose,ease(t/.17f));
        }
        // A field can linger for 80 ticks; the human who cast it should not remain frozen for 80 ticks.
        float t=clamp(age/Math.min(Math.max(1,length),g.recoverTicks));
        Pose pose=t<.20f?g.ready.blend(g.contact,ease(t/.20f)):
            t<.52f?g.contact.blend(g.follow,ease((t-.20f)/.32f)):
            g.follow.blend(REST,ease((t-.52f)/.48f));
        return new Frame(pose,1-ease((t-.50f)/.50f));
    }
    public static Frame earth(EarthItem kind,int phase,double age,int length){return clip(earth(kind),phase,age,length);}
    public static Frame learned(LearnedMove kind,int phase,double age,int length){return clip(kind==LearnedMove.MAGICAL_BLADE?SWORD:MANA,phase,age,length);}
    public static boolean showEarthProp(EarthItem kind,int phase,double age,int length){
        Gesture g=earth(kind);
        return age<length&&(g==null||phase==0||age<g.recoverTicks);
    }
}
