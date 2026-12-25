package dev.yucktheslime.tensurahearthwright.modules.chaos;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.HollowDragonEggEntity;
import dev.yucktheslime.tensurahearthwright.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Chaos Dragon Egg ritual. Slay three strong bosses (anything with a boss bar) near an Ender Dragon Egg. The egg can be carried,
 * lie on the ground, sit in a chest or stand in the world. A placed egg wakes after the third boss. Any other egg wakes
 * as soon as it is placed. The result is the existing Chaos Dragon Egg: a {@link HollowDragonEggEntity} with element chaos.
 */
public final class ChaosDragonEggRitualHandler {
    private record Waking(ServerLevel level, BlockPos pos, UUID keeper) {}

    private static final List<Waking> WAKING = new ArrayList<>();
    private static final Map<Class<?>, List<Field>> BOSS_BAR_FIELDS = new ConcurrentHashMap<>();

    private ChaosDragonEggRitualHandler() {}

    public static boolean enabled() {
        try { return SuperPatchConfig.CHAOS_RITUAL_ENABLED.get(); } catch (Throwable t) { return true; }
    }

    public static boolean isDragonEgg(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.is(Items.DRAGON_EGG);
    }

    /** Bosses this egg item has absorbed so far. */
    public static int bossesOf(ItemStack stack) {
        if (!isDragonEgg(stack)) return 0;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0 : Math.max(0, data.copyTag().getInt(ChaosRitualRules.KEY_BOSSES));
    }

