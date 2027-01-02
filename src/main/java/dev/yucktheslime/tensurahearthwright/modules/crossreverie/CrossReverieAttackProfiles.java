package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.Page;

/** Bounded combat choreography, not a claim of exact canon numerical scale.
 * The original Page IDs, tiers, costs and cooldowns remain stable. */
public final class CrossReverieAttackProfiles {
    private CrossReverieAttackProfiles() {}
    public enum Motion { GUIDED, ARROW, LIGHT_LANCE, DARK_LANCE, FIELD, WAVE, WHITE_DESCENT, FOCUSED_DESCENT, INFINITY_CHARGE, COMPRESSION, DARK_PRISON, RUNE_FIELD, STRAIGHT_BULLET, STONE_BARRAGE, LIGHTNING_RUSH, GROUND_WARD, ICE_SHARD, ICE_LOCK, MULTIPLEX, BOW_GATE, THRONE_DOMAIN }

    public record Profile(Motion motion, double range, double radius, double speed,
                          int delayTicks, int waveTicks, int targetBudget, boolean focused) {
        public int flightTicks() { return speed>0 ? (int)Math.ceil(range/speed)+1 : 0; }
        public boolean projectile(){return speed>0;}
        public int cueImpactTicks(){return Math.max(16, waveTicks+12);}
    }
    public static Profile of(Page page){
        if(page==null||page==Page.FLIGHT)return null;
        return switch(page){
            case DARK_ARC_SEEK -> new Profile(Motion.BOW_GATE,28,BOW_GATE_RADIUS,0,BOW_GATE_TICKS,0,BOW_GATE_MAX*3,false);
            case MULTIPLEX_MAGIC -> new Profile(Motion.MULTIPLEX,40,8.5,0,PORTAL_WAIT,0,12,false);
            case BLACK_WELL -> new Profile(Motion.FIELD,28,9,0,WELL_TICKS,0,24,false);
            case DARK_BULLET -> new Profile(Motion.STRAIGHT_BULLET,26,0,8,0,0,1,false);
            case HEAVENS_FALL -> new Profile(Motion.STONE_BARRAGE,24,0,8,2,0,1,false);
            case MATOI_IZUNA -> new Profile(Motion.LIGHTNING_RUSH,32,5,0,MATOI_FINAL_TICKS,0,4,true);
            case BLACK_HOLE_ARROW -> new Profile(Motion.ARROW,28,0,.85,ARROW_DELAY,0,1,false);
            case MAGIC_MINE -> new Profile(Motion.GROUND_WARD,20,3.5,0,90,0,8,false);
            case FREEZE_ZONE -> new Profile(Motion.ICE_SHARD,28,0,2.8,0,0,1,false);
            case ABSOLUTE_ZERO -> new Profile(Motion.ICE_LOCK,3,3,0,3,0,1,true);
            case CROSS_BLIZZARD -> new Profile(Motion.WAVE,16,16,0,BLIZZARD_BEAM,20,48,false);
            case LIGHTNING_BULLET -> new Profile(Motion.LIGHT_LANCE,32,0,8,0,0,1,false);
            case AERO_SHREDDER -> new Profile(Motion.FIELD,28,10,0,48,0,16,false);
            case FLARE_BURST -> new Profile(Motion.WAVE,28,7,0,FLARE_BEAM,8,48,false);
            case GRAVITY_ABYSS -> new Profile(Motion.MULTIPLEX,40,8,0,MULTIPLEX_END,0,12,true);
            case WHITE_NOVA -> new Profile(Motion.WHITE_DESCENT,64,64,0,64,24,128,false);
            case SHINING_LANCE -> new Profile(Motion.LIGHT_LANCE,28,0,3.2,0,0,1,true);
            case DARKNESS_LANCE -> new Profile(Motion.DARK_LANCE,28,0,2.6,0,0,1,true);
            case ANNIHILATION_SPHERE -> new Profile(Motion.FOCUSED_DESCENT,48,0,0,ANNIHILATION_DURATION,0,1,true);
            case INFINITY_DETONATION -> new Profile(Motion.INFINITY_CHARGE,28,16,0,18,24,48,false);
            case DARK_PRESS -> new Profile(Motion.COMPRESSION,28,1.6,0,18,0,1,true);
            case NARAKU -> new Profile(Motion.FIELD,28,12,0,72,0,64,false);
            case APOCALYPSE_ABYSS -> new Profile(Motion.RUNE_FIELD,40,10,0,APOCALYPSE_DURATION,0,24,true);
            case ABYSSAL_THRONE -> new Profile(Motion.THRONE_DOMAIN,48,48,0,THRONE_DURATION,0,96,false);
            default -> null;
        };
    }
    /** Abyssal Throne domain beats, in ticks after release. */
    public static final int THRONE_DURATION=200, THRONE_CLOSED=24, THRONE_SEAL=26, THRONE_SHADOW=34, THRONE_LOCK=56, THRONE_CHAINS=66, THRONE_SPACE=100, THRONE_VERDICT=176, THRONE_SHATTER=76;
    /** Capped true damage for bosses and unprotected players inside the domain. */
    public static double throneTrueDamage(double amount,double maxHealth,boolean player,double cap){
        if(!Double.isFinite(amount)||amount<=0||!Double.isFinite(maxHealth)||maxHealth<=0||!Double.isFinite(cap)||cap<=0)return 0;
        return Math.min(cap,Math.min(amount,maxHealth*(player?.25:.15)));
    }
    public static final int MATOI_HOLD_TICKS=35;
    public static final int LANCE_DARK_HOLD=40, LANCE_ANNIHILATION_HOLD=80;
    /** Shining Lance hold ladder: Shining Lance, Darkness Lance, Annihilation Sphere. */
    public static Page lanceForm(Page page,long held){
        if(page!=Page.SHINING_LANCE)return page;
        return held>=LANCE_ANNIHILATION_HOLD?Page.ANNIHILATION_SPHERE:held>=LANCE_DARK_HOLD?Page.DARKNESS_LANCE:Page.SHINING_LANCE;
    }
    public static double trueDamageShare(double amount,double maxHealth,boolean boss,boolean player,double cap){
        if(!Double.isFinite(amount)||amount<=0||!Double.isFinite(maxHealth)||maxHealth<=0||!Double.isFinite(cap)||cap<=0)return 0;
        double share=amount*(boss||player?.10:.20),limit=maxHealth*(boss?.05:player?.15:.25);
        return Math.max(0,Math.min(cap,Math.min(share,limit)));
    }
    public static Page chargedPage(Page page,long held){Page dark=darkForm(page,held);if(dark!=page)return dark;Page lance=lanceForm(page,held);if(lance!=page)return lance;return page==Page.LIGHTNING_BULLET&&held>=MATOI_HOLD_TICKS?Page.MATOI_IZUNA:page;}
    public static int maxHoldTicks(Page page){return page==Page.DARK_ARC_SEEK||page==Page.SHINING_LANCE?180:page.chargeTicks+100;}
    public static final int MATOI_WRAP_TICKS=14,MATOI_FINAL_TICKS=58;
    public static double matoiPulseFraction(int elapsed){return elapsed==MATOI_WRAP_TICKS?.35:elapsed==MATOI_FINAL_TICKS?.65:0;}
    public static final int MAGIC_MINE_ARM=8, MAGIC_MINE_MAX=6, SUPER_MINE_HOLD=35;
    public static final int SUPER_MINE_CANDIDATES=24, FREEZIA_SLOW_TICKS=80;
    public static final double SUPER_MINE_SPREAD=7.5;
    public static boolean superMine(long held){return held>=SUPER_MINE_HOLD;}
    public static int mineLimit(long held){return superMine(held)?MAGIC_MINE_MAX:1;}
    public record MineOffset(double x,double z){}
    /** Bounded random candidate field: center plus uniformly scattered ring-area samples.
     * Terrain, spacing and protection validation are performed only on the server. */
    public static java.util.List<MineOffset> mineOffsets(long held,long seed){
        var result=new java.util.ArrayList<MineOffset>();
        result.add(new MineOffset(0,0));
        if(superMine(held)){
            var random=new java.util.Random(seed);
            for(int i=0;i<SUPER_MINE_CANDIDATES;i++){
                double a=random.nextDouble()*Math.PI*2;
                double radius=Math.sqrt(2.8*2.8+random.nextDouble()*(SUPER_MINE_SPREAD*SUPER_MINE_SPREAD-2.8*2.8));
                result.add(new MineOffset(Math.cos(a)*radius,Math.sin(a)*radius));
            }
        }
        return java.util.List.copyOf(result);
    }
    public static final double MAGIC_MINE_TRIGGER=1.35;
    public static final int DARK_ARROW_HOLD=18,DARK_WELL_HOLD=40,DARK_GRAVITY_HOLD=65;
    public static final int MULTIPLEX_END=144,MULTIPLEX_BEAM=100,MULTIPLEX_WOUND_DELAY=40,MULTIPLEX_WOUND_INTERVAL=20,MULTIPLEX_WOUND_DURATION=100;
    public static final int FLARE_BEAM=12, FLARE_AFTERMATH=70;
    public static final int ARROW_DELAY=8, ABYSS_AFTERMATH=130, ABYSS_ARROW=20, ABYSS_REAR=34, ABYSS_COMET=68;
    public static final double SKY_VORTEX_HEIGHT=14, SKY_VORTEX_RADIUS=7;
    public static final int BOW_GATE_TICKS=100,BOW_GATE_MAX=6,WELL_TICKS=72;
    /** Solo Dark Arc Seek: if no projectile fed the gate, the sky vortex looses one seeking arc. */
    public static final int ARC_LAUNCH=20,ARC_FLIGHT=10,ARC_CUE=26;
    public static final float ARC_MARK=1.5f;
    public static final double BOW_GATE_RADIUS=2.8,BOW_FORWARD=0,BOW_VERTICAL=4,BOW_NORMAL_FORWARD=0,BOW_NORMAL_UP=-1;
    /** Standalone Dark Arc Seek: the same gate stood upright in front of the caster. */
    public static final double FORWARD_GATE_DISTANCE=4;
    public static final int FORWARD_GATE_COPIES=5;
    public static final float GATE_ARROW_COPY=.25f;
    /** Keeps the bottom of the whole visible disc 0.3 blocks above the ground. */
    public static double forwardGateY(double eyeY,double groundY){return Math.max(eyeY,groundY+BOW_GATE_RADIUS*1.25+.3);}
    public static boolean forwardGateCross(double ax,double ay,double az,double bx,double by,double bz,double gx,double gy,double gz,double nx,double nz){
        return gateCross(ax,ay,az,bx,by,bz,gx,gy,gz,nx,0,nz,BOW_GATE_RADIUS);
    }
    public static final double WELL_BEHIND=3.5,WELL_HIGH=3.5,COMBO_BEAM_RADIUS=2.6,COMBO_ORIGIN_ELEVATION=0,COMBO_WELL_ELEVATION=0;
    public static final int COMBO_ARROW_START=42,COMBO_ARROW_ARRIVE=68;
    /** Gravity Abyss: three sigils stand in front of him and burst one after the other. The first opens the arc above him, the second shoots the arrow up
     * into it, the third opens the Black Well before the target. Then the arrow comes out of the arc and dives into the well (from ABYSS_FILM on this is
     * the cutscene), the beam leaves the back of the well, and whoever is still alive gets the tendrils. */
    public static final int ABYSS_WELL=42, ABYSS_FILM=56, ABYSS_DIVE=64, ABYSS_SWALLOW=92;
    public enum ChainStage { GATE, ARROW, BLACK_WELL, DIVE, BEAM, PAUSE, EFFECT }
    public static final String BLACK_WELL_NAME="Black Well";
    public static final double ABYSS_VORTEX_SCALE=1.7;
    public static final int CHAIN_PAUSE=MULTIPLEX_BEAM+17, CHAIN_EFFECT=MULTIPLEX_BEAM+MULTIPLEX_WOUND_DELAY;
    public static int chainStart(ChainStage s){return switch(s){case GATE->0;case ARROW->ABYSS_ARROW;case BLACK_WELL->ABYSS_WELL;case DIVE->ABYSS_DIVE;case BEAM->MULTIPLEX_BEAM;case PAUSE->CHAIN_PAUSE;case EFFECT->CHAIN_EFFECT;};}
    public static ChainStage chainStage(double age){ChainStage at=ChainStage.GATE;for(ChainStage s:ChainStage.values())if(age>=chainStart(s))at=s;return at;}
    /** Eye height shared by the chain's gate and well anchors. */
    public static final double CHAIN_EYE=1.62, CHAIN_WELL_LIFT=.9, CHAIN_LAUNCH=3.2;
    /** Overhead gate of the chain, hovering above the caster and facing down. */
    public static double[] chainGate(double ax,double ay,double az,double tx,double tz){
        double dx=tx-ax,dz=tz-az,d=Math.hypot(dx,dz);double fx=d<1e-4?0:dx/d,fz=d<1e-4?1:dz/d;
        return new double[]{ax+fx*BOW_FORWARD,ay+CHAIN_EYE+BOW_VERTICAL,az+fz*BOW_FORWARD};
    }
    /** Well anchor of the chain, level with the target, matching the server beam origin. */
    public static double[] chainWell(double ax,double ay,double az,double tx,double ty,double tz){
        double dx=tx-ax,dz=tz-az,d=Math.hypot(dx,dz);
        if(d<1e-4)return new double[]{tx,ty,tz};
        double g=comboWellGap(d)/d;return new double[]{tx-dx*g,ty,tz-dz*g};
    }
    /** A follow-up Black Hole Arrow shot upward through the overhead gate. */
    public static boolean chainFeed(double ex,double ey,double ez,double lx,double ly,double lz,double gx,double gy,double gz,double nx,double ny,double nz){
        double l=Math.sqrt(lx*lx+ly*ly+lz*lz);if(!(l>1e-6))return false;
        lx/=l;ly/=l;lz/=l;
        if(lx*nx+ly*ny+lz*nz>-.3)return false;
        double reach=12;
        return gateCross(ex,ey,ez,ex+lx*reach,ey+ly*reach,ez+lz*reach,gx,gy,gz,-nx,-ny,-nz,BOW_GATE_RADIUS);
    }
    public static double comboWellGap(double distance){return Math.min(6,Math.max(0,distance)*.40);}
    public static double comboArrowOffset(double distance){return Math.min(3,Math.max(0,distance)*.25);}
    public static boolean wellPulse(int age){return age>=18&&age<=WELL_TICKS&&age%18==0;}
    public static int woundPulse(int age){return age>=0&&age<=MULTIPLEX_WOUND_DURATION&&age%MULTIPLEX_WOUND_INTERVAL==0?age/MULTIPLEX_WOUND_INTERVAL:-1;}
    /** Each stab of the tendrils, as a share of the spell's damage: once as void damage, and then the true part on top, which armor and resistance do not stop. */
    public static double woundFraction(int stage){return stage>=0&&stage<6?.06:0;}
    public static double woundTrueFraction(int stage){return stage>=0&&stage<6?.05:0;}
    public static double beamFraction(){return 1;}
    /** A shot rising from below through the downward-facing overhead gate. */
    public static boolean overheadCross(double ax,double ay,double az,double bx,double by,double bz,double gx,double gy,double gz){
        return by-ay>=.08&&gateCross(ax,ay,az,bx,by,bz,gx,gy,gz,0,1,0,BOW_GATE_RADIUS);
    }
    /** Pure directed segment/plane intersection; forward crossing only, finite, bounded disk. */
    public static boolean gateCross(double ax,double ay,double az,double bx,double by,double bz,double cx,double cy,double cz,double nx,double ny,double nz,double radius){
        double from=(ax-cx)*nx+(ay-cy)*ny+(az-cz)*nz,to=(bx-cx)*nx+(by-cy)*ny+(bz-cz)*nz;
        if(!Double.isFinite(from)||!Double.isFinite(to)||from>0||to<0||to-from<1e-6||radius<=0)return false;
        double u=-from/(to-from),x=ax+(bx-ax)*u-cx,y=ay+(by-ay)*u-cy,z=az+(bz-az)*u-cz,d=x*x+y*y+z*z;
        return Double.isFinite(d)&&d<=radius*radius;
    }
    public static Page darkForm(Page page,long held){
        if(page!=Page.DARK_ARC_SEEK)return page;
        return held>=DARK_GRAVITY_HOLD?Page.GRAVITY_ABYSS:held>=DARK_WELL_HOLD?Page.BLACK_WELL:held>=DARK_ARROW_HOLD?Page.BLACK_HOLE_ARROW:Page.DARK_ARC_SEEK;
    }
    /** Highest held stage the holder may release; locked upper stages fall back down the ladder. */
    public static Page unlockedForm(Page page,Page resolved,java.util.function.Predicate<Page> open){
        if(page==Page.SHINING_LANCE){
            if(resolved==Page.ANNIHILATION_SPHERE&&!open.test(resolved))resolved=Page.DARKNESS_LANCE;
            if(resolved==Page.DARKNESS_LANCE&&!open.test(resolved))resolved=Page.SHINING_LANCE;
        }else if(page==Page.DARK_ARC_SEEK){
            if(resolved==Page.GRAVITY_ABYSS&&!open.test(resolved))resolved=Page.BLACK_WELL;
            if(resolved==Page.BLACK_WELL&&!open.test(resolved))resolved=Page.BLACK_HOLE_ARROW;
            if(resolved==Page.BLACK_HOLE_ARROW&&!open.test(resolved))resolved=Page.DARK_ARC_SEEK;
        }
        return resolved;
    }
    /** Charge-cue marker for the highest unlocked held stage; 0 when the whole ladder is open. */
    public static int holdCap(Page page,java.util.function.Predicate<Page> open){
        if(page==Page.SHINING_LANCE){
            Page top=unlockedForm(page,Page.ANNIHILATION_SPHERE,open);
            return top==Page.ANNIHILATION_SPHERE?0:top==Page.DARKNESS_LANCE?2:1;
        }
        if(page==Page.DARK_ARC_SEEK){
            Page top=unlockedForm(page,Page.GRAVITY_ABYSS,open);
            return top==Page.GRAVITY_ABYSS?0:top==Page.BLACK_WELL?3:top==Page.BLACK_HOLE_ARROW?2:1;
        }
        return 0;
    }
    public static double cappedHold(Page page,double held,double cap){
        int c=(int)cap;
        if(c<=0)return held;
        if(page==Page.SHINING_LANCE)return Math.min(held,(c==1?LANCE_DARK_HOLD:LANCE_ANNIHILATION_HOLD)-1);
        if(page==Page.DARK_ARC_SEEK)return Math.min(held,(c==1?DARK_ARROW_HOLD:c==2?DARK_WELL_HOLD:DARK_GRAVITY_HOLD)-1);
        return held;
    }
    public static boolean darkFamily(Page p){return p==Page.DARK_ARC_SEEK||p==Page.BLACK_HOLE_ARROW||p==Page.BLACK_WELL||p==Page.GRAVITY_ABYSS||p==Page.MULTIPLEX_MAGIC;}
    /** Pages that run the full Gravity Abyss chain. */
    public static boolean abyssChain(Page p){return p==Page.GRAVITY_ABYSS||p==Page.MULTIPLEX_MAGIC;}
    /** Number of dark charges, and so stacked sigils, a dark cast carries. */
    public static int darkCharges(Page p){return p==null?0:switch(p){case DARK_ARC_SEEK->1;case BLACK_HOLE_ARROW->2;case BLACK_WELL->3;case GRAVITY_ABYSS,MULTIPLEX_MAGIC->4;default->0;};}
    /** The three sigils of the dark ladder stand one behind the other, each ring wide enough to be seen around the one before it. */
    public static double ladderSize(int n){return n<=1?.46:n==2?.95:1.66;}
    public static double ladderHeight(int n){return 2.1+.14*(Math.max(1,Math.min(3,n))-1);}
    public static int darkChargeStart(int charge){return switch(charge){case 1->0;case 2->DARK_ARROW_HOLD;case 3->DARK_WELL_HOLD;default->DARK_GRAVITY_HOLD;};}
    /** Multiplex Magic: a shot enters a portal and leaves its far side as one copy per nearby enemy. */
    public static final int MULTIPLEX_DEFAULT_COPIES=5, MULTIPLEX_MAX_COPIES=8, PORTAL_WAIT=120, PORTAL_FLIGHT=26, PORTAL_CLOSE=20, PORTAL_COPY_LIFE=100, PORTAL_ENTITY_CAP=24;
    /** Share of the magicule cost returned when a portal closes with nothing fed in. */
    public static final double PORTAL_REFUND=.5;
    public static int portalWait(int seconds){return 20*Math.max(1,Math.min(9,seconds));}
    /** How many copies may still be spawned under the live copy cap. */
    public static int portalRoom(int wanted,int live){return Math.max(0,Math.min(wanted,PORTAL_ENTITY_CAP-live));}
    public static final double MULTIPLEX_SEEK=16, PORTAL_RADIUS=2.2, PORTAL_DISTANCE=4;
    /** Lingering void: nine pulses of 1/15 every half second over 4.5 s, 60% in all. */
    public static final int VOID_INTERVAL=10, VOID_PULSES=9, VOID_DURATION=VOID_INTERVAL*VOID_PULSES;
    public static final double VOID_TOTAL=.6, VOID_PULSE=VOID_TOTAL/VOID_PULSES;
    public static boolean voidPulse(long age){return age>0&&age<=VOID_DURATION&&age%VOID_INTERVAL==0;}
    public static int multiplexCap(int configured){return Math.max(1,Math.min(MULTIPLEX_MAX_COPIES,configured));}
    /** The main target keeps full damage; every other copy deals half. */
    public static double multiplexShare(int copy){return copy==0?1:.5;}
    public record MultiplexCandidate<T>(T id,double distance){}
    /** Main target first, then the nearest other enemies within seek range, up to the cap. */
    public static <T> java.util.List<T> multiplexTargets(T main,java.util.List<MultiplexCandidate<T>> nearby,int cap){
        var out=new java.util.ArrayList<T>();
        if(main==null)return out;
        out.add(main);
        int limit=multiplexCap(cap);
        var sorted=new java.util.ArrayList<>(nearby);
        sorted.sort(java.util.Comparator.comparingDouble(MultiplexCandidate::distance));
        for(var c:sorted){
            if(out.size()>=limit)break;
            if(c.id()==null||!(c.distance()>=0)||c.distance()>MULTIPLEX_SEEK||out.contains(c.id()))continue;
            out.add(c.id());
        }
        return out;
    }
    /** Center of the upright Multiplex portal in front of the caster. */
    public static double[] multiplexPortal(double ax,double ay,double az,double tx,double tz){
        double dx=tx-ax,dz=tz-az,d=Math.hypot(dx,dz);double fx=d<1e-4?0:dx/d,fz=d<1e-4?1:dz/d;
        double reach=d<1e-4?PORTAL_DISTANCE:Math.min(PORTAL_DISTANCE,Math.max(1.5,d*.4));
        return new double[]{ax+fx*reach,ay+2.4,az+fz*reach};
    }
    /** A real projectile passing forward through the portal. */
    public static boolean portalCross(double ax,double ay,double az,double bx,double by,double bz,double px,double py,double pz,double nx,double nz){
        return gateCross(ax,ay,az,bx,by,bz,px,py,pz,nx,0,nz,PORTAL_RADIUS);
    }
    public static int multiplexPulse(int tick){return tick==MULTIPLEX_BEAM?0:-1;}
    public static double multiplexFraction(int pulse){return pulse==0?beamFraction():0;}
    public static final int FREEZIA_HOLD_TICKS=65;
    public static final int HARD_FREEZE_TICKS=120;
    public static final double CLOSE_FREEZE_RANGE=3;
    public static boolean mineArmed(int age){return age>=MAGIC_MINE_ARM&&age<of(Page.MAGIC_MINE).delayTicks();}
    public static boolean iceFamily(Page page){return page==Page.ABSOLUTE_ZERO||page==Page.FREEZE_ZONE;}
    public static Page iceForm(Page selected,long held,boolean close){
        if(!iceFamily(selected))return selected;
        return held>=FREEZIA_HOLD_TICKS||selected==Page.ABSOLUTE_ZERO||close?Page.ABSOLUTE_ZERO:Page.FREEZE_ZONE;
    }
    public static boolean closeFreeze(double eyeContactSquared){return Double.isFinite(eyeContactSquared)&&eyeContactSquared>=0&&eyeContactSquared<=CLOSE_FREEZE_RANGE*CLOSE_FREEZE_RANGE;}
    /** Below/equal EP holds longer; high-EP enemies rapidly shed the small crystal.
     * Unknown/zero native EP is not treated as a defenseless enemy. */
    public static int smallFreezeTicks(double casterEp,double victimEp){
        if(!Double.isFinite(casterEp)||!Double.isFinite(victimEp)||casterEp<=0||victimEp<=0)return 24;
        return (int)Math.round(Math.max(12,Math.min(60,32*Math.sqrt(casterEp/victimEp))));
    }
    public static boolean hardFreeze(Page page,Profile profile){return page==Page.CROSS_BLIZZARD||page==Page.ABSOLUTE_ZERO&&profile!=null&&profile.radius()<FREEZIA_RADIUS;}
    public static boolean lethalFreeze(Page page,Profile profile,double draw){return hardFreeze(page,profile)&&CrossReverieRules.winsRoll(.25,draw);}
    /** A lethal roll still uses ordinary hurt with all native mitigation/caps and death handling. */
    public static double freezeDamage(double ordinary,double health,double absorption,boolean lethal){
        if(!lethal||!Double.isFinite(health)||!Double.isFinite(absorption)||health<=0||absorption<0)return ordinary;
        return Math.max(ordinary,Math.min(Float.MAX_VALUE/4d,2*(health+absorption)+1));
    }
    public static boolean blizzardCone(double dx,double dz,double fx,double fz){
        double length=Math.hypot(dx,dz), facing=Math.hypot(fx,fz);
        return Double.isFinite(length)&&Double.isFinite(facing)&&facing>1e-5&&(length<.25||(dx*fx+dz*fz)/(length*facing)>=.70710678118);
    }
    public static final double FREEZIA_RADIUS=16;
    private static final Profile FREEZIA=new Profile(Motion.WAVE,8,FREEZIA_RADIUS,0,18,32,64,false);
    public static boolean freezia(Page page,long held){return iceFamily(page)&&held>=FREEZIA_HOLD_TICKS;}
    public static final int DARK_PRESS_GREATER_HOLD=55;
    public static final double NARAKU_RADIUS=12,NARAKU_EXECUTION_CORE=3.5;
    /** The final is a native void hurt attempt, not setHealth(0), discard or cap bypass. */
    public static double narakuFinalDamage(double normal,double health,double absorption){
        if(!Double.isFinite(normal)||normal<=0||!Double.isFinite(health)||health<=0||!Double.isFinite(absorption)||absorption<0)return 0;
        double lethal=(health+absorption+1)*1.25;
        return Double.isFinite(lethal)?Math.min(Float.MAX_VALUE,Math.max(normal,lethal)):0;
    }
    private static final Profile GREATER_PRESS=new Profile(Motion.COMPRESSION,28,3,0,30,0,1,true);
        public static Profile forCast(Page page,long held){
        page=chargedPage(page,held);
        if(freezia(page,held))return FREEZIA;
        if(page==Page.DARK_PRESS&&held>=DARK_PRESS_GREATER_HOLD)return GREATER_PRESS;
        return of(page);
    }
    public static double castCost(Page page,long held,double maxMagicules){
        page=chargedPage(page,held);
        double base=CrossReverieRules.magiculeCost(freezia(page,held)?Page.ABSOLUTE_ZERO:page,maxMagicules);
        return page==Page.MAGIC_MINE&&superMine(held)?base*2.0:freezia(page,held)?base*1.6:page==Page.DARK_PRESS&&held>=DARK_PRESS_GREATER_HOLD?base*1.5:base;
    }
    /** Hand-height launch, low floating approach and slow final drop. Shared pure path
     * for the rendered star, the camera and the release sound. No effect before impact. */
    public static double[] whiteNovaPath(double age,double duration,double sx,double sy,double sz,double tx,double ty,double tz){
        double f=!Double.isFinite(age)||!Double.isFinite(duration)||duration<=0?0:Math.max(0,Math.min(1,age/(duration*.85)));
        double hover=Math.max(ty+2.4,sy+.6);
        if(f<=.55){
            double q=f/.55,blend=q*q*(3-2*q);
            return new double[]{sx+(tx-sx)*blend,sy+(hover-sy)*blend+.35*Math.sin(Math.PI*q),sz+(tz-sz)*blend};
        }
        double q=(f-.55)/.45,blend=q*q*(3-2*q);
        return new double[]{tx,hover+(ty+.12-hover)*blend,tz};
    }
    public static double whiteNovaAltitude(double age,double duration){
        return whiteNovaPath(age,duration,0,1.4,0,0,0,0)[1];
    }
    public static double waveRadius(Page page,int elapsed){
        return waveRadius(page,of(page),elapsed);
    }
    public static double waveRadius(Page page,Profile profile,int elapsed){
        if(profile==null||profile.waveTicks()==0||elapsed<=0)return 0;
        // Infinity has three discrete, expanding detonations. The damage ledger still permits
        // only one native damage attempt per eligible target for the whole cast.
        if(page==Page.INFINITY_DETONATION){
            int stage=elapsed<=8?1:elapsed<=16?2:3;
            return profile.radius()*stage/3.0;
        }
        return profile.radius()*Math.min(1,elapsed/(double)profile.waveTicks());
    }
    public static boolean wavePulse(Page page,int elapsed){
        return wavePulse(page,of(page),elapsed);
    }
    public static boolean wavePulse(Page page,Profile profile,int elapsed){
        if(profile==null||elapsed<1||elapsed>profile.waveTicks())return false;
        if(page==Page.INFINITY_DETONATION)return elapsed==1||elapsed==9||elapsed==17||elapsed==24;
        return elapsed%4==0||elapsed==profile.waveTicks();
    }
    /** Apocalypse Abyss beats on the descent clock: anchors, lit orbs, pillars, ground seal,
     * the caster's shout, the locked cage, then water, fire, wind and lightning before detonation. */
    /** Annihilation Sphere beats: clash, beam, pierce, seal flash, engulfing sphere. */
    /** Cross Blizzard: instant seal, beam, then the dome and frozen field. */
    public static final int BLIZZARD_BEAM=14, BLIZZARD_FIRE=3, BLIZZARD_FIELD=100, BLIZZARD_DOME=26;
    public static final int ANNIHILATION_DURATION=80, ANNIHILATION_CLASH=8, ANNIHILATION_BEAM=12, ANNIHILATION_PIERCE=20, ANNIHILATION_SEAL=30, ANNIHILATION_SPHERE_AT=42;
    public static final int APOCALYPSE_DURATION=160, APOCALYPSE_ANCHORS=13, APOCALYPSE_IMPACT=80;
    public static final int APOCALYPSE_LIGHT=16, APOCALYPSE_PILLARS=28, APOCALYPSE_GROUND=40, APOCALYPSE_SHOUT=52, APOCALYPSE_CAGE=68, APOCALYPSE_BARRIER=118;
    public static final double APOCALYPSE_HEIGHT=14;
    public static final int APOCALYPSE_PULSE_0=88, APOCALYPSE_PULSE_1=104, APOCALYPSE_PULSE_2=120, APOCALYPSE_PULSE_3=136;
    public static int apocalypsePulse(int tick){return switch(tick){case APOCALYPSE_PULSE_0->0;case APOCALYPSE_PULSE_1->1;case APOCALYPSE_PULSE_2->2;case APOCALYPSE_PULSE_3->3;case APOCALYPSE_DURATION->4;default->-1;};}
    public static double apocalypseFraction(int phase){return phase>=0&&phase<4?.13:phase==4?.48:0;}
    public static int apocalypsePulseTick(int phase){return switch(phase){case 0->APOCALYPSE_PULSE_0;case 1->APOCALYPSE_PULSE_1;case 2->APOCALYPSE_PULSE_2;case 3->APOCALYPSE_PULSE_3;case 4->APOCALYPSE_DURATION;default->-1;};}
    /** Four distinct cardinal rune markers, staggered across the pre-impact window. */
    public static int runeMarkers(int elapsed){
        return Math.max(0,Math.min(4,elapsed/8));
    }
    public static double falloff(double distance,double radius){
        if(!Double.isFinite(distance)||!Double.isFinite(radius)||radius<=0||distance<0||distance>radius)return 0;
        return 1-.45*distance/radius;
    }
}
