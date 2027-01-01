package dev.yucktheslime.tensurahearthwright.client.models;
import java.util.Map;
/** Match the visible native MCA hair color while keeping shaded original tail textures. */
public final class TailHairColor {
    private TailHairColor(){}
    // Average opaque neutral texels from the existing unmodified modular tail textures.
    private static final Map<String,Integer> BASE=Map.ofEntries(
        Map.entry("tail_bear_bobtail",202),
        Map.entry("tail_bear_bobtail__compact",199),
        Map.entry("tail_bear_bobtail__curled",203),
        Map.entry("tail_bear_bobtail__full",204),
        Map.entry("tail_bear_bobtail__long",200),
        Map.entry("tail_bird_fan",155),
        Map.entry("tail_bird_fan__compact",160),
        Map.entry("tail_bird_fan__curled",155),
        Map.entry("tail_bird_fan__full",159),
        Map.entry("tail_bird_fan__long",148),
        Map.entry("tail_daemon_spade",189),
        Map.entry("tail_daemon_spade__compact",187),
        Map.entry("tail_daemon_spade__curled",188),
        Map.entry("tail_daemon_spade__full",192),
        Map.entry("tail_daemon_spade__long",189),
        Map.entry("tail_dragon_scaled",190),
        Map.entry("tail_dragon_scaled__compact",191),
        Map.entry("tail_dragon_scaled__curled",191),
        Map.entry("tail_dragon_scaled__full",193),
        Map.entry("tail_dragon_scaled__long",193),
        Map.entry("tail_fox_flared",202),
        Map.entry("tail_fox_flared__compact",203),
        Map.entry("tail_fox_flared__curled",203),
        Map.entry("tail_fox_flared__full",205),
        Map.entry("tail_fox_flared__long",202),
        Map.entry("tail_fox_flared_tip",203),
        Map.entry("tail_fox_flared_tip__compact",200),
        Map.entry("tail_fox_flared_tip__curled",199),
        Map.entry("tail_fox_flared_tip__full",202),
        Map.entry("tail_fox_flared_tip__long",202),
        Map.entry("tail_lion_tufted",194),
        Map.entry("tail_lion_tufted__compact",197),
        Map.entry("tail_lion_tufted__curled",196),
        Map.entry("tail_lion_tufted__full",199),
        Map.entry("tail_lion_tufted__long",194),
        Map.entry("tail_lion_tufted_tip",197),
        Map.entry("tail_lion_tufted_tip__compact",199),
        Map.entry("tail_lion_tufted_tip__curled",199),
        Map.entry("tail_lion_tufted_tip__full",202),
        Map.entry("tail_lion_tufted_tip__long",198),
        Map.entry("tail_panther_whip",197),
        Map.entry("tail_panther_whip__compact",197),
        Map.entry("tail_panther_whip__curled",200),
        Map.entry("tail_panther_whip__full",195),
        Map.entry("tail_panther_whip__long",197),
        Map.entry("tail_rabbit_cotton",201),
        Map.entry("tail_rabbit_cotton__compact",202),
        Map.entry("tail_rabbit_cotton__curled",201),
        Map.entry("tail_rabbit_cotton__full",205),
        Map.entry("tail_rabbit_cotton__long",203),
        Map.entry("tail_snake_scaled",194),
        Map.entry("tail_snake_scaled__compact",195),
        Map.entry("tail_snake_scaled__curled",195),
        Map.entry("tail_snake_scaled__full",195),
        Map.entry("tail_snake_scaled__long",194),
        Map.entry("tail_tiger_striped",149),
        Map.entry("tail_tiger_striped__compact",144),
        Map.entry("tail_tiger_striped__curled",150),
        Map.entry("tail_tiger_striped__full",155),
        Map.entry("tail_tiger_striped__long",146),
        Map.entry("tail_wolf_bushy",202),
        Map.entry("tail_wolf_bushy__compact",202),
        Map.entry("tail_wolf_bushy__curled",203),
        Map.entry("tail_wolf_bushy__full",203),
        Map.entry("tail_wolf_bushy__long",201),
        Map.entry("tail_wolf_bushy_tip",197),
        Map.entry("tail_wolf_bushy_tip__compact",200),
        Map.entry("tail_wolf_bushy_tip__curled",198),
        Map.entry("tail_wolf_bushy_tip__full",202),
        Map.entry("tail_wolf_bushy_tip__long",198));
    public static int match(String model,int displayedHair){
        int base=model.startsWith("tail_cultivation_")?220:BASE.getOrDefault(model,215);
        int maxChannel=Math.max((displayedHair>>16)&255,Math.max((displayedHair>>8)&255,displayedHair&255));
        // Use one common gain to preserve the exact hue even when the texture cannot reach pure white.
        float gain=maxChannel==0?1f:Math.min(255f/base,255f/maxChannel);
        int out=0;
        for(int shift:new int[]{16,8,0})out|=Math.min(255,Math.round(((displayedHair>>shift)&255)*gain))<<shift;
        return 0xff000000|out;
    }
}
