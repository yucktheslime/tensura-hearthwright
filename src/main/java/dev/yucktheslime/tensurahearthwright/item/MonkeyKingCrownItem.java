package dev.yucktheslime.tensurahearthwright.item;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.List;

/** Actual HEAD equipment, rendered by vanilla/MCA CustomHeadLayer's native 3D item model.
 * Not armor, a cosmetic attachment, a second weapon, or a replacement entity. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class MonkeyKingCrownItem extends Item implements Equipable {
    public static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID,"monkey_king_crown");
    private static MonkeyKingCrownItem instance;
    public MonkeyKingCrownItem(){super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));}
    public static boolean is(ItemStack stack){return stack!=null&&!stack.isEmpty()&&stack.getItem() instanceof MonkeyKingCrownItem;}
    @Override public EquipmentSlot getEquipmentSlot(){return EquipmentSlot.HEAD;}
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand){
        return swapWithEquipmentSlot(this,level,player,hand);
    }
    @Override public Component getName(ItemStack stack){return Component.literal("Monkey King's Golden Circlet");}
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag){
        lines.add(Component.literal("Equip in the head slot.").withStyle(net.minecraft.ChatFormatting.GRAY));
        lines.add(Component.literal("Sneak-right-click your named monkey with this crown and the native Ruyi Jingu Bang to confer regalia.").withStyle(net.minecraft.ChatFormatting.GOLD));
    }
    @SubscribeEvent public static void register(RegisterEvent event){
        event.register(Registries.ITEM,helper->{instance=new MonkeyKingCrownItem();helper.register(ID,instance);});
    }

}
