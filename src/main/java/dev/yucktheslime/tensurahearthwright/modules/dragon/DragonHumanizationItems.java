package dev.yucktheslime.tensurahearthwright.modules.dragon;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredItem;
/** Empty clone body represented by a single-use uninhabited vessel item; no victim entity. */
public final class DragonHumanizationItems {
    private DragonHumanizationItems(){}
    public static final DeferredRegister.Items ITEMS=DeferredRegister.createItems("tensura_hearthwright");
    public static final DeferredItem<Item> EMPTY_SOUL_VESSEL=ITEMS.register("empty_soul_vessel",()->new EmptyVesselItem(new Item.Properties().stacksTo(1)));
    public static void register(IEventBus modBus){
        ITEMS.register(modBus);
        modBus.addListener(DragonHumanizationItems::addCreative);
    }
    private static void addCreative(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES || event.getTabKey()==CreativeModeTabs.INGREDIENTS){
            event.accept(EMPTY_SOUL_VESSEL.get());
        }
    }
    private static final class EmptyVesselItem extends Item {
        private EmptyVesselItem(Properties p){super(p);}
        // Using it on a dragon is handled in DragonHumanizationService.useVessel.
    }
}
