package dev.yucktheslime.tensurahearthwright.modules.roleplay.web;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryWeb;
import dev.yucktheslime.tensurahearthwright.modules.roleplay.story.StoryWebRules;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;

/** Finds that begin a story: once a player is ready for one, the chests of any mod may hold it. It works on loot, so Lootr's chests count too. */
public final class StoryRelics extends LootModifier {
    private static final String TAG = "hearthwright_relic";
    private static final float CHANCE = 0.12f;
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, TensuraHearthwrightMod.MOD_ID);
    private static final MapCodec<StoryRelics> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, StoryRelics::new));

    public StoryRelics(LootItemCondition[] conditions) { super(conditions); }

    public static void register(IEventBus bus) {
        TYPES.register("story_relics", () -> CODEC);
        TYPES.register(bus);
    }

    @Override public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (!context.getQueriedLootTableId().getPath().contains("chest") || !(context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof ServerPlayer p)) return loot;
        String story = StoryWeb.relicFor(p);
        if (story != null && context.getRandom().nextFloat() < CHANCE) loot.add(make(story));
        return loot;
    }

    public static ItemStack make(String story) {
        StoryWebRules.Relic relic = StoryWeb.rules().of(story).relic();
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(relic.item())).orElse(Items.PAPER));
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG, story);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stack.set(DataComponents.ITEM_NAME, Component.translatable(relic.name()).withStyle(ChatFormatting.LIGHT_PURPLE));
        stack.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable(relic.lore()).withStyle(ChatFormatting.GRAY))));
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        return stack;
    }

    /** The story a find belongs to, or null for every other item. */
    public static String of(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null || !data.contains(TAG) ? null : data.copyTag().getString(TAG);
    }
}
