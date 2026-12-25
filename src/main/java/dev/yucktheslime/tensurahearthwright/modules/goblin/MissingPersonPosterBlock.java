package dev.yucktheslime.tensurahearthwright.modules.goblin;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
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
 * Missing Person Poster block left behind when a Goblin Leader escapes with a captive.
 * Right-click to inspect missing villager details; right-click with a Rescue Order to recover them.
 */
public class MissingPersonPosterBlock extends Block implements EntityBlock {
    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 14.0, 14.0);

    public MissingPersonPosterBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MissingPersonPosterBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult
    ) {
        if (!stack.is(GoblinSocietyRegistry.RESCUE_ORDER.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof MissingPersonPosterBlockEntity posterBe && level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
            MissingPersonData data = posterBe.getMissingPerson();
            GoblinSocietyRules.RescueOrderOutcome outcome = GoblinKidnappingService.executeRescueOrder(sl, sp, pos.above(), data);
            if (outcome == GoblinSocietyRules.RescueOrderOutcome.RESCUED) {
                posterBe.setMissingPerson(data.markRescued());
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                return ItemInteractionResult.CONSUME;
            }
        }
        return ItemInteractionResult.FAIL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof MissingPersonPosterBlockEntity posterBe) {
            MissingPersonData d = posterBe.getMissingPerson();
            if (d != null && d.isValid()) {
                player.displayClientMessage(
                    Component.literal("Missing Person: " + d.name()
                        + " | Gender: " + d.gender()
                        + " | Profession: " + d.profession()
                        + " | Race: " + d.originalRace()
                        + " | Status: " + (d.rescued() ? "Rescued" : "Missing"))
                        .withStyle(d.rescued() ? ChatFormatting.GREEN : ChatFormatting.GOLD),
                    false
                );
                return InteractionResult.CONSUME;
            }
        }
        return InteractionResult.PASS;
    }
}
