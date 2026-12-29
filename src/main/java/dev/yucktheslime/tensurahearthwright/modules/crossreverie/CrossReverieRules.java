package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import java.util.Locale;

/** Source-only policy. All numbers are provisional playtest defaults, not claims of canon damage. */
public final class CrossReverieRules {
    private CrossReverieRules() {}
    public static final String FRAUD_ID="tensura_hearthwright:totally_not_a_fraud";
    public static final String FACADE_ID="tensura_hearthwright:sovereigns_facade";
    public static final String DEMON_LORD_ID="tensura_hearthwright:demon_lord_from_another_world";
    public enum Origin {
        HUMAN("tensura:human"), LESSER_DAEMON("tensura:lesser_daemon");
        public final String raceId;
        Origin(String id){raceId=id;}
        public static Origin fromRace(String id) {
            for (Origin o:values()) if(o.raceId.equals(id)) return o;
            return null;
        }
    }
    public enum Route { UNCHOSEN, INSTANT, EARNED }
    public enum Relic {
        DEMON_LORD_RING(1), ABYSSAL_SINGULARITY_HORN(1), ASTROLABE_GEAR_CIRCLET(2),
        OBSIDIAN_STAR_SIGIL_CREST(3), PRISMATIC_RUNE_BAND(4), STAFF_OF_CROSS_REVERIE(5);
        public final int tier;
        Relic(int tier){this.tier=tier;}
    }
    /** Named common roster from the design's anime audit, not a verified exhaustive list. Magic Reflection
     * is ring equipment, not a spell page. The additional two slots intentionally have no spell IDs. */
    public enum Page {
        FLIGHT(1, false, .04, 4, 4,0),
        DARK_ARC_SEEK(1,false,.06,0,8,.15), // tap: higher forms resolved server-side
        BLACK_HOLE_ARROW(1,false,.12,18,15,.3),
        ABSOLUTE_ZERO(2,false,.15,25,20,.45),
        FLARE_BURST(2,false,.15,25,20,.45),
        GRAVITY_ABYSS(3,false,.20,35,30,.6),
        WHITE_NOVA(3,true,.60,60,180,2.25),
        SHINING_LANCE(3,false,.20,10,30,.55),
        DARKNESS_LANCE(4,false,.20,30,30,.55),
        ANNIHILATION_SPHERE(5,true,.55,70,120,3.25),
        INFINITY_DETONATION(5,true,.60,90,150,1.25),
        // Append only: network Page ordinals and native mode indices are persisted.
        DARK_PRESS(2,false,.16,26,24,.65),
        NARAKU(4,false,.28,42,45,1.05),
        APOCALYPSE_ABYSS(5,true,.65,90,180,4.5),
        DARK_BULLET(1,false,.003,0,0,.035), // appended; ordinary, repeated native projectile
        HEAVENS_FALL(2,false,.008,0,0,.075), // rapid summoned stone
        MATOI_IZUNA(4,false,.27,30,40,1.25), // focused lightning with bounded arc splash
        MAGIC_MINE(2,false,.09,10,12,.28),
        FREEZE_ZONE(2,false,.075,14,14,.32),
        CROSS_BLIZZARD(3,false,.24,2,32,.65),
        LIGHTNING_BULLET(4,false,.02,0,20,.85),
        AERO_SHREDDER(5,false,.30,35,45,1.1),
        MULTIPLEX_MAGIC(4,false,.36,80,50,2.8), // fourth held Gravity Abyss boss-buster
        ABYSSAL_THRONE(5,true,.80,72,600,6.0); // World Buster domain, cast only from Demon Lord from Another World
        public final int tier,chargeTicks,cooldownSeconds;
        public final boolean grand;
        public final double magiculeFraction,damageFactor;
        Page(int tier,boolean grand,double fraction,int ticks,int seconds,double factor) {
            this.tier=tier;this.grand=grand;magiculeFraction=fraction;chargeTicks=ticks;cooldownSeconds=seconds;damageFactor=factor;
        }
        public String id(){return name().toLowerCase(Locale.ROOT);}
        public boolean rapid(){return this==DARK_BULLET||this==HEAVENS_FALL;}
        public long cooldownTicks(){return (this==DARK_BULLET||this==LIGHTNING_BULLET)?5:this==HEAVENS_FALL?7:20L*cooldownSeconds;}
    }
    public enum UltimateCategory { ORDINARY, BIOME_BUSTER, BOSS_BUSTER, WORLD_BUSTER }
    /** Scale tier for presentation. Unlock {@link Page#tier} stays progression.
     * Ordinary combat, including Dark Bullet and Lightning Bullet, remains untiered. */
    public static UltimateCategory category(Page page) {
        if(page==null)return UltimateCategory.ORDINARY;
        return switch(page){
            case WHITE_NOVA -> UltimateCategory.BIOME_BUSTER;
            case ABYSSAL_THRONE -> UltimateCategory.WORLD_BUSTER;
            case ANNIHILATION_SPHERE, MULTIPLEX_MAGIC, APOCALYPSE_ABYSS -> UltimateCategory.BOSS_BUSTER;
            default -> UltimateCategory.ORDINARY;
        };
    }
    public static boolean buster(Page page){return category(page)!=UltimateCategory.ORDINARY;}
    /** INSTANT keeps White Nova as its only buster; Boss and World Busters are EARNED-only. */
    public static boolean routeAllows(Route route,Page page){
        if(route==null||page==null||route==Route.UNCHOSEN)return false;
        if(route==Route.EARNED)return true;
        UltimateCategory c=category(page);
        return c!=UltimateCategory.BOSS_BUSTER&&c!=UltimateCategory.WORLD_BUSTER;
    }
    public static String scaleLabel(Page page){
        return switch(category(page)){
            case BOSS_BUSTER -> "Boss Buster";
            case BIOME_BUSTER -> "Biome Buster";
            case WORLD_BUSTER -> "World Buster";
            default -> "Ordinary";
        };
    }
    public enum EarlyMove { FALSE_PRESENCE, PANIC_BLUFF, NERVOUS_SIDESTEP, MUMBLED_INCANTATION, DESPERATE_WARD }
    /** Reserved until exact manga appearance and character own-use are verified. Never castable yet. */
    public enum MangaSlot { LATER_MANGA_ONE, LATER_MANGA_TWO }
    public static final int MAX_TIER=5;
    private static final double[] EP={100_000,250_000,500_000,1_000_000,2_000_000};
    private static final int[] BOSSES={1,2,3,5,7}, SITES={1,2,3,4,5};
    /** Proposed early threshold needs actual gameplay balance. No route-choice via unverified PvP/civilian damage. */
    public static final double FACADE_EP=50_000;
    public static final int FACADE_CASTS=3, FACADE_SURVIVALS=1;
    public static final int MAX_PROOF_CASTS=2_048, MAX_PROOF_RECORDS=2_048;
    public static boolean finiteNonnegative(double ep){return Double.isFinite(ep)&&ep>=0;}
    /** The special Daemon adapter may draw only after verified native physical-body and spawn proof. */
    public static boolean nativeStartReady(Origin origin,boolean verifiedDaemonPhysicalOverworld) {
        return origin==Origin.HUMAN || origin==Origin.LESSER_DAEMON && verifiedDaemonPhysicalOverworld;
    }
    /** Native Tensura dimensions where a spiritual-form entity stays visible (SkillUtils.inSpiritualWorld). */
    public static boolean spiritualWorld(String dimensionId){
        return "tensura:hell".equals(dimensionId)||"tensura:labyrinth".equals(dimensionId)||"tensura:boss_area".equals(dimensionId);
    }
    /** Read-only proof for a Lesser Daemon: physically embodied (native spiritual form off, so Tensura
     * draws the body instead of hiding it) and standing in the Overworld. Unknown native state fails closed. */
    public static boolean verifiedDaemonPhysicalOverworld(Origin origin,boolean overworld,Boolean spiritualForm){
        return origin==Origin.LESSER_DAEMON&&overworld&&spiritualForm!=null&&!spiritualForm;
    }
    /** A Lesser Daemon whose genuine first start finished outside the Overworld (Hell start) or whose
     * native body state cannot be read yet keeps its single roll for later instead of burning it. */
    public static boolean deferDaemonStart(Origin origin,boolean daemonPathEnabled,boolean overworld,Boolean spiritualForm){
        return origin==Origin.LESSER_DAEMON&&daemonPathEnabled&&(!overworld||spiritualForm==null);
    }
    /** Only the Lesser Daemon holder gets a stable physical body; ordinary Daemons keep native rules. */
    public static boolean daemonOwnerNeedsBody(Origin origin,boolean daemonPathEnabled,boolean spiritualWorld,Boolean spiritualForm){
        return origin==Origin.LESSER_DAEMON&&daemonPathEnabled&&!spiritualWorld&&Boolean.TRUE.equals(spiritualForm);
    }
    public static boolean canClaim(Origin origin,boolean overworld,boolean genuineFirstStart,boolean creative,boolean spectator){
        return origin!=null&&overworld&&genuineFirstStart&&!creative&&!spectator;
    }
    public static boolean winsRoll(double chance,double draw) {
        return Double.isFinite(chance)&&chance>0&&chance<=1 && Double.isFinite(draw)&&draw>=0&&draw<1 && draw<chance;
    }
    public static boolean unlockFacade(double bareEp,int casts,int survivals){
        return finiteNonnegative(bareEp)&&bareEp>=FACADE_EP&&casts>=FACADE_CASTS&&survivals>=FACADE_SURVIVALS;
    }
    public static int earnedTier(double bareEp,int bosses,int sites) {
        if(!finiteNonnegative(bareEp)||bosses<0||sites<0)return 0;
        int tier=0;
        for(int i=0;i<MAX_TIER;i++){
            if(bareEp<EP[i]||bosses<BOSSES[i]||sites<SITES[i])break;
            tier=i+1;
        }
        return tier;
    }
    public static double requiredEp(int tier){return EP[checkedIndex(tier)];}
    public static int requiredBosses(int tier){return BOSSES[checkedIndex(tier)];}
    public static int requiredSites(int tier){return SITES[checkedIndex(tier)];}
    private static int checkedIndex(int tier){if(tier<1||tier>MAX_TIER)throw new IllegalArgumentException("tier");return tier-1;}
    public static double damage(Page page,Route route,int tier,double bareEp) {
        if(page==null||route==null||route==Route.UNCHOSEN||tier<page.tier||tier>MAX_TIER
            ||!finiteNonnegative(bareEp)||bareEp==0)return 0;
        // EP-only curve, no equipped or consumed mana to create accessory feedback. Finite saturation
        // at 100 million for extreme data corruption or balancing beyond target test range.
        double basis=200+4*Math.sqrt(Math.min(bareEp,100_000_000));
        return basis*page.damageFactor*(route==Route.EARNED&&tier==MAX_TIER?1.25:1);
    }
    public static double magiculeCost(Page page,double nativeMaxMagicules){
        if(page==null||!finiteNonnegative(nativeMaxMagicules)||nativeMaxMagicules<=0)return Double.NaN;
        double cost=page.magiculeFraction*nativeMaxMagicules;
        return Double.isFinite(cost)&&cost>0?cost:Double.NaN;
    }
}
