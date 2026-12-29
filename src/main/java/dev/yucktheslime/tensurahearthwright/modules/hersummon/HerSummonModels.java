package dev.yucktheslime.tensurahearthwright.modules.hersummon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredItem;

/** Original visual-only props. The server contract, not these items, owns finite consumable effects. */
public final class HerSummonModels {
    public static final String SKIN="tensura_hearthwright:textures/entity/her_summon/jinkyung.png";
    public static final ResourceLocation SKIN_ID=ResourceLocation.parse(SKIN);
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(TensuraHearthwrightMod.MOD_ID);
    private static DeferredItem<Item> model(String id){return ITEMS.register("her_summon_"+id,()->new Item(new Item.Properties().stacksTo(1)));}
    public static final DeferredItem<Item> LASER=model("laser_pointer"),LIGHTER=model("lighter"),BANDAGE=model("bandage"),KIT=model("pharmacy_kit");
    public static void register(IEventBus bus){ITEMS.register(bus);}
    public static ItemStack visual(HerSummonContract.EarthItem item){
        return new ItemStack(switch(item){case LASER_POINTER->LASER.get();case LIGHTER->LIGHTER.get();case BANDAGE->BANDAGE.get();case PHARMACY_KIT->KIT.get();});
    }
    private HerSummonModels(){}
}
