package dev.yucktheslime.tensurahearthwright.config;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Registers keys into the existing Hearthwright server spec, no new mod ID. */
public final class DragonHumanizationConfig {
    private DragonHumanizationConfig(){}
    public record Policy(boolean aptitudeEnabled,boolean selfShaperEnabled,boolean corridorEnabled,boolean vesselEnabled,
                         int selfWeight,int vesselWeight,int minimumTrust,int iafInitialTrust,double ritualRange,
                         boolean iafEnabled,boolean renameEnabled,boolean ascensionEnabled,double chance,
                         double renderSize,boolean statBuffs,double healthBonus,double attackBonus,double armorBonus,
                         boolean abilityEnabled,boolean ritualCanTriggerChosenAscension,boolean ritualStabilizes) {}
    public static final Policy DEFAULT=new Policy(true,true,true,true,70,30,50,50,8.0,true,true,true,0.01,37.5,
        true,0.50,0.30,0.25,true,true,true);
    private record Values(ModConfigSpec.BooleanValue aptitude,ModConfigSpec.BooleanValue self,ModConfigSpec.BooleanValue corridor,
        ModConfigSpec.BooleanValue vessel,ModConfigSpec.IntValue sw,ModConfigSpec.IntValue vw,ModConfigSpec.IntValue trust,
        ModConfigSpec.IntValue initial,ModConfigSpec.DoubleValue range,ModConfigSpec.BooleanValue iaf,ModConfigSpec.BooleanValue rename,
        ModConfigSpec.BooleanValue ascend,ModConfigSpec.DoubleValue chance,ModConfigSpec.DoubleValue size,ModConfigSpec.BooleanValue stats,
        ModConfigSpec.DoubleValue hp,ModConfigSpec.DoubleValue atk,ModConfigSpec.DoubleValue armor,ModConfigSpec.BooleanValue ability,
        ModConfigSpec.BooleanValue ritualTrigger,ModConfigSpec.BooleanValue stabilize){}
    private static volatile Values v;
    public static synchronized void define(ModConfigSpec.Builder b){
        if(v!=null)throw new IllegalStateException("DragonHumanizationConfig already defined");
        b.push("dragonHumanization");
        var aptitude=b.define("aptitudeEnabled",true);
        var self=b.define("selfShaperEnabled",true);
        var corridor=b.define("soulCorridorEnabled",true);
        var vessel=b.define("vesselRitualEnabled",true);
        var sw=b.defineInRange("selfShaperWeight",70,0,10000);
        var vw=b.defineInRange("vesselBoundWeight",30,0,10000);
        var trust=b.defineInRange("minimumTrust",50,0,100);
        var initial=b.defineInRange("iceAndFireInitialTamedTrust",50,0,100);
        var range=b.defineInRange("ritualRange",8.0,1.0,32.0);
        b.pop(); b.push("iceAndFireWyvernAscension");
        var iaf=b.define("enabled",true);
        var rename=b.define("displayRenameEnabled",true);
        var ascend=b.comment("Stage 5 is mandatory; one persistent lifetime roll. No other dragon IDs can ascend.").define("ascensionEnabled",true);
        var chance=b.defineInRange("stageFiveAscensionChance",0.01,0.0,1.0);
        var size=b.comment("Absolute render size > native Stage 5 maximum 30. Committed once per ascended dragon.").defineInRange("trueDragonRenderSize",37.5,31.0,45.0);
        var stats=b.define("statBuffsEnabled",true);
        var hp=b.defineInRange("healthBonus",0.50,0.0,4.0);
        var atk=b.defineInRange("attackBonus",0.30,0.0,4.0);
        var armor=b.defineInRange("armorBonus",0.25,0.0,4.0);
        var ability=b.define("trueDragonAbilitiesEnabled",true);
        var trigger=b.comment("Ritual may commit a previously selected Stage 5 wyvern; never creates another roll.").define("ritualCanTriggerChosenAscension",true);
        var stable=b.define("ritualStabilizesAscension",true);
        b.pop();v=new Values(aptitude,self,corridor,vessel,sw,vw,trust,initial,range,iaf,rename,ascend,chance,size,stats,hp,atk,armor,ability,trigger,stable);
    }
    public static Policy policy(){
        var x=v;if(x==null)return DEFAULT;
        try {return new Policy(x.aptitude.get(),x.self.get(),x.corridor.get(),x.vessel.get(),x.sw.get(),x.vw.get(),x.trust.get(),
            x.initial.get(),x.range.get(),x.iaf.get(),x.rename.get(),x.ascend.get(),x.chance.get(),x.size.get(),x.stats.get(),
            x.hp.get(),x.atk.get(),x.armor.get(),x.ability.get(),x.ritualTrigger.get(),x.stabilize.get());}
        catch(IllegalStateException e){return DEFAULT;}
    }
}
