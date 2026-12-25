package dev.yucktheslime.tensurahearthwright.modules.roleplay.routing;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Native death -> one semantically established event family -> exact authored script.
 * The wider TSV is a candidate roster, not evidence that every family happened.
 * A dead Orc Lord is not proof of a sea monster; a slain wyvern is not a Stage-5
 * awakening or ownership event. Unconfirmed matches deliberately remain dormant.
 */
public final class NativeStoryRoutes {
    public static final long MIN_AGE=200L, MAX_AGE=24000L, FALLBACK_AGE=MAX_AGE-1200L;
    public record Binding(int family,String story,Set<String> returnDimensions){
        public Binding{ returnDimensions=Set.copyOf(returnDimensions); }
        public boolean permitsReturnFrom(String dimension){ return returnDimensions.contains(dimension); }
    }
    public record Match(WorldEventRouting.Family family,Binding binding){}
    private static final Binding SKY_WAKE=new Binding(30,"megalodon_charybdis",Set.of());
    private static final Binding FAMINE_MARCH=new Binding(32,"orc_lord_famine_march",Set.of());
    private static final Binding FOUNDRY=new Binding(33,"ancient_foundry_abyssal",Set.of("minecraft:the_nether","minecraft:the_end"));
    private static final Binding TERRITORY=new Binding(34,"sun_cult_frost_giant",Set.of());
    private static final Binding WAKE=new Binding(35,"midnight_wake",Set.of());
    private static final Binding MIRROR=new Binding(36,"twilight_mirror_breach",Set.of("twilightforest:twilight_forest","minecraft:the_nether","minecraft:the_end"));
    private static final Map<String,Binding> CONFIRMED=Map.ofEntries(
        Map.entry("tensura:charybdis",SKY_WAKE),
        Map.entry("tensura:orc_lord",FAMINE_MARCH), Map.entry("tensura:orc_disaster",FAMINE_MARCH),
        Map.entry("cataclysm:netherite_monstrosity",FOUNDRY), Map.entry("cataclysm:ender_guardian",FOUNDRY),
        Map.entry("cataclysm:ignis",FOUNDRY), Map.entry("cataclysm:the_harbinger",FOUNDRY),
        Map.entry("cataclysm:the_leviathan",FOUNDRY), Map.entry("cataclysm:ancient_remnant",FOUNDRY),
        Map.entry("cataclysm:maledictus",FOUNDRY), Map.entry("cataclysm:scylla",FOUNDRY),
        Map.entry("mowziesmobs:umvuthi",TERRITORY), Map.entry("mowziesmobs:frostmaw",TERRITORY),
        Map.entry("mowziesmobs:sculptor",TERRITORY), Map.entry("mowziesmobs:ferrous_wroughtnaut",TERRITORY),
        Map.entry("born_in_chaos_v1:lord_pumpkinhead",WAKE), Map.entry("born_in_chaos_v1:krampus",WAKE),
        Map.entry("born_in_chaos_v1:supreme_bonescaller",WAKE), Map.entry("born_in_chaos_v1:fallen_chaos_knight",WAKE),
        Map.entry("twilightforest:naga",MIRROR), Map.entry("twilightforest:lich",MIRROR),
        Map.entry("twilightforest:minoshroom",MIRROR), Map.entry("twilightforest:hydra",MIRROR),
        Map.entry("twilightforest:knight_phantom",MIRROR), Map.entry("twilightforest:ur_ghast",MIRROR),
        Map.entry("twilightforest:alpha_yeti",MIRROR), Map.entry("twilightforest:snow_queen",MIRROR),
        Map.entry("bosses_of_mass_destruction:lich",MIRROR), Map.entry("bosses_of_mass_destruction:obsidilith",MIRROR),
        Map.entry("bosses_of_mass_destruction:gauntlet",MIRROR), Map.entry("bosses_of_mass_destruction:void_blossom",MIRROR)
    );
    private NativeStoryRoutes(){}
    public static Optional<Binding> binding(String id){return id==null?Optional.empty():Optional.ofNullable(CONFIRMED.get(id));}
    public static Optional<Match> select(WorldEventRouting catalog,String id,
        Predicate<String> registered,Predicate<String> modLoaded,WorldEventRouting.Evidence facts){
        var b=binding(id);
        if(b.isEmpty()||!modLoaded.test(id.substring(0,id.indexOf(':'))))return Optional.empty();
        return catalog.candidates(id,registered,facts).stream()
            .filter(f->f.number()==b.get().family()).findFirst().map(f->new Match(f,b.get()));
    }
    public static boolean recent(long tick,long now){return tick>=0&&now>=tick&&now-tick>=MIN_AGE&&now-tick<=MAX_AGE;}
    /** A 512-block coarse evidence sector; structure identities are not yet known, so their cooldown is world-wide. */
    public static String cooldownScope(WorldEventRouting.Family family,String dimension,int x,int z,int village){
        if(family.scope()==WorldEventRouting.Scope.SETTLEMENT)return "village/"+village;
        if(family.scope()==WorldEventRouting.Scope.REGION)
            return dimension+"/"+Math.floorDiv(x,512)+"/"+Math.floorDiv(z,512);
        return "world";
    }
}
