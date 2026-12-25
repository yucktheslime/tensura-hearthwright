package dev.yucktheslime.tensurahearthwright.modules.goblin;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Forest Goblin Camp Straw Cradle block holding an adoptable Goblin Baby.
 */
public class StrawCradleBlock extends Block implements EntityBlock {
    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 8.0, 14.0);

    public StrawCradleBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StrawCradleBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof StrawCradleBlockEntity cradle) {
            if (cradle.hasGoblinBaby()) {
                cradle.setHasGoblinBaby(false);
                ItemStack baby = new ItemStack(GoblinSocietyRegistry.GOBLIN_BABY.get());
                if (!player.getInventory().add(baby)) {
                    player.drop(baby, false);
                }
                level.playSound(null, pos, SoundEvents.VILLAGER_YES, SoundSource.BLOCKS, 0.9f, 1.4f);
                player.displayClientMessage(
                    Component.literal("Adopted a Goblin Baby from the Straw Cradle! Right-click ground to raise an allied Goblin.")
                        .withStyle(ChatFormatting.GREEN),
                    true
                );
                return InteractionResult.CONSUME;
            } else {
                player.displayClientMessage(
                    Component.literal("This Straw Cradle is empty.").withStyle(ChatFormatting.GRAY),
                    true
                );
            }
        }
        return InteractionResult.PASS;
    }
}
