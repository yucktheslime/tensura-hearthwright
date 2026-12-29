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
            check(profile.flightTicks()+profile.delayTicks()+profile.waveTicks()<=100,"bounded active ticks");
            check(profile.cueImpactTicks()>=16&&profile.cueImpactTicks()<=200,"valid unchanged packet bounds");
            check(!profile.projectile()||profile.focused()||p.rapid(),"projectiles have native target authority");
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
        check(count==16,"Sixteen native combat pages");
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
        check(forCast(Page.DARK_PRESS,26).radius()==1.6&&forCast(Page.DARK_PRESS,55).radius()==3&&forCast(Page.DARK_PRESS,95).radius()==3&&of(Page.NARAKU).radius()==12,"two Dark Press holds; separately cast Naraku");
        check(forCast(Page.ABSOLUTE_ZERO,25).radius()==3&&forCast(Page.ABSOLUTE_ZERO,65).radius()==16,"short ice vs Freezia");
        check(of(Page.APOCALYPSE_ABYSS).motion()==Motion.RUNE_FIELD&&of(Page.APOCALYPSE_ABYSS).targetBudget()==24&&of(Page.APOCALYPSE_ABYSS).range()==40&&of(Page.APOCALYPSE_ABYSS).radius()==10&&category(Page.APOCALYPSE_ABYSS)==UltimateCategory.WORLD_BUSTER,"bounded world-buster domain");
        int apocCount=0,last=-1;double total=0;
        for(int t=0;t<=100;t++){int stage=apocalypsePulse(t);if(stage<0)continue;
            check(stage==apocCount&&t==apocalypsePulseTick(stage)&&t-last>=14,"ordered native elemental pulse timing");
            total+=apocalypseFraction(stage);apocCount++;last=t;
        }
        check(apocCount==5&&last==APOCALYPSE_DURATION&&Math.abs(total-1)<1e-9,"four elemental hits and a final, conserved per-target damage");
        for(int t=-5;t<=100;t++)check(runeMarkers(t)>=0&&runeMarkers(t)<=4,"bounded rune marker count");
        check(runeMarkers(7)==0&&runeMarkers(8)==1&&runeMarkers(16)==2&&runeMarkers(24)==3&&runeMarkers(32)==4,"staggered markers");
        check(of(Page.DARK_ARC_SEEK).motion()==Motion.GUIDED,"guided arc");
        check(of(Page.BLACK_HOLE_ARROW).motion()==Motion.ARROW&&of(Page.BLACK_HOLE_ARROW).delayTicks()==15,"collision then brief field");
        check(of(Page.SHINING_LANCE).speed()>of(Page.DARKNESS_LANCE).speed(),"light lance distinct speed");
        check(of(Page.ABSOLUTE_ZERO).waveTicks()!=of(Page.FLARE_BURST).waveTicks(),"freeze vs fire timing");
        check(of(Page.GRAVITY_ABYSS).motion()==Motion.FIELD&&of(Page.GRAVITY_ABYSS).delayTicks()==24,"gravity field");
        check(of(Page.WHITE_NOVA).motion()==Motion.WHITE_DESCENT&&of(Page.WHITE_NOVA).radius()==64&&category(Page.WHITE_NOVA)==UltimateCategory.BIOME_BUSTER,"white nova biome");
        check(of(Page.ANNIHILATION_SPHERE).focused()&&of(Page.ANNIHILATION_SPHERE).targetBudget()==1&&of(Page.ANNIHILATION_SPHERE).radius()==0&&category(Page.ANNIHILATION_SPHERE)==UltimateCategory.BOSS_BUSTER,"single boss strike");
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
