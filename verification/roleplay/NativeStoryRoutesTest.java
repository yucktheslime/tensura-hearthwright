package dev.yucktheslime.tensurahearthwright.modules.roleplay.routing;

import java.util.Set;

/** Standalone test using the same bundled 36-family TSV resources as runtime. */
public final class NativeStoryRoutesTest {
    static int assertions;
    static void check(boolean b){assertions++;if(!b)throw new AssertionError("native route assertion "+assertions);}
    static WorldEventRouting.Evidence evidence(int family,int world,int village,boolean fighting){
        return new WorldEventRouting.Evidence(Set.of(family),Set.of(family),world,village,fighting);
    }
    public static void main(String[] args)throws Exception{
        var catalog=WorldEventRouting.bundled();
        record Case(String entity,int family,String story){}
        for(var c:java.util.List.of(
            new Case("tensura:charybdis",30,"megalodon_charybdis"),
            new Case("tensura:orc_lord",32,"orc_lord_famine_march"),
            new Case("tensura:orc_disaster",32,"orc_lord_famine_march"),
            new Case("cataclysm:ignis",33,"ancient_foundry_abyssal"),
            new Case("cataclysm:the_leviathan",33,"ancient_foundry_abyssal"),
            new Case("mowziesmobs:umvuthi",34,"sun_cult_frost_giant"),
            new Case("mowziesmobs:frostmaw",34,"sun_cult_frost_giant"),
            new Case("born_in_chaos_v1:fallen_chaos_knight",35,"midnight_wake"),
            new Case("twilightforest:lich",36,"twilight_mirror_breach"),
            new Case("bosses_of_mass_destruction:obsidilith",36,"twilight_mirror_breach"))){
            var f=evidence(c.family(),0,0,false);
            var match=NativeStoryRoutes.select(catalog,c.entity(),id->true,id->true,f).orElseThrow();
            check(match.family().number()==c.family()&&match.binding().story().equals(c.story()));
            check(NativeStoryRoutes.select(catalog,c.entity(),id->false,id->true,f).isEmpty());
            check(NativeStoryRoutes.select(catalog,c.entity(),id->true,id->false,f).isEmpty());
            check(NativeStoryRoutes.select(catalog,c.entity(),id->true,id->true,evidence(c.family(),6,0,false)).isEmpty());
            check(NativeStoryRoutes.select(catalog,c.entity(),id->true,id->true,evidence(c.family(),0,2,false)).isEmpty());
            check(NativeStoryRoutes.select(catalog,c.entity(),id->true,id->true,evidence(c.family(),0,0,true)).isEmpty());
        }
        check(NativeStoryRoutes.select(catalog,"tensura:orc_lord",id->true,id->true,evidence(30,0,0,false)).isEmpty());
        check(NativeStoryRoutes.select(catalog,"iceandfire:fire_dragon",id->true,id->true,evidence(3,0,0,false)).isEmpty());
        check(NativeStoryRoutes.select(catalog,"tensura:tempest_serpent_body",id->true,id->true,evidence(30,0,0,false)).isEmpty());
        check(NativeStoryRoutes.select(catalog,"minecraft:sheep",id->true,id->true,evidence(35,0,0,false)).isEmpty());
        check(NativeStoryRoutes.select(catalog,"cataclysm:ignis",id->true,id->true,new WorldEventRouting.Evidence(Set.of(33),Set.of(),0,0,false)).isEmpty());
        check(!NativeStoryRoutes.recent(100,299));check(NativeStoryRoutes.recent(100,300));
        check(NativeStoryRoutes.recent(100,24100));check(!NativeStoryRoutes.recent(100,24101));check(!NativeStoryRoutes.recent(100,99));
        check(NativeStoryRoutes.binding("twilightforest:lich").orElseThrow().permitsReturnFrom("twilightforest:twilight_forest"));
        check(!NativeStoryRoutes.binding("tensura:orc_lord").orElseThrow().permitsReturnFrom("minecraft:the_nether"));
        var region=catalog.families().get(34);var world=catalog.families().get(32);var structure=catalog.families().get(33);
        check(NativeStoryRoutes.cooldownScope(region,"minecraft:overworld",-1,513,7).equals("minecraft:overworld/-1/1"));
        check(NativeStoryRoutes.cooldownScope(world,"minecraft:overworld",10,10,7).equals("world"));
        check(NativeStoryRoutes.cooldownScope(structure,"minecraft:the_nether",10,10,7).equals("world"));
        check(NativeStoryRoutes.cooldownScope(catalog.families().get(35),"minecraft:overworld",0,0,7).equals("village/7"));
        System.out.println("NATIVE_STORY_ROUTE_RULES_PASS "+assertions);
    }
}