    private static void setBosses(ItemStack stack, int bosses) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(ChaosRitualRules.KEY_BOSSES, bosses));
    }

    /** True if the entity owns a boss bar. Works for modded bosses too, since a boss bar is always a BossEvent. */
    static boolean hasBossBar(LivingEntity entity) {
        for (Field field : BOSS_BAR_FIELDS.computeIfAbsent(entity.getClass(), ChaosDragonEggRitualHandler::bossBarFields)) {
            try {
                if (field.get(entity) != null) return true;
            } catch (ReflectiveOperationException ignored) {
                // Not readable: fall back to the known list in ChaosRitualRules.
            }
        }
        return false;
    }

    private static List<Field> bossBarFields(Class<?> type) {
        List<Field> out = new ArrayList<>();
        for (Class<?> c = type; c != null && c != LivingEntity.class; c = c.getSuperclass()) {
            try {
                for (Field f : c.getDeclaredFields()) {
                    if (!Modifier.isStatic(f.getModifiers()) && BossEvent.class.isAssignableFrom(f.getType()) && f.trySetAccessible()) out.add(f);
                }
            } catch (LinkageError ignored) {
                // An optional mod class is missing.
            }
        }
        return List.copyOf(out);
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity boss = event.getEntity();
        if (event.isCanceled() || !enabled() || !(boss.level() instanceof ServerLevel level)) return;
        if (!ChaosRitualRules.isStrongBoss(BuiltInRegistries.ENTITY_TYPE.getKey(boss.getType()).toString(),
                boss instanceof Player, boss.getMaxHealth(), hasBossBar(boss))) return;
        ServerPlayer slayer = event.getSource().getEntity() instanceof ServerPlayer p ? p
                : boss.getKillCredit() instanceof ServerPlayer q ? q : null;
        if (slayer == null) return;
        absorb(level, boss.position(), slayer);
    }

    private static void absorb(ServerLevel level, net.minecraft.world.phys.Vec3 at, ServerPlayer slayer) {
        double reach = ChaosRitualRules.RADIUS, reachSqr = reach * reach;
        int best = 0;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(at) <= reachSqr) best = Math.max(best, absorbInto(player.getInventory()));
        }
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(at, reach * 2, reach * 2, reach * 2))) {
            ItemStack stack = item.getItem().copy(); // a changed copy is needed for the client to notice
            int n = absorbInto(stack);
            if (n > 0) { item.setItem(stack); best = Math.max(best, n); }
        }
        int cx = BlockPos.containing(at).getX() >> 4, cz = BlockPos.containing(at).getZ() >> 4, r = (int) Math.ceil(reach / 16.0);
        ChaosPlacedEggs placed = ChaosPlacedEggs.get(level);
        for (int x = cx - r; x <= cx + r; x++) {
            for (int z = cz - r; z <= cz + r; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockEntity be : List.copyOf(chunk.getBlockEntities().values())) {
                    if (be instanceof Container box && be.getBlockPos().distToCenterSqr(at) <= reachSqr) {
                        int n = absorbInto(box);
                        if (n > 0) { be.setChanged(); best = Math.max(best, n); }
                    }
                }
                for (BlockPos pos : eggBlocks(chunk)) {
                    if (pos.distToCenterSqr(at) > reachSqr) continue;
                    int n = ChaosRitualRules.addBoss(placed.countAt(pos, p -> !level.isLoaded(p) || level.getBlockState(p).is(Blocks.DRAGON_EGG)));
                    placed.set(pos, n);
                    best = Math.max(best, n);
                    if (ChaosRitualRules.isReady(n)) WAKING.add(new Waking(level, pos, slayer.getUUID()));
                    else level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 40, 0.4, 0.5, 0.4, 0.05);
                }
            }
        }
        if (best <= 0) return;
        slayer.displayClientMessage(Component.literal(ChaosRitualRules.isReady(best)
                ? "The Ender Dragon Egg is full of chaos. It wakes where it stands."
                : "The boss's chaos sinks into the Ender Dragon Egg (" + best + " / " + ChaosRitualRules.BOSSES_REQUIRED + ")")
            .withStyle(ChatFormatting.DARK_PURPLE), true);
        level.playSound(null, slayer.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 0.5f);
    }

    private static int absorbInto(Container box) {
        int best = 0;
        for (int i = 0; i < box.getContainerSize(); i++) {
            int n = absorbInto(box.getItem(i));
            if (n > 0) best = Math.max(best, n);
        }
        if (best > 0) box.setChanged();
        return best;
    }

    /** Returns the new count, or 0 if this is not a dragon egg. */
    private static int absorbInto(ItemStack stack) {
        if (!isDragonEgg(stack)) return 0;
        int n = ChaosRitualRules.addBoss(bossesOf(stack));
        setBosses(stack, n);
        return n;
    }

    /** Skips every chunk section that has no dragon egg in its palette, so this stays cheap. */
    private static List<BlockPos> eggBlocks(LevelChunk chunk) {
        List<BlockPos> out = new ArrayList<>();
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section == null || section.hasOnlyAir() || !section.maybeHas(s -> s.is(Blocks.DRAGON_EGG))) continue;
            int x0 = chunk.getPos().getMinBlockX(), y0 = chunk.getSectionYFromSectionIndex(i) << 4, z0 = chunk.getPos().getMinBlockZ();
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                if (section.getBlockState(x, y, z).is(Blocks.DRAGON_EGG)) out.add(new BlockPos(x0 + x, y0 + y, z0 + z));
            }
        }
        return out;
    }

    @SubscribeEvent
    public static void onEggPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled() || !enabled() || !event.getPlacedBlock().is(Blocks.DRAGON_EGG)) return;
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ServerPlayer player)) return;
        // the main hand places first, so the offhand egg only counts when the main hand holds none
        int bosses = bossesOf(isDragonEgg(player.getMainHandItem()) ? player.getMainHandItem() : player.getOffhandItem());
        if (bosses <= 0) return;
        BlockPos pos = event.getPos().immutable();
        ChaosPlacedEggs.get(level).set(pos, bosses);
        if (ChaosRitualRules.isReady(bosses)) WAKING.add(new Waking(level, pos, player.getUUID()));
    }

    /** A placed egg that breaks into an item, for example by falling on a torch, keeps its bosses. */
    @SubscribeEvent
    public static void onEggDropped(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ItemEntity item)) return;
        if (!isDragonEgg(item.getItem()) || bossesOf(item.getItem()) > 0) return;
        int n = ChaosPlacedEggs.get(level).takeLost(item.blockPosition(), 2, p -> !level.isLoaded(p) || level.getBlockState(p).is(Blocks.DRAGON_EGG));
        if (n > 0) setBosses(item.getItem(), n);
    }

    /** Waking waits for the end of the tick, when the placed block has settled. */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (WAKING.isEmpty()) return;
        List<Waking> now = List.copyOf(WAKING);
        WAKING.clear();
        for (Waking w : now) {
            if (w.level().getBlockState(w.pos()).is(Blocks.DRAGON_EGG)) awaken(w.level(), w.pos(), w.keeper());
        }
    }

    /** Replaces the placed Ender Dragon Egg with the Chaos Dragon Egg on the same spot. */
    static HollowDragonEggEntity awaken(ServerLevel level, BlockPos pos, UUID keeper) {
        HollowDragonEggEntity egg = ModEntities.HOLLOW_DRAGON_EGG.get().create(level);
        if (egg == null) return null;
        ChaosPlacedEggs.get(level).remove(pos);
        level.removeBlock(pos, false);
        egg.configureElement("chaos", keeper);
        egg.markRitualChaosEgg();
        egg.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0f, 0.0f);
        level.addFreshEntity(egg);
        if (level.getServer().getPlayerList().getPlayer(keeper) instanceof ServerPlayer player) {
            player.sendSystemMessage(Component.literal("The chaos of three fallen bosses fills the egg... it awakens as a Chaos Dragon Egg!")
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
        }
        level.playSound(null, pos, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.35f, 0.6f);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0f, 0.5f);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, egg.getX(), egg.getY() + 0.6, egg.getZ(), 80, 0.5, 0.6, 0.5, 0.08);
        level.sendParticles(ParticleTypes.DRAGON_BREATH, egg.getX(), egg.getY() + 0.6, egg.getZ(), 40, 0.4, 0.5, 0.4, 0.02);
        TensuraHearthwrightMod.LOGGER.info("[Tensura Hearthwright] Chaos Dragon Egg awakened at {} for {}", pos, keeper);
        return egg;
    }
}
