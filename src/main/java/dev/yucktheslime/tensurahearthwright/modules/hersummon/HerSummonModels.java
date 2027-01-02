package dev.yucktheslime.tensurahearthwright.modules.hersummon;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredItem;

/** Original visual-only props and authored MCA skin markers. The server contract owns finite consumable effects. */
public final class HerSummonModels {
    public static final String SKIN="tensura_hearthwright:textures/entity/her_summon/jinkyung.png";
    public static final ResourceLocation SKIN_ID=ResourceLocation.parse(SKIN);
    public static final String MAINA_SKIN="tensura_hearthwright:textures/entity/her_summon/maina.png";
    public static final ResourceLocation MAINA_SKIN_ID=ResourceLocation.parse(MAINA_SKIN);
    public static String skin(int stage){return stage<=1?SKIN:"tensura_hearthwright:textures/entity/her_summon/jinkyung_stage_"+Math.min(HerSummonContract.MAX_TIER,stage)+".png";}
    public static int stage(String skin){for(int i=1;i<=HerSummonContract.MAX_TIER;i++)if(skin(i).equals(skin))return i;return 0;}
    public static boolean isJinkyung(String skin){return stage(skin)>0;}
    public static boolean isMaina(String skin){return MAINA_SKIN.equals(skin);}
    public static boolean isAuthoredSkin(String skin){return isJinkyung(skin)||isMaina(skin);}
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(TensuraHearthwrightMod.MOD_ID);
    private static DeferredItem<Item> model(String id){return ITEMS.register("her_summon_"+id,()->new Item(new Item.Properties().stacksTo(1)));}
    public static final DeferredItem<Item> LASER=model("laser_pointer"),LIGHTER=model("lighter"),BANDAGE=model("bandage"),KIT=model("pharmacy_kit"),SPRAY=model("spray"),MOUSE=model("mouse_battery"),COIL=model("mosquito_coil"),TONIC=model("energy_tonic"),MAINA_WAND=model("maina_wand");
    public static void register(IEventBus bus){ITEMS.register(bus);}
    public static ItemStack visual(HerSummonContract.EarthItem item){
        return new ItemStack(switch(item){case LASER_POINTER->LASER.get();case LIGHTER->LIGHTER.get();case BANDAGE->BANDAGE.get();case PHARMACY_KIT->KIT.get();case SPRAY->SPRAY.get();case BATTERY_MOUSE->MOUSE.get();case MOSQUITO_COIL->COIL.get();case ENERGY_TONIC->TONIC.get();});
    }
    private HerSummonModels(){}
}
