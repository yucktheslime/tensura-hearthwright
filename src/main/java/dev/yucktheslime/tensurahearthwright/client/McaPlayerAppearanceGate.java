package dev.yucktheslime.tensurahearthwright.client;
import net.minecraft.world.entity.player.Player;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;

/** Client only. MCA 1.21.1 character creation: VILLAGER gets racial overlays; PLAYER/VANILLA do not.
 * Separate explicit slime transformations are not an appearance-mode choice. */
public final class McaPlayerAppearanceGate {
    private McaPlayerAppearanceGate(){}
    private record Hooks(Method data,Method model){}
    private static final Hooks HOOKS=bind();
    private static Hooks bind(){
        try{
            Class<?> proxy=Class.forName("net.conczin.mca.ClientProxy"), like=Class.forName("net.conczin.mca.entity.VillagerLike");
            return new Hooks(proxy.getMethod("getPlayerData",UUID.class),like.getMethod("getPlayerModel"));
        }catch(ReflectiveOperationException|LinkageError ignored){return null;}
    }
    public static boolean villagerMode(Player p){
        if(HOOKS==null||p==null)return false;
        try{
            Object response=HOOKS.data.invoke(null,p.getUUID());
            return response instanceof Optional<?> o&&o.isPresent()&&HOOKS.model.invoke(o.get()) instanceof Enum<?> mode&&mode.name().equals("VILLAGER");
        }catch(ReflectiveOperationException|RuntimeException ignored){return false;}
    }
}
