package dev.yucktheslime.tensurahearthwright.modules.chaos;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.config.SuperPatchConfig;
import dev.yucktheslime.tensurahearthwright.entity.dragon.HollowDragonEggEntity;
import dev.yucktheslime.tensurahearthwright.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.bus.api.SubscribeEvent;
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
 * The Chaos Dragon Egg. After three bosses (anything with a boss bar) have fallen anywhere in the world, chaos is loose for good: every Ender
 * Dragon Egg becomes a Chaos Dragon Egg as soon as it stands on the ground. It doesn't matter where the egg was before, carried, in a
 * hand, in a chest or already placed. The result is a {@link HollowDragonEggEntity} with element chaos, which can be picked up and moved.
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
        if (!ChaosRitualRules.isBoss(BuiltInRegistries.ENTITY_TYPE.getKey(boss.getType()).toString(), boss instanceof Player, hasBossBar(boss))) return;
        ChaosWorld world = ChaosWorld.get(level.getServer());
        if (world.ready()) return;
        int n = world.add();
        Component text = Component.literal(world.ready()
                ? "Three bosses have fallen, and chaos is loose. Every Ender Dragon Egg that stands on the ground becomes a Chaos Dragon Egg."
                : "A boss has fallen. Chaos stirs in the Ender Dragon Egg (" + n + " / " + ChaosRitualRules.BOSSES_REQUIRED + ")")
            .withStyle(ChatFormatting.DARK_PURPLE);
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            player.sendSystemMessage(text);
            player.playNotifySound(SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 0.5f);
        }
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
        if (ChaosWorld.get(level.getServer()).ready()) WAKING.add(new Waking(level, event.getPos().immutable(), player.getUUID()));
    }

    /** Placed eggs wake at the end of the tick, when the block has settled. Eggs that already stood somewhere wake when a player is near. */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 40 == 0 && enabled() && ChaosWorld.get(event.getServer()).ready()) {
            for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) findStanding(player);
        }
        if (WAKING.isEmpty()) return;
        List<Waking> now = List.copyOf(WAKING);
        WAKING.clear();
        for (Waking w : now) {
            if (w.level().getBlockState(w.pos()).is(Blocks.DRAGON_EGG)) awaken(w.level(), w.pos(), w.keeper());
        }
    }

    private static void findStanding(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        int cx = player.blockPosition().getX() >> 4, cz = player.blockPosition().getZ() >> 4;
        for (int x = cx - 2; x <= cx + 2; x++) {
            for (int z = cz - 2; z <= cz + 2; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) for (BlockPos pos : eggBlocks(chunk)) WAKING.add(new Waking(level, pos, player.getUUID()));
            }
        }
    }

    /** Replaces the placed Ender Dragon Egg with the Chaos Dragon Egg on the same spot. */
    static HollowDragonEggEntity awaken(ServerLevel level, BlockPos pos, UUID keeper) {
        HollowDragonEggEntity egg = ModEntities.HOLLOW_DRAGON_EGG.get().create(level);
        if (egg == null) return null;
        level.removeBlock(pos, false);
        egg.configureElement("chaos", keeper);
        egg.markRitualChaosEgg();
        egg.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0f, 0.0f);
        level.addFreshEntity(egg);
        if (level.getServer().getPlayerList().getPlayer(keeper) instanceof ServerPlayer player) {
            player.sendSystemMessage(Component.literal("The chaos of three fallen bosses fills the egg... it awakens as a Chaos Dragon Egg! Sneak and right-click it with an empty hand to move it.")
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
