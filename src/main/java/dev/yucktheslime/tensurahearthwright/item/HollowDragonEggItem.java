package dev.yucktheslime.tensurahearthwright.item;

import dev.yucktheslime.tensurahearthwright.entity.dragon.HollowDragonEggEntity;
import dev.yucktheslime.tensurahearthwright.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

import java.util.List;
import java.util.UUID;

/**
 * Placeable inventory item for Faceted Hollow Dragon Eggs (storm, frost, scorch, elemental, chaos).
 * Right-click on any block to place the incubating HollowDragonEggEntity in-world without commands.
 * When placed by a player, a Chaos egg is marked as a ritual Chaos egg so it hatches into a growing Chaos baby.
 */
public final class HollowDragonEggItem extends Item {
    private final String elementId;

    public HollowDragonEggItem(String elementId, Properties properties) {
        super(properties);
        this.elementId = elementId;
    }

    public String getElementId() {
        return elementId;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(level instanceof ServerLevel sl)) {
            return InteractionResult.SUCCESS;
        }
        ItemStack stack = context.getItemInHand();
        BlockPos clickedPos = context.getClickedPos();
        Direction face = context.getClickedFace();
        BlockState state = level.getBlockState(clickedPos);
        BlockPos spawnPos = state.getCollisionShape(level, clickedPos).isEmpty()
            ? clickedPos
            : clickedPos.relative(face);

        HollowDragonEggEntity egg = ModEntities.HOLLOW_DRAGON_EGG.get().create(sl);
        if (egg == null) {
            return InteractionResult.FAIL;
        }

        Player player = context.getPlayer();
        UUID keeper = player != null ? player.getUUID() : null;
        float yaw = player != null ? (player.getYRot() + 180.0f) % 360.0f : 0.0f;

        egg.configureElement(elementId, keeper);
        if ("chaos".equals(elementId)) {
            egg.markRitualChaosEgg();
        }
        dev.yucktheslime.tensurahearthwright.modules.dragon.growth.DragonEggPickup.restore(stack, egg);
        egg.setPersistenceRequired();
        egg.moveTo(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, yaw, 0.0f);
        sl.addFreshEntity(egg);

        sl.playSound(null, spawnPos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 1.0f, 0.85f);
        sl.gameEvent(player, GameEvent.ENTITY_PLACE, spawnPos);
        if (player == null || !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if ("chaos".equals(elementId)) {
            tooltip.add(Component.translatable("tooltip.tensura_hearthwright.place_hollow_chaos_egg")
                .withStyle(ChatFormatting.DARK_PURPLE));
        } else {
            tooltip.add(Component.translatable("tooltip.tensura_hearthwright.place_hollow_egg")
                .withStyle(ChatFormatting.GRAY));
        }
    }
}
