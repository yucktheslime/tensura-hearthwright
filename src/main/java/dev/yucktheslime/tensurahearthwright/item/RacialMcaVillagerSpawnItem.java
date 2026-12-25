package dev.yucktheslime.tensurahearthwright.item;

import dev.yucktheslime.tensurahearthwright.data.AppearanceGenetics;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearanceData;
import dev.yucktheslime.tensurahearthwright.modules.appearance.RaceColorLockHandler;
import dev.yucktheslime.tensurahearthwright.modules.appearance.RaceHeightLockHandler;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

import java.util.List;

/**
 * Spawns a genuine MCA Reborn villager (mca:male_villager / mca:female_villager, zero custom non-MCA entity)
 * and immediately stamps DescendantTensuraData + ModularAppearanceData for the selected Tensura race,
 * snapping canonical colors, height scale, and client visual sync on tick 0.
 */
public final class RacialMcaVillagerSpawnItem extends Item {
    private static final ResourceLocation MCA_MALE = ResourceLocation.fromNamespaceAndPath("mca", "male_villager");
    private static final ResourceLocation MCA_FEMALE = ResourceLocation.fromNamespaceAndPath("mca", "female_villager");
    private static final ResourceLocation MCA_FALLBACK = ResourceLocation.fromNamespaceAndPath("mca", "villager");

    private final String raceId;

    public RacialMcaVillagerSpawnItem(String raceId, Properties properties) {
        super(properties);
        this.raceId = raceId;
    }

    public String getRaceId() {
        return raceId;
    }

    private static EntityType<?> resolveMcaVillagerType(ServerLevel sl) {
        boolean hasMale = BuiltInRegistries.ENTITY_TYPE.containsKey(MCA_MALE);
        boolean hasFemale = BuiltInRegistries.ENTITY_TYPE.containsKey(MCA_FEMALE);
        if (hasMale && hasFemale) {
            return BuiltInRegistries.ENTITY_TYPE.get(sl.random.nextBoolean() ? MCA_MALE : MCA_FEMALE);
        }
        if (hasMale) return BuiltInRegistries.ENTITY_TYPE.get(MCA_MALE);
        if (hasFemale) return BuiltInRegistries.ENTITY_TYPE.get(MCA_FEMALE);
        if (BuiltInRegistries.ENTITY_TYPE.containsKey(MCA_FALLBACK)) {
            return BuiltInRegistries.ENTITY_TYPE.get(MCA_FALLBACK);
        }
        return null;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(level instanceof ServerLevel sl)) {
            return InteractionResult.SUCCESS;
        }
        Player player = context.getPlayer();
        EntityType<?> villagerType = resolveMcaVillagerType(sl);
        if (villagerType == null) {
            if (player != null) {
                player.displayClientMessage(
                    Component.translatable("message.tensura_hearthwright.mca_required").withStyle(ChatFormatting.RED),
                    true
                );
            }
            return InteractionResult.FAIL;
        }

        BlockPos clickedPos = context.getClickedPos();
        Direction face = context.getClickedFace();
        BlockState state = level.getBlockState(clickedPos);
        BlockPos spawnPos = state.getCollisionShape(level, clickedPos).isEmpty()
            ? clickedPos
            : clickedPos.relative(face);

        Entity entity = villagerType.create(sl);
        if (entity == null) {
            return InteractionResult.FAIL;
        }

        float yaw = player != null ? (player.getYRot() + 180.0f) % 360.0f : 0.0f;
        entity.moveTo(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, yaw, 0.0f);
        if (entity instanceof Mob mob) {
            mob.finalizeSpawn(sl, sl.getCurrentDifficultyAt(spawnPos), MobSpawnType.SPAWN_EGG, null);
        }
        sl.addFreshEntity(entity);

        if (entity instanceof LivingEntity living) {
            long seed = living.getUUID().getMostSignificantBits() ^ living.getUUID().getLeastSignificantBits();
            AppearanceGenetics genetics = AppearanceGenetics.defaultForRace(raceId, seed);
            DescendantTensuraData desc = new DescendantTensuraData(
                true, false, raceId, raceId,
                0.0, 0.0, List.of(),
                false, DescendantTensuraData.LINEAGE_NONE, genetics
            );
            living.setData(ModAttachments.DESCENDANT_TENSURA.get(), desc);

            ModularAppearanceData modApp = ModularAppearanceData.createSeeded(
                raceId, genetics.subtypeId(), genetics.secondarySubtypeId(),
                true, seed, genetics.hairColorRgb(), genetics.accentColorRgb()
            );
            modApp = ModularAppearanceData.enforceBeardGender(living, modApp);
            living.setData(ModAttachments.MODULAR_APPEARANCE.get(), modApp);

            RaceColorLockHandler.refreshOne(living);
            RaceHeightLockHandler.apply(living);
        }

        sl.playSound(null, spawnPos, SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 1.0f, 1.0f);
        sl.gameEvent(player, GameEvent.ENTITY_PLACE, spawnPos);
        ItemStack stack = context.getItemInHand();
        if (player == null || !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.tensura_hearthwright.spawn_mca_villager")
            .withStyle(ChatFormatting.GRAY));
    }
}
