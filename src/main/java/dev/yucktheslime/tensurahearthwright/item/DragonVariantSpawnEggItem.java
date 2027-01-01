package dev.yucktheslime.tensurahearthwright.item;

import dev.yucktheslime.tensurahearthwright.entity.dragon.DragonHatchlingEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.SecondaryDragonEntity;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import dev.yucktheslime.tensurahearthwright.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

import java.util.List;
import java.util.UUID;

/**
 * Per-variant Dragon Spawn Egg for True Dragons, Secondary Dragons (Drakes/Wyverns), and Dragon Hatchlings.
 * Supports right-click block placement and dispenser spawning while keeping ChaosNaturalSpawnGuard 100% intact.
 */
public final class DragonVariantSpawnEggItem extends Item {
    public enum Kind {
        TRUE_DRAGON,
        SECONDARY_DRAGON,
        HATCHLING
    }

    private final Kind kind;
    private final String variantId;

    public DragonVariantSpawnEggItem(Kind kind, String variantId, Properties properties) {
        super(properties);
        this.kind = kind;
        this.variantId = variantId;
    }

    public Kind getKind() {
        return kind;
    }

    public String getVariantId() {
        return variantId;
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

        Player player = context.getPlayer();
        float yaw = player != null ? (player.getYRot() + 180.0f) % 360.0f : 0.0f;
        UUID owner = player != null ? player.getUUID() : null;

        if (kind == Kind.TRUE_DRAGON) {
            var seat = dev.yucktheslime.tensurahearthwright.modules.dragon.DragonThrones.takenBy(sl, variantId, null);
            if (seat != null) {
                if (player != null) player.displayClientMessage(Component.literal(seat.name() + " still lives. There can only be one.").withStyle(ChatFormatting.RED), true);
                return InteractionResult.FAIL;
            }
        }
        Entity spawned = spawnVariant(sl, spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, yaw, owner);
        if (spawned == null) {
            return InteractionResult.FAIL;
        }

        sl.playSound(null, spawnPos, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.NEUTRAL, 0.7f, 1.1f);
        sl.gameEvent(player, GameEvent.ENTITY_PLACE, spawnPos);
        if (player == null || !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    public Entity spawnVariant(ServerLevel sl, double x, double y, double z, float yaw, UUID owner) {
        return switch (kind) {
            case TRUE_DRAGON -> {
                TrueDragonEntity td = ModEntities.TRUE_DRAGON.get().create(sl);
                if (td == null) yield null;
                td.configureSpecies(variantId, false);
                td.setPersistenceRequired();
                td.moveTo(x, y, z, yaw, 0.0f);
                // Honor insertion failure, including event cancellation after DragonThrones has
                // already observed this provisional entity. Release only this new UUID's claim.
                if (!sl.addFreshEntity(td)) {
                    dev.yucktheslime.tensurahearthwright.modules.dragon.DragonThrones.leave(sl, td.getUUID());
                    yield null;
                }
                yield td;
            }
            case SECONDARY_DRAGON -> {
                SecondaryDragonEntity sd = ModEntities.SECONDARY_DRAGON.get().create(sl);
                if (sd == null) yield null;
                sd.configureSpecies(variantId);
                sd.setPersistenceRequired();
                sd.moveTo(x, y, z, yaw, 0.0f);
                // Honor the actual insertion result; callers consume only a successfully placed egg.
                yield sl.addFreshEntity(sd) ? sd : null;
            }
            case HATCHLING -> {
                DragonHatchlingEntity h = ModEntities.DRAGON_HATCHLING.get().create(sl);
                if (h == null) yield null;
                h.configureElement(variantId, owner);
                h.setPersistenceRequired();
                h.moveTo(x, y, z, yaw, 0.0f);
                // Honor the actual insertion result; callers consume only a successfully placed egg.
                yield sl.addFreshEntity(h) ? h : null;
            }
        };
    }

    public DefaultDispenseItemBehavior createDispenserBehavior() {
        return new DefaultDispenseItemBehavior() {
            @Override
            protected ItemStack execute(BlockSource source, ItemStack stack) {
                Direction dir = source.state().getValue(DispenserBlock.FACING);
                ServerLevel sl = source.level();
                BlockPos target = source.pos().relative(dir);
                if (kind == Kind.TRUE_DRAGON && dev.yucktheslime.tensurahearthwright.modules.dragon.DragonThrones.takenBy(sl, variantId, null) != null) return stack;
                Entity spawned = spawnVariant(sl, target.getX() + 0.5, target.getY(), target.getZ() + 0.5, dir.toYRot(), null);
                if (spawned != null) {
                    stack.shrink(1);
                    sl.gameEvent(null, GameEvent.ENTITY_PLACE, target);
                }
                return stack;
            }
        };
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (kind == Kind.TRUE_DRAGON && "chaos".equals(variantId)) {
            tooltip.add(Component.translatable("tooltip.tensura_hearthwright.spawn_chaos_testing")
                .withStyle(ChatFormatting.DARK_PURPLE));
        } else {
            tooltip.add(Component.translatable("tooltip.tensura_hearthwright.spawn_dragon")
                .withStyle(ChatFormatting.GRAY));
        }
    }
}
