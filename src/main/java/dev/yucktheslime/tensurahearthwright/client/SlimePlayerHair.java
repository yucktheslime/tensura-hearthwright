package dev.yucktheslime.tensurahearthwright.client;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.data.RaceColorLock;
import dev.yucktheslime.tensurahearthwright.modules.shadow.ShadowSlime;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
/** One world-visible source for locked native and modular player slime hair. */
public final class SlimePlayerHair {
    private SlimePlayerHair(){}
    public static Integer rgb(LivingEntity actor){
        if(!(actor instanceof Player p)||!McaPlayerAppearanceGate.villagerMode(p)||!TensuraBridge.isSlimeRace(p))return null;
        int color=ShadowSlime.of(p).color();
        return color<0||color>=RaceColorLock.tensuraSlimes()?null:RaceColorLock.tensuraSlime(color);
    }
    public static Integer nativeTint(LivingEntity actor){
        Integer rgb=rgb(actor);if(rgb==null)return null;
        return 0xff000000|(base(rgb>>16&255)<<16)|(base(rgb>>8&255)<<8)|base(rgb&255);
    }
    // MCA's native gray hair texture is ~215. Compensate to match the locked palette swatch.
    private static int base(int c){return Math.min(255,Math.round(c*255f/215f));}
}
