package dev.yucktheslime.tensurahearthwright.modules.dragon.attack;

import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.TrueDragonEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/**
 * Where wild True Dragons fight, the land shows it: burnt, frozen, torn up or bare. Only grass, dirt, sand, bare stone, plants, leaves and water
 * under the open sky change. Never near a village, never anything that looks built, never by a bonded dragon, and only with mobGriefing on.
 * When two dragons fight each other the ground also breaks open. A Chaos dragon in such a fight breaks anything, villages too.
 */
public final class ScarredLand {
    private ScarredLand() {}

    private static final TagKey<Block> KEEP = BlockTags.WITHER_IMMUNE;

    public static boolean isChaos(TrueDragonEntity dragon) { return "chaos".equals(dragon.getSpecies()); }

    /** Fighting another dragon, ours or one of Ice and Fire's. */
    private static boolean fightsDragon(TrueDragonEntity dragon) {
        LivingEntity foe = dragon.getTarget();
        if (foe == null) return false;
        if (foe instanceof TrueDragonEntity) return true;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(foe.getType());
        return id.getNamespace().equals("iceandfire") && id.getPath().endsWith("_dragon");
    }

    private static boolean careless(TrueDragonEntity dragon) { return isChaos(dragon) && fightsDragon(dragon); }

    /** A loaded place without a village near it, or null when there is no village here (or nowhere better to go). */
    public static Vec3 awayFromVillage(ServerLevel level, Vec3 from) {
        if (!level.isCloseToVillage(BlockPos.containing(from), 4)) return null;
        for (int far = 64; far <= 128; far += 32) for (int i = 0; i < 12; i++) {
            double turn = i * Math.PI / 6;
            BlockPos there = BlockPos.containing(from.x + Math.cos(turn) * far, from.y, from.z + Math.sin(turn) * far);
            if (level.hasChunkAt(there) && !level.isCloseToVillage(there, 4)) return Vec3.atCenterOf(there);
        }
        return null;
    }

    /** Dragon against dragon: a crater. Chests and other blocks that hold something always stay, and so does what a Wither can't break. */
    public static void wreck(ServerLevel level, TrueDragonEntity dragon, Vec3 where, int radius) {
        if (!SuperPatchConfig.DRAGON_FIGHTS_BREAK_BLOCKS.get() || !fightsDragon(dragon) || dragon.isPactBound() || dragon.isHumanoidForm() || !EventHooks.canEntityGrief(level, dragon)) return;
        BlockPos middle = BlockPos.containing(where);
        boolean careless = careless(dragon);
        if (!level.hasChunksAt(middle.offset(-radius, 0, -radius), middle.offset(radius, 0, radius)) || !careless && level.isCloseToVillage(middle, 3)) return;
        RandomSource dice = dragon.getRandom();
        int thrown = 0;
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            double flat = Math.sqrt(dx * dx + dz * dz) / radius;
            if (flat > 1) continue;
            int x = middle.getX() + dx, z = middle.getZ() + dz;
            // Others never dig under something that looks built.
            if (!careless && !natural(level.getBlockState(new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z)))) continue;
            int up = (int) Math.round(radius * Math.sqrt(1 - flat * flat)), down = Math.max(0, up / 2);
            for (int dy = up; dy >= -down; dy--) {
                BlockPos at = new BlockPos(x, middle.getY() + dy, z);
                BlockState old = level.getBlockState(at);
                if (old.isAir() || !old.getFluidState().isEmpty() || old.hasBlockEntity() || old.is(KEEP) || dice.nextDouble() < flat * 0.35) continue;
                float hard = old.getDestroySpeed(level, at);
                if (hard < 0 || hard >= 25 || !careless && !natural(old) || !EventHooks.onEntityDestroyBlock(dragon, at, old)) continue;
                if (thrown < 5 && old.isCollisionShapeFullBlock(level, at) && dice.nextInt(12) == 0) {
                    FallingBlockEntity rock = FallingBlockEntity.fall(level, at, old);
                    rock.dropItem = false;
                    rock.setDeltaMovement(dx * 0.08, 0.55 + dice.nextDouble() * 0.35, dz * 0.08);
                    rock.hurtMarked = true;
                    thrown++;
                } else level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        level.playSound(null, middle, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.5f, 0.7f);
        level.sendParticles(ParticleTypes.EXPLOSION, where.x, where.y + 1, where.z, 6, radius * 0.4, 1, radius * 0.4, 0);
    }

    /** Land nobody built on: natural, far from villages, nothing that holds something and nothing a Wither can't break. */
    public static boolean wild(ServerLevel level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        if (s.isAir() || !s.getFluidState().isEmpty() || s.hasBlockEntity() || s.is(KEEP) || !natural(s) || level.isCloseToVillage(at, 3)) return false;
        float hard = s.getDestroySpeed(level, at);
        return hard >= 0 && hard < 25;
    }

