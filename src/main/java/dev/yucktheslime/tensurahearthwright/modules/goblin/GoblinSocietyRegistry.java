package dev.yucktheslime.tensurahearthwright.modules.goblin;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers all v0.6.2 Tensura Goblin Society blocks, block entities, items, and spawn eggs.
 */
public final class GoblinSocietyRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TensuraHearthwrightMod.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TensuraHearthwrightMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TensuraHearthwrightMod.MOD_ID);

    // Blocks
    public static final DeferredBlock<StrawCradleBlock> STRAW_CRADLE_BLOCK = BLOCKS.register(
        "straw_cradle",
        () -> new StrawCradleBlock(BlockBehaviour.Properties.of().strength(0.6f).sound(SoundType.GRASS).noOcclusion())
    );

    public static final DeferredBlock<MissingPersonPosterBlock> MISSING_PERSON_POSTER_BLOCK = BLOCKS.register(
        "missing_person_poster",
        () -> new MissingPersonPosterBlock(BlockBehaviour.Properties.of().strength(0.5f).sound(SoundType.WOOD).noOcclusion())
    );

    // Block Entities
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StrawCradleBlockEntity>> STRAW_CRADLE_BE =
        BLOCK_ENTITIES.register(
            "straw_cradle",
            () -> BlockEntityType.Builder.of(StrawCradleBlockEntity::new, STRAW_CRADLE_BLOCK.get()).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MissingPersonPosterBlockEntity>> MISSING_PERSON_POSTER_BE =
        BLOCK_ENTITIES.register(
            "missing_person_poster",
            () -> BlockEntityType.Builder.of(MissingPersonPosterBlockEntity::new, MISSING_PERSON_POSTER_BLOCK.get()).build(null)
        );

    // Items
    public static final DeferredItem<Item> ROYAL_GOBLIN_BLOOD = ITEMS.register(
        "royal_goblin_blood",
        () -> new Item(new Item.Properties().stacksTo(16))
    );

    public static final DeferredItem<Item> GOBLIN_KINGS_SCEPTER = ITEMS.register(
        "goblin_kings_scepter",
        () -> new GoblinKingsScepterItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<Item> GOBLIN_BABY = ITEMS.register(
        "goblin_baby",
        () -> new GoblinBabyItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<Item> RESCUE_ORDER = ITEMS.register(
        "rescue_order",
        () -> new RescueOrderItem(new Item.Properties().stacksTo(16))
    );

    public static final DeferredItem<BlockItem> STRAW_CRADLE_ITEM = ITEMS.register(
        "straw_cradle",
        () -> new BlockItem(STRAW_CRADLE_BLOCK.get(), new Item.Properties())
    );

    public static final DeferredItem<BlockItem> MISSING_PERSON_POSTER_ITEM = ITEMS.register(
        "missing_person_poster",
        () -> new MissingPersonPosterItem(MISSING_PERSON_POSTER_BLOCK.get(), new Item.Properties().stacksTo(1))
    );

    private GoblinSocietyRegistry() {}

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        modEventBus.addListener(GoblinSocietyRegistry::addCreative);
    }

    private static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES || event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(ROYAL_GOBLIN_BLOOD.get());
            event.accept(GOBLIN_KINGS_SCEPTER.get());
            event.accept(GOBLIN_BABY.get());
            event.accept(RESCUE_ORDER.get());
            event.accept(STRAW_CRADLE_ITEM.get());
            event.accept(MISSING_PERSON_POSTER_ITEM.get());
        }
    }

    /**
     * Goblin King's Scepter: right-click a player-allied Goblin to crown them as a Goblin King.
     */
    public static final class GoblinKingsScepterItem extends Item {
        public GoblinKingsScepterItem(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
            if (target instanceof Mob nativeGoblin && TensuraGoblinAccess.isTensuraGoblin(nativeGoblin)) {
                // v0.6.3: crown the player's own allied native Tensura goblin/hobgoblin as Goblin King.
                if (player.level().isClientSide) return InteractionResult.SUCCESS;
                if (NativeTensuraGoblinSociety.crownNativeGoblin(nativeGoblin, player)) {
                    if (!player.getAbilities().instabuild) stack.shrink(1);
                    player.displayClientMessage(Component.literal("Crowned " + nativeGoblin.getDisplayName().getString()
                        + " as your allied Goblin King!").withStyle(ChatFormatting.GOLD), false);
                    return InteractionResult.CONSUME;
                }
                player.displayClientMessage(Component.literal("The Goblin King's Scepter can only crown one of your own allied goblins (not already a King).")
                    .withStyle(ChatFormatting.RED), true);
                return InteractionResult.FAIL;
            }
            // v0.6.5: legacy custom Hearthwright goblin crowning removed; only native Tensura goblins can be crowned.
            return InteractionResult.PASS;
        }
    }

    /**
     * Adoptable Goblin Baby item: right-click ground to raise a loyal player-allied Common Goblin.
     */
    public static final class GoblinBabyItem extends Item {
        public GoblinBabyItem(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            if (level.isClientSide) return InteractionResult.SUCCESS;
            if (!(level instanceof ServerLevel sl)) return InteractionResult.PASS;
            Player player = context.getPlayer();
            BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
            // v0.6.3: raise a native Tensura goblin instead of a Hearthwright custom goblin.
            if (TensuraGoblinAccess.isTensuraAvailable()) {
                Mob raised = NativeTensuraGoblinSociety.raiseNativeGoblin(sl, pos, player);
                if (raised == null) return InteractionResult.FAIL;
                if (player != null && !player.getAbilities().instabuild) context.getItemInHand().shrink(1);
                if (player != null) {
                    player.displayClientMessage(Component.literal("Raised a loyal allied Goblin! Use a Goblin King's Scepter to crown them.")
                        .withStyle(ChatFormatting.GREEN), true);
                }
                return InteractionResult.CONSUME;
            }
            return InteractionResult.FAIL; // never spawn Hearthwright custom goblins
        }
    }

    /**
     * Rescue Order item: use on a placed Missing Person Poster OR right-click while holding/carrying a Poster item.
     */
    public static final class RescueOrderItem extends Item {
        public RescueOrderItem(Properties properties) {
            super(properties);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack orderStack = player.getItemInHand(hand);
            if (level.isClientSide) return InteractionResultHolder.success(orderStack);
            if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
                return InteractionResultHolder.pass(orderStack);
            }

            // Look for a Missing Person Poster item in offhand or inventory
            ItemStack posterStack = findPosterInInventory(player);
            if (posterStack.isEmpty()) {
                player.displayClientMessage(
                    Component.literal("Use this Rescue Order on a Missing Person Poster block, or carry a Missing Person Poster item.")
                        .withStyle(ChatFormatting.YELLOW),
                    true
                );
                return InteractionResultHolder.pass(orderStack);
            }

            MissingPersonData data = posterStack.get(ModDataComponents.MISSING_PERSON.get());
            GoblinSocietyRules.RescueOrderOutcome outcome = GoblinKidnappingService.executeRescueOrder(
                sl, sp, player.blockPosition().offset(1, 0, 0), data
            );
            if (outcome == GoblinSocietyRules.RescueOrderOutcome.RESCUED) {
                posterStack.set(ModDataComponents.MISSING_PERSON.get(), data.markRescued());
                if (!player.getAbilities().instabuild) {
                    orderStack.shrink(1);
                }
                return InteractionResultHolder.consume(orderStack);
            }
            return InteractionResultHolder.fail(orderStack);
        }

        private static ItemStack findPosterInInventory(Player player) {
            if (player.getOffhandItem().is(MISSING_PERSON_POSTER_ITEM.get())) {
                return player.getOffhandItem();
            }
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack s = player.getInventory().getItem(i);
                if (s.is(MISSING_PERSON_POSTER_ITEM.get())) {
                    MissingPersonData d = s.get(ModDataComponents.MISSING_PERSON.get());
                    if (d != null && d.isValid() && !d.rescued()) {
                        return s;
                    }
                }
            }
            return ItemStack.EMPTY;
        }
    }

    /**
     * BlockItem for MissingPersonPosterBlock that copies its MissingPersonData component onto the placed BlockEntity.
     */
    public static final class MissingPersonPosterItem extends BlockItem {
        public MissingPersonPosterItem(Block block, Properties properties) {
            super(block, properties);
        }

        @Override
        protected boolean updateCustomBlockEntityTag(BlockPos pos, Level level, Player player, ItemStack stack, net.minecraft.world.level.block.state.BlockState state) {
            boolean result = super.updateCustomBlockEntityTag(pos, level, player, stack, state);
            MissingPersonData data = stack.get(ModDataComponents.MISSING_PERSON.get());
            if (data != null && data.isValid()) {
                BlockEntity be = level.getBlockEntity(pos);
                if (be instanceof MissingPersonPosterBlockEntity posterBe) {
                    posterBe.setMissingPerson(data);
                }
            }
            return result;
        }
    }
}
