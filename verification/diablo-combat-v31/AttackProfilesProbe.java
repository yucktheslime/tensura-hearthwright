package dev.yucktheslime.tensurahearthwright.modules.crossreverie;

import java.util.*;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieRules.*;
import static dev.yucktheslime.tensurahearthwright.modules.crossreverie.CrossReverieAttackProfiles.*;

public final class AttackProfilesProbe {
    static int assertions;
    static void check(boolean c,String message){assertions++;if(!c)throw new AssertionError(message);}
    public static void main(String[] args){
        check(of(null)==null&&of(Page.FLIGHT)==null,"No redundant flight entitlement");
        Set<Profile> profiles=new HashSet<>();
        int count=0;
        for(Page p:Page.values()){
            Profile profile=of(p);
            if(profile==null)continue;
            count++;
            check(profiles.add(profile),"Unique choreography "+p);
            check(profile.range()>0&&profile.range()<=64&&profile.radius()>=0&&profile.radius()<=64,"bounded spatial work");
            check(profile.targetBudget()>0&&profile.targetBudget()<=128,"per-cast victim budget");
            check(profile.flightTicks()+profile.delayTicks()+profile.waveTicks()<=(abyssChain(p)?MULTIPLEX_END:p==Page.APOCALYPSE_ABYSS?APOCALYPSE_DURATION:p==Page.ABYSSAL_THRONE?THRONE_DURATION:100),"bounded active ticks");
            check(profile.cueImpactTicks()>=16&&profile.cueImpactTicks()<=200,"valid unchanged packet bounds");
            check(!profile.projectile()||profile.focused()||p.rapid()||p==Page.FREEZE_ZONE||p==Page.LIGHTNING_BULLET||p==Page.BLACK_HOLE_ARROW,"projectiles have native target authority");
            check(!profile.projectile()||profile.speed()<=8,"bounded segment speed");
            check(profile.waveTicks()<=0||wavePulse(p,profile.waveTicks()),"last wave reaches max radius");
            double old=0;
            for(int t=1;t<=100;t++){
                double r=waveRadius(p,t);
                check(Double.isFinite(r)&&r>=old&&r<=profile.radius()+1e-9,"monotone bounded wave");
                old=r;
            }
            if(profile.waveTicks()>0)check(Math.abs(old-profile.radius())<1e-9,"reaches full radius");
        }
        check(count==24,"Twenty-four native combat pages");
        check(Page.ABYSSAL_THRONE.ordinal()==23&&Page.MULTIPLEX_MAGIC.ordinal()==22&&Page.BLACK_WELL.ordinal()==24,"append-only Abyssal Throne and Black Well");
        check(Page.LIGHTNING_BULLET.ordinal()==20&&Page.AERO_SHREDDER.ordinal()==21,"append-only light and wind");
        check(chargedPage(Page.LIGHTNING_BULLET,34)==Page.LIGHTNING_BULLET&&chargedPage(Page.LIGHTNING_BULLET,35)==Page.MATOI_IZUNA,"held lightning upgrade");
        var lightningCd=new CrossReverieCooldowns();check(!Page.LIGHTNING_BULLET.rapid()&&Page.LIGHTNING_BULLET.cooldownTicks()==5&&lightningCd.commit(Page.LIGHTNING_BULLET,100)&&!lightningCd.ready(Page.MATOI_IZUNA,104)&&!lightningCd.commit(Page.LIGHTNING_BULLET,104)&&lightningCd.commit(Page.LIGHTNING_BULLET,105)&&lightningCd.commit(Page.MATOI_IZUNA,110)&&!lightningCd.ready(Page.LIGHTNING_BULLET,909)&&lightningCd.ready(Page.LIGHTNING_BULLET,910),"rapid tap cadence, shared charged cooldown");
        check(Page.MAGIC_MINE.ordinal()==17&&Page.FREEZE_ZONE.ordinal()==18&&Page.CROSS_BLIZZARD.ordinal()==19,"append-only ice and mine identifiers");
        check(iceForm(Page.FREEZE_ZONE,18,true)==Page.ABSOLUTE_ZERO&&iceForm(Page.FREEZE_ZONE,18,false)==Page.FREEZE_ZONE&&iceForm(Page.FREEZE_ZONE,65,false)==Page.ABSOLUTE_ZERO,"situational ice selection");
        check(smallFreezeTicks(1,100)==12&&smallFreezeTicks(100,1)==60&&smallFreezeTicks(Double.NaN,1)==24,"EP-scaled short freeze bounds");
        check(lethalFreeze(Page.ABSOLUTE_ZERO,of(Page.ABSOLUTE_ZERO),.24999)&&!lethalFreeze(Page.ABSOLUTE_ZERO,of(Page.ABSOLUTE_ZERO),.25),"Absolute Zero single 25% boundary");
        check(lethalFreeze(Page.CROSS_BLIZZARD,of(Page.CROSS_BLIZZARD),.24999)&&!lethalFreeze(Page.FREEZE_ZONE,of(Page.FREEZE_ZONE),0)&&!lethalFreeze(Page.ABSOLUTE_ZERO,forCast(Page.ABSOLUTE_ZERO,65),0),"only hard ice lethal");
        check(blizzardCone(3,5,0,1)&&!blizzardCone(5,3,0,1)&&!blizzardCone(0,-5,0,1),"forward blizzard cone");
        check(!mineArmed(7)&&mineArmed(8)&&!mineArmed(90),"bounded mine arm window");
        check(mineLimit(SUPER_MINE_HOLD-1)==1&&mineLimit(SUPER_MINE_HOLD)==MAGIC_MINE_MAX,"tap single, hold multiple");
        check(mineOffsets(0,123).size()==1&&mineOffsets(0,987).equals(mineOffsets(0,123)),"tap is precisely the aimed position");
        var scatter=mineOffsets(SUPER_MINE_HOLD,123);
        check(scatter.size()==1+SUPER_MINE_CANDIDATES&&!scatter.equals(mineOffsets(SUPER_MINE_HOLD,456)),"bounded seed-specific scatter");
        for(int i=1;i<scatter.size();i++){
            double r=Math.hypot(scatter.get(i).x(),scatter.get(i).z());
            check(r>=2.8-1e-9&&r<=SUPER_MINE_SPREAD+1e-9,"scatter radius");
        }
        check(castCost(Page.MAGIC_MINE,SUPER_MINE_HOLD,1000)==2*castCost(Page.MAGIC_MINE,SUPER_MINE_HOLD-1,1000),"one held upgrade debit");
        check(FREEZIA_SLOW_TICKS==80,"Freezia aura duration matched to native slow");
        var lightning=of(Page.MATOI_IZUNA);
        check(Page.MATOI_IZUNA.ordinal()==16&&lightning.focused()&&lightning.motion()==Motion.LIGHTNING_RUSH&&lightning.targetBudget()==4&&lightning.delayTicks()==MATOI_FINAL_TICKS,"Lightning focused strike, bounded splash");
        double matoiTotal=0;int matoiCount=0;for(int i=0;i<=MATOI_FINAL_TICKS+3;i++){double vv=matoiPulseFraction(i);matoiTotal+=vv;if(vv>0)matoiCount++;}check(matoiCount==2&&Math.abs(matoiTotal-1)<1e-9&&MATOI_FINAL_TICKS-MATOI_WRAP_TICKS>=21,"Two separated native lightning pulses retain total damage");
        var stone=of(Page.HEAVENS_FALL);
        check(Page.HEAVENS_FALL.ordinal()==15&&Page.HEAVENS_FALL.rapid()&&Page.HEAVENS_FALL.cooldownTicks()==7&&stone.delayTicks()==2&&stone.targetBudget()==1,"Bounded rising stone volley appended");
        check(Page.DARK_BULLET.ordinal()==14&&Page.DARK_BULLET.cooldownTicks()==5&&Page.DARK_BULLET.chargeTicks==0,"Append rapid basic page with native tick cadence");
        var bullet=of(Page.DARK_BULLET);
        check(!bullet.focused()&&bullet.projectile()&&bullet.flightTicks()<=5&&bullet.targetBudget()==1,"Straight unrestricted aim, bounded projectile");
        var cooldown=new CrossReverieCooldowns();
        check(cooldown.commit(Page.DARK_BULLET,100)&&!cooldown.commit(Page.DARK_BULLET,100)&&!cooldown.commit(Page.DARK_BULLET,104)&&cooldown.commit(Page.DARK_BULLET,105),"Persistent five-tick cadence");
        var restored=new CrossReverieCooldowns(cooldown.snapshot());check(!restored.ready(Page.DARK_BULLET,109)&&restored.ready(Page.DARK_BULLET,110),"Saved rapid cadence restored");
        check(Page.INFINITY_DETONATION.ordinal()==10&&Page.DARK_PRESS.ordinal()==11&&Page.NARAKU.ordinal()==12&&Page.APOCALYPSE_ABYSS.ordinal()==13,"append-only native mode and packet identifiers");
        check(of(Page.DARK_PRESS).motion()==Motion.COMPRESSION&&of(Page.DARK_PRESS).targetBudget()==1,"focused compression");
        check(of(Page.NARAKU).motion()==Motion.FIELD&&of(Page.NARAKU).targetBudget()==64,"sustained bounded Naraku field");
        check(narakuFinalDamage(20,100,30)>130&&narakuFinalDamage(500,100,30)==500&&narakuFinalDamage(20,Double.NaN,30)==0,"Naraku native final calibrates current health and absorption, finite only");
        check(forCast(Page.DARK_PRESS,26).radius()==1.6&&forCast(Page.DARK_PRESS,55).radius()==3&&forCast(Page.DARK_PRESS,95).radius()==3&&of(Page.NARAKU).radius()==12,"two Dark Press holds; separately cast Naraku");
        check(forCast(Page.ABSOLUTE_ZERO,25).radius()==3&&forCast(Page.ABSOLUTE_ZERO,65).radius()==16,"short ice vs Freezia");
        check(of(Page.APOCALYPSE_ABYSS).motion()==Motion.RUNE_FIELD&&of(Page.APOCALYPSE_ABYSS).targetBudget()==24&&of(Page.APOCALYPSE_ABYSS).range()==40&&of(Page.APOCALYPSE_ABYSS).radius()==10&&category(Page.APOCALYPSE_ABYSS)==UltimateCategory.BOSS_BUSTER,"bounded boss-buster domain");
        int apocCount=0,last=-1;double total=0;
        for(int t=0;t<=APOCALYPSE_DURATION+10;t++){int stage=apocalypsePulse(t);if(stage<0)continue;
            check(stage==apocCount&&t==apocalypsePulseTick(stage)&&t-last>=14,"ordered native elemental pulse timing");
            total+=apocalypseFraction(stage);apocCount++;last=t;
        }
        check(apocCount==5&&last==APOCALYPSE_DURATION&&Math.abs(total-1)<1e-9,"four elemental hits and a final, conserved per-target damage");
        for(int t=-5;t<=100;t++)check(runeMarkers(t)>=0&&runeMarkers(t)<=4,"bounded rune marker count");
        check(runeMarkers(7)==0&&runeMarkers(8)==1&&runeMarkers(16)==2&&runeMarkers(24)==3&&runeMarkers(32)==4,"staggered markers");
        check(of(Page.DARK_ARC_SEEK).motion()==Motion.BOW_GATE&&!of(Page.DARK_ARC_SEEK).projectile()&&of(Page.DARK_ARC_SEEK).delayTicks()==100,"bow gate never auto-projectiles");
        check(gateCross(-1,0,0,2,0,0,0,0,0,1,0,0,3)&&!gateCross(2,0,0,-1,0,0,0,0,0,1,0,0,3)&&!gateCross(-1,4,0,2,4,0,0,0,0,1,0,0,3)&&!gateCross(-1,0,0,-.5,0,0,0,0,0,1,0,0,3)&&!gateCross(Double.NaN,0,0,2,0,0,0,0,0,1,0,0,3),"finite forward gate crossing disk, no reverse/outside/noncrossing");
        check(Page.MULTIPLEX_MAGIC.ordinal()==22&&of(Page.MULTIPLEX_MAGIC).motion()==Motion.MULTIPLEX&&of(Page.MULTIPLEX_MAGIC).targetBudget()==12,"appended bounded combo");
        check(darkForm(Page.DARK_ARC_SEEK,0)==Page.DARK_ARC_SEEK&&darkForm(Page.DARK_ARC_SEEK,17)==Page.DARK_ARC_SEEK&&darkForm(Page.DARK_ARC_SEEK,18)==Page.BLACK_HOLE_ARROW&&darkForm(Page.DARK_ARC_SEEK,39)==Page.BLACK_HOLE_ARROW&&darkForm(Page.DARK_ARC_SEEK,40)==Page.BLACK_WELL&&darkForm(Page.DARK_ARC_SEEK,64)==Page.BLACK_WELL&&darkForm(Page.DARK_ARC_SEEK,65)==Page.GRAVITY_ABYSS,"four exclusive dark charge boundaries");
        check(chargedPage(Page.DARK_ARC_SEEK,80)==Page.GRAVITY_ABYSS&&forCast(Page.DARK_ARC_SEEK,80).motion()==Motion.MULTIPLEX&&Math.abs(castCost(Page.DARK_ARC_SEEK,80,100)-CrossReverieRules.magiculeCost(Page.GRAVITY_ABYSS,100))<1e-9,"actual held combo resolution/cost");
        var darkCooldown=new CrossReverieCooldowns();
        check(darkCooldown.commit(Page.MULTIPLEX_MAGIC,100)&&!darkCooldown.ready(Page.DARK_ARC_SEEK,101)&&!darkCooldown.ready(Page.BLACK_HOLE_ARROW,101)&&!darkCooldown.ready(Page.GRAVITY_ABYSS,101)&&darkCooldown.ready(Page.DARK_ARC_SEEK,1100),"persisted family deadline forbids legacy bypass");
        double comboTotal=beamFraction();int phases=0;for(int tick=0;tick<=MULTIPLEX_WOUND_DURATION+1;tick++){int stage=woundPulse(tick);if(stage>=0){check(stage==phases++,"delayed wound pulse order");comboTotal+=woundFraction(stage)+woundTrueFraction(stage);}}
        check(multiplexPulse(MULTIPLEX_BEAM-1)==-1&&multiplexPulse(MULTIPLEX_BEAM)==0&&multiplexPulse(MULTIPLEX_BEAM+1)==-1&&phases==6&&Math.abs(comboTotal-1.66)<1e-9,"one full beam, then six stabs of void and true damage");
        check(of(Page.BLACK_HOLE_ARROW).motion()==Motion.ARROW&&of(Page.BLACK_HOLE_ARROW).delayTicks()==ARROW_DELAY&&of(Page.BLACK_HOLE_ARROW).speed()==.85&&of(Page.BLACK_HOLE_ARROW).targetBudget()==1,"seal windup then visible direct piercing arrow");
        check(of(Page.SHINING_LANCE).speed()>of(Page.DARKNESS_LANCE).speed(),"light lance distinct speed");
        check(of(Page.ABSOLUTE_ZERO).waveTicks()!=of(Page.FLARE_BURST).waveTicks(),"freeze vs fire timing");
        check(of(Page.BLACK_WELL).motion()==Motion.FIELD&&of(Page.BLACK_WELL).delayTicks()==72&&wellPulse(18)&&wellPulse(36)&&wellPulse(54)&&wellPulse(72)&&!wellPulse(73),"lingering planar gravity well");
        check(BOW_VERTICAL>=3&&BOW_FORWARD==0&&BOW_NORMAL_UP==-1&&Math.abs(BOW_NORMAL_FORWARD*BOW_NORMAL_FORWARD+BOW_NORMAL_UP*BOW_NORMAL_UP-1)<1e-6,"overhead downward gate normal");
        check(comboArrowOffset(7)<7-comboWellGap(7)&&comboWellGap(40)==6&&COMBO_ARROW_START<COMBO_ARROW_ARRIVE&&COMBO_ARROW_ARRIVE<MULTIPLEX_BEAM,"ordered spatial bow/arrow/well/beam");
        check(of(Page.WHITE_NOVA).motion()==Motion.WHITE_DESCENT&&of(Page.WHITE_NOVA).radius()==64&&category(Page.WHITE_NOVA)==UltimateCategory.BIOME_BUSTER,"white nova biome");
        check(of(Page.ANNIHILATION_SPHERE).focused()&&of(Page.ANNIHILATION_SPHERE).targetBudget()==1&&of(Page.ANNIHILATION_SPHERE).radius()==0&&category(Page.ANNIHILATION_SPHERE)==UltimateCategory.BOSS_BUSTER,"single boss strike");
        check(category(Page.MULTIPLEX_MAGIC)==UltimateCategory.BOSS_BUSTER&&scaleLabel(Page.MULTIPLEX_MAGIC).equals("Boss Buster"),"gravity abyss boss-buster headliner");
        check(category(Page.DARK_BULLET)==UltimateCategory.ORDINARY&&category(Page.LIGHTNING_BULLET)==UltimateCategory.ORDINARY&&!buster(Page.DARK_BULLET)&&!buster(Page.LIGHTNING_BULLET),"quick casts stay untiered");
        for(Page tagged:Page.values())check(category(tagged)!=null&&scaleLabel(tagged)!=null&&(category(tagged)==UltimateCategory.WORLD_BUSTER)==(tagged==Page.ABYSSAL_THRONE),"every page has a scale tag and Abyssal Throne is the World Buster");
        int[] pulses={1,9,17,24};
        for(int t=1;t<=24;t++){
            boolean expected=false;for(int pulse:pulses)expected|=t==pulse;
            check(wavePulse(Page.INFINITY_DETONATION,t)==expected,"infinity pulse cadence");
        }
        check(waveRadius(Page.INFINITY_DETONATION,1)<waveRadius(Page.INFINITY_DETONATION,9)&&waveRadius(Page.INFINITY_DETONATION,9)<waveRadius(Page.INFINITY_DETONATION,17),"three increasing detonations");
        for(int radius=1;radius<=64;radius++)for(int i=0;i<=radius;i++){
            double f=falloff(i,radius);
            check(f>=.55-1e-9&&f<=1+1e-9,"finite damage falloff");
            check(i==0||f<=falloff(i-1,radius),"never amplifies native damage");
        }
        check(falloff(65,64)==0&&falloff(Double.NaN,7)==0&&falloff(-1,7)==0&&falloff(0,0)==0,"invalid damage bounds fail closed");
        System.out.println(assertions+" attack profile assertions PASS");
    }
}
