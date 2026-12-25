package dev.yucktheslime.tensurahearthwright.modules.dragon.growth;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.entity.dragon.HollowDragonEggEntity;
import dev.yucktheslime.tensurahearthwright.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.LinkedHashMap;
import java.util.Map;

/** Wind, Earth, Sky and Water True Dragon eggs. Placing one starts it hatching, and the baby belongs to whoever placed it. */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class DragonEggItem extends Item {
    private static final Map<String, DragonEggItem> ITEMS = new LinkedHashMap<>();
    private final String element;

    private DragonEggItem(String element) {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
        this.element = element;
    }

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        event.register(Registries.ITEM, helper -> {
            for (String e : new String[] {"elemental_wind", "elemental_earth", "elemental_sky", "elemental_water"}) {
                DragonEggItem item = new DragonEggItem(e);
                ITEMS.put(e, item);
                helper.register(ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, e.substring(10) + "_dragon_egg"), item);
            }
        });
    }

    /** The egg item for this element, or null when it has none. */
    static DragonEggItem of(String element) { return ITEMS.get(element); }

    @SubscribeEvent
    public static void onCreativeTab(BuildCreativeModeTabContentsEvent event) {
        // our own tab, whatever it is called
        if (event.getTabKey().location().getNamespace().equals(TensuraHearthwrightMod.MOD_ID)) ITEMS.values().forEach(event::accept);
    }

    @Override
    public Component getName(ItemStack stack) { return Component.literal(DragonElements.title(element) + " Dragon Egg"); }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        HollowDragonEggEntity egg = ModEntities.HOLLOW_DRAGON_EGG.get().create(level);
        if (egg == null) return InteractionResult.FAIL;
        egg.configureElement(element, context.getPlayer() == null ? null : context.getPlayer().getUUID());
        DragonEggPickup.restore(context.getItemInHand(), egg);
        egg.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, context.getRotation(), 0f);
        if (!level.noCollision(egg) || !level.addFreshEntity(egg)) return InteractionResult.FAIL;
        level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 1f, 0.7f);
        if (context.getPlayer() == null || !context.getPlayer().hasInfiniteMaterials()) context.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }
}
