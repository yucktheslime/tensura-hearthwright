package dev.yucktheslime.tensurahearthwright.compat;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** MCA is the only NEW colony workforce in the combined pack. No conversion or deletion.
 * Native citizen/visitor saves from older worlds are deliberately not destroyed. */
@EventBusSubscriber(modid=TensuraHearthwrightMod.MOD_ID)
public final class McaOnlyColonyPolicy {
    private McaOnlyColonyPolicy(){}
    public static boolean active(){return ModCompat.isMcaLoaded() && ModCompat.isMineColoniesLoaded();}
    public static boolean blockedNewBody(String namespace,String path,boolean disk){
        return !disk && "minecolonies".equals(namespace) && ("citizen".equals(path)||"visitor".equals(path));
    }
    /** Backstop for direct command/item/mod spawn routes; population managers are separately gated before records are created. */
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void joining(EntityJoinLevelEvent event){
        if(!active()||!(event.getLevel() instanceof ServerLevel))return;
        var type=BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType());
        if(blockedNewBody(type.getNamespace(),type.getPath(),event.loadedFromDisk()))event.setCanceled(true);
    }
}
