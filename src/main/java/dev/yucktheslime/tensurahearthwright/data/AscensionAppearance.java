package dev.yucktheslime.tensurahearthwright.data;

import java.util.*;

/** Optional presentation profiles for the exact Ascension 3.1.0 AddonRaces registry.
 * The registered native race remains authoritative. This is NOT a new race/skill registration,
 * and the add-on is not required, installed or redistributed by Hearthwright. */
public final class AscensionAppearance {
    private AscensionAppearance(){}
    private record Profile(String subtype,int rank,String palette){}
    private static final Map<String,Profile> PROFILES=new LinkedHashMap<>();
    static{
        line("harpy:feathered","angel","angel","archangel","seraphim","divine_angel","fallen_angel","cosmic_deity","chaotic_deity");
        line("ascension:frog","frog","frog","giant_frog","poison_toad","swamp_sovereign","bog_ancient","venom_lord","frog_monarch");
        line("beastfolk:fox","fox","kitsune","three_tail_fox","six_tail_fox","nine_tail_fox","divine_kitsune");
        line("vampire:noble_humanoid","blood","fledgling_bloodfiend","kindred_bloodfiend","blood_noble","elder_bloodfiend","progenitor_bloodfiend");
        line("human:standard","djinn","whisper_djinn","trickster_djinn","phantom_djinn","royal_djinn","wishbound_djinn","primordial_djinn","ascended_djinn","sovereign_djinn","infinite_djinn","omniversal_djinn");
        line("undead:wight_humanoid","mariner","cursed_mariner","cursed_dreadnaught","phantom_corsair","davy_jones");
        line("dragonewt:winged","corrupted","corrupted_dragonkin","corrupted_dragon","cursed_dragon","demonic_dragon","demon_dragon_god");
        line("dragonewt:winged","void","ender_dragonewt","void_dragonewt","abyssal_dragonewt","chaos_dragon");
        line("ascension:gazer","gazer","gazer","spectator_gazer","mindwitness","gauth","beholder","death_tyrant");
        line("cultivation:monkey","monkey","monkey","monkey_warrior","monkey_martial_artist","monkey_king","divine_king","sun_wukong");
        line("undead:wight_humanoid","undead","zombie","undead_skeleton","skeleton_warrior","death_knight","dullahan","dark_lord_dullahan","mage_skeleton","elder_lich","lich","lich_king");
    }
    private static void line(String subtype,String palette,String... ids){
        for(int i=0;i<ids.length;i++)PROFILES.put("ascension:"+ids[i],new Profile(subtype,i,palette));
    }
    public static Set<String> ids(){return Collections.unmodifiableSet(PROFILES.keySet());}
    public static String subtype(String id){Profile p=PROFILES.get(id);return p==null||UndeadAppearance.lich(id)?"human:standard":p.subtype;}
    public static int rank(String id){Profile p=PROFILES.get(id);return p==null?0:p.rank;}
    public static int tailCount(String id){return switch(id){case "ascension:three_tail_fox"->3;case "ascension:six_tail_fox"->6;case "ascension:nine_tail_fox","ascension:divine_kitsune"->9;default->1;};}
    public static List<String> extra(String id){
        Profile p=PROFILES.get(id);if(p==null)return List.of();
        List<String> accents=new ArrayList<>();
        // No generic crown or headband for every higher form. Anatomy, wings, tails and
        // race colors carry progression; formal regalia is an actual wearable item.
        if(p.palette.equals("monkey"))return List.of();
        if(p.rank>=3&&Set.of("djinn","mariner","corrupted","void","blood").contains(p.palette))
            accents.add("cultivation_shoulders");
        if(p.palette.equals("angel")&&p.rank>=2)accents.add("halo_saint_radiance");
        if(p.palette.equals("blood")&&p.rank>=2)accents.add("wings_vampire_bat");
        if(p.palette.equals("undead")&&p.rank>=3)accents.add("aura_wight_wisps");
        return List.copyOf(accents);
    }
    public static float height(String id){
        // Esau: martial skeletons are substantial, with Death Knights a little taller.
        // The shared RaceHeightLock applies this band to real entity SCALE and collision dimensions.
        if ("ascension:skeleton_warrior".equals(id)) return 1.20f;
        if ("ascension:death_knight".equals(id)) return 1.26f;
        Profile p=PROFILES.get(id);if(p==null)return 1f;
        float baseline=switch(p.palette){case "frog"->.88f;case "monkey"->.92f;case "fox"->.96f;case "corrupted","void"->1.06f;default->1f;};
        return Math.min(1.23f,baseline+.035f*p.rank);
    }
    public static RaceColorLock.Palette palette(String id){
        Profile p=PROFILES.get(id);if(p==null)return null;
        if(UndeadAppearance.lich(id))return new RaceColorLock.Palette(id,new int[]{0xD5D8DC,0xB8C0C4,0xDDE1E0,0x827F76,0x68635C,0xA19B8B},new int[]{0x232228,0x414147,0x62636A,0x9A9AA0},new int[]{0x6FAF73,0x25242B,0x6D9CDE},new int[]{0x547B64,0x243746,0x586C9F});
        int[] hair,eyes,accent;int[] skin={0xE9C7AD,0xF5DDD0,0xCFA98B,0xD4B59E};
        switch(p.palette){
            case "fox"->{hair=new int[]{0xD95D24,0xFFF4E6,0xD9A441,0x17171D};eyes=new int[]{0xF4B942,0x87B46A};accent=new int[]{0xFFF4E6,0xD9A441};}
            case "monkey"->{hair=new int[]{0x956742,0x6D4830,0xD8C8AA,0x17171D};eyes=new int[]{0xEAC36C,0x8B6C44};accent=new int[]{0xBF9B53,0x6D4830};}
            case "frog"->{skin=new int[]{0x79945B,0x97A86C,0x657D51,0xB2BA84};hair=new int[]{0x405D3F,0x718655,0xA6AC76};eyes=new int[]{0xD9A441,0x8FBA56};accent=new int[]{0xA6AC76,0xD4BA69};}
            case "angel"->{hair=new int[]{0xEFE4C8,0xD4C5A8,0xA6BBDD,0xD9A441};eyes=new int[]{0x87BDE0,0xEEDB80};accent=new int[]{0xF3E7B5,0xD4B870};}
            case "blood"->{skin=new int[]{0xE8D4CC,0xE3C8C2,0xCDAFB0};hair=new int[]{0x231E26,0x624044,0xDDD0C5};eyes=new int[]{0xC5414C,0xD9A441};accent=new int[]{0xA13B49,0x674455};}
            case "djinn"->{hair=new int[]{0x3B7189,0x6E4D91,0xC79F55,0x17171D};eyes=new int[]{0x87C9DC,0xEAC36C};accent=new int[]{0xDBB96C,0x987AB9};}
            case "corrupted","void","gazer"->{skin=new int[]{0x9F8D9C,0xC7B3C5,0xB8A3AD};hair=new int[]{0x26212E,0x4B405E,0x71699B};eyes=new int[]{0xBD90EA,0xD86572};accent=new int[]{0x8060B0,0x57486E};}
            default->{skin=new int[]{0xC8BDB8,0xD0C6BE,0x9C9A91};hair=new int[]{0x544B51,0xBDB5AE,0x24212B};eyes=new int[]{0x82A8BE,0xC9AA66};accent=new int[]{0x677D88,0xB3A78B};}
        }
        return new RaceColorLock.Palette(id,skin,hair,eyes,accent);
    }
    public static AppearanceGenetics appearance(String id,String style){
        Profile p=PROFILES.get(id);if(p==null)return null;
        var a=palette(id);return new AppearanceGenetics(id,subtype(id),"",true,a.skin()[0],a.hair()[0],a.eye()[0],a.accent()[0],style,height(id));
    }
}