    private static boolean natural(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.GRAVEL) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.SNOW)
            || s.is(BlockTags.LEAVES) || s.is(BlockTags.ICE) || s.canBeReplaced();
    }

    public static void at(ServerLevel level, TrueDragonEntity dragon, Vec3 where, int radius) {
        if (!SuperPatchConfig.DRAGON_FIGHTS_SCAR_LAND.get() || dragon.isPactBound() || dragon.isHumanoidForm() || !EventHooks.canEntityGrief(level, dragon)) return;
        BlockPos middle = BlockPos.containing(where);
        if (!level.hasChunksAt(middle.offset(-radius, 0, -radius), middle.offset(radius, 0, radius)) || level.isCloseToVillage(middle, 3) && !careless(dragon)) return;
        RandomSource dice = dragon.getRandom();
        String kind = dragon.getSpecies();
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            double far = Math.sqrt(dx * dx + dz * dz) / radius;
            if (far > 1 || dice.nextDouble() < far * 0.9) continue; // thins out towards the edge
            int x = middle.getX() + dx, z = middle.getZ() + dz;
            for (int y = middle.getY() + 1; y < middle.getY() + 9; y++) {
                BlockPos up = new BlockPos(x, y, z);
                BlockState leaves = level.getBlockState(up);
                if (leaves.is(BlockTags.LEAVES) && leaves.getOptionalValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT).map(p -> !p).orElse(true)) level.removeBlock(up, false);
            }
            BlockPos ground = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
            if (Math.abs(ground.getY() - middle.getY()) > 6 || !level.canSeeSky(ground.above())) continue;
            BlockState old = level.getBlockState(ground), next = scar(kind, old, dice);
            // Stone only on a real mountain: a floor, a wall or a roof has something else under it.
            if (old.is(BlockTags.BASE_STONE_OVERWORLD) && !(level.getBlockState(ground.below()).is(BlockTags.BASE_STONE_OVERWORLD) && level.getBlockState(ground.below(2)).is(BlockTags.BASE_STONE_OVERWORLD) && level.getBlockState(ground.below(3)).is(BlockTags.BASE_STONE_OVERWORLD))) continue;
            BlockState plant = level.getBlockState(ground.above());
            boolean clear = plant.isAir();
            if (next != null && !clear && plant.canBeReplaced() && plant.getFluidState().isEmpty()) { level.removeBlock(ground.above(), false); clear = true; }
            if (next != null && next != old) level.setBlockAndUpdate(ground, next);
            if (clear && next != null) dress(level, kind, ground.above(), dice);
        }
    }

    /** What this ground turns into, or null when it must stay. */
    private static BlockState scar(String kind, BlockState old, RandomSource dice) {
        boolean water = old.is(Blocks.WATER), sand = old.is(BlockTags.SAND), soft = old.is(BlockTags.DIRT), stone = old.is(Blocks.STONE) || old.is(Blocks.DEEPSLATE);
        if (!water && !sand && !soft && !stone) return null;
        if (water) return kind.equals("frost") ? Blocks.FROSTED_ICE.defaultBlockState() : null;
        return switch (kind) {
            case "scorch" -> stone ? (dice.nextInt(4) == 0 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE).defaultBlockState() : sand && dice.nextInt(3) == 0 ? Blocks.GLASS.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
            case "frost" -> dice.nextInt(3) == 0 ? Blocks.PACKED_ICE.defaultBlockState() : Blocks.SNOW_BLOCK.defaultBlockState();
            case "storm" -> sand ? Blocks.GLASS.defaultBlockState() : stone ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
            case "chaos" -> (dice.nextInt(5) == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.END_STONE).defaultBlockState();
            case "elemental_earth", "elemental" -> (dice.nextInt(3) == 0 ? Blocks.TUFF : Blocks.COBBLESTONE).defaultBlockState();
            case "elemental_water" -> sand || stone ? old : Blocks.MUD.defaultBlockState();
            default -> soft ? Blocks.DIRT.defaultBlockState() : old; // wind and sky blow the green away
        };
    }

    private static void dress(ServerLevel level, String kind, BlockPos air, RandomSource dice) {
        if (kind.equals("scorch") && dice.nextInt(14) == 0) level.setBlockAndUpdate(air, BaseFireBlock.getState(level, air));
        else if (kind.equals("frost") && dice.nextInt(3) == 0 && Blocks.SNOW.defaultBlockState().canSurvive(level, air)) level.setBlockAndUpdate(air, Blocks.SNOW.defaultBlockState());
    }
}
