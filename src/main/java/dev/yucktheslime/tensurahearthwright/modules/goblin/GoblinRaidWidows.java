package dev.yucktheslime.tensurahearthwright.modules.goblin;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaBridge;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A player's husband who falls in a goblin raid may not be dead after all. MCA buries and mourns him like anyone else, so the player is widowed and
 * free to marry again. Now and then he walks back days later. If the player is still alone they are married again, otherwise he is their ex-husband.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class GoblinRaidWidows {
    private static final int DAY = 24000;

    /** The one who walks home, who he walks to, and until when. */
    private record Homecoming(UUID player, boolean married, long until) {}

    private static final Map<UUID, Homecoming> WALKING = new HashMap<>();

    private GoblinRaidWidows() {}

    // ---- the raid

    /** Last, so that anything which saves him goes first. MCA marks the death after this event. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity man = event.getEntity();
        if (event.isCanceled() || !(man.level() instanceof ServerLevel level) || !TensuraGoblinAccess.isRaidMember(event.getSource().getEntity())) return;
        if (!McaBridge.isMcaVillager(man) || TensuraGoblinAccess.isFemaleMcaVillager(man) || !GoblinRaidVictims.isAdult(man)) return;
        UUID spouse = McaBridge.playerSpouseOf(man);
        if (spouse == null || !GoblinSocietyRules063.survivesAfterAll(level.random.nextDouble())) return;
        CompoundTag body = new CompoundTag();
        man.saveWithoutId(body);
        for (String key : new String[] {"Pos", "Motion", "DeathTime", "HurtTime", "ActiveEffects", "active_effects", "Fire"}) body.remove(key);
        long back = level.getServer().overworld().getGameTime() + GoblinSocietyRules063.absenceDays(level.random.nextDouble()) * (long) DAY;
        Lost.get(level.getServer()).add(new Missing(man.getUUID(), spouse, BuiltInRegistries.ENTITY_TYPE.getKey(man.getType()).toString(), body,
            level.dimension().location().toString(), man.blockPosition(), back));
    }

    // ---- the way home

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 == 0 && !WALKING.isEmpty()) walk(server);
        if (server.getTickCount() % 200 != 0) return;
        Lost lost = Lost.get(server);
        if (lost.all.isEmpty()) return;
        long now = server.overworld().getGameTime();
        for (Missing m : List.copyOf(lost.all)) {
            if (now < m.back()) continue;
            ServerPlayer player = server.getPlayerList().getPlayer(m.spouse());
            if (player == null || !player.isAlive() || player.isSpectator() || player.isSleeping() || player.serverLevel().dimension() != Level.OVERWORLD) continue;
            if (comeBack(player, m)) lost.remove(m);
        }
    }

    /** True when this is settled, one way or the other. */
    private static boolean comeBack(ServerPlayer player, Missing m) {
        ServerLevel level = player.serverLevel();
        for (ServerLevel l : player.server.getAllLevels()) if (l.getEntity(m.id()) != null) return true; // somebody already brought him back
        BlockPos spot = null;
        for (int i = 0; i < 12 && spot == null; i++) {
            double a = level.random.nextDouble() * Math.PI * 2;
            BlockPos p = player.blockPosition().offset((int) (Math.cos(a) * 26), 0, (int) (Math.sin(a) * 26));
            if (!level.isLoaded(p)) continue;
            p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
            if (Math.abs(p.getY() - player.getY()) < 12 && level.getFluidState(p.below()).isEmpty()) spot = p;
        }
        if (spot == null) return false; // underground or at sea: try again later
        ResourceLocation type = ResourceLocation.tryParse(m.type());
        Entity made = type == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(type) ? null : BuiltInRegistries.ENTITY_TYPE.get(type).create(level);
        if (!(made instanceof Mob man) || !McaBridge.isMcaVillager(man)) return true;
        try {
            man.load(m.body().copy());
        } catch (RuntimeException e) {
            TensuraHearthwrightMod.LOGGER.warn("[Goblin raids] A lost husband could not be restored: {}", e.toString());
            return true;
        }
        man.setUUID(m.id());
        if (McaBridge.isAliveInFamilyTree(man)) return true; // brought back and lost again, or living far away
        // everything he carried was dropped where he fell
        for (EquipmentSlot slot : EquipmentSlot.values()) man.setItemSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
        if (man instanceof InventoryCarrier carrier) carrier.getInventory().clearContent();
        man.setHealth(man.getMaxHealth() * 0.6f);
        man.setPersistenceRequired();
        man.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0f, 0f);
        if (!level.addFreshEntity(man)) return false;
        emptyGrave(player.server, m);
        boolean married = McaBridge.returnFromDeath(man, player);
        WALKING.put(m.id(), new Homecoming(player.getUUID(), married, level.getGameTime() + 2400));
        player.sendSystemMessage(Component.translatable("message.tensura_hearthwright.lost_husband.seen").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        return true;
    }

    private static void walk(MinecraftServer server) {
        for (Iterator<Map.Entry<UUID, Homecoming>> it = WALKING.entrySet().iterator(); it.hasNext();) {
            Map.Entry<UUID, Homecoming> e = it.next();
            Homecoming h = e.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(h.player());
            if (player == null || !(player.serverLevel().getEntity(e.getKey()) instanceof Mob man) || !man.isAlive()) { it.remove(); continue; }
            if (man.distanceToSqr(player) > 25 && man.level().getGameTime() < h.until()) {
                man.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(player, 0.7f, 2));
                continue;
            }
            it.remove();
            man.getLookControl().setLookAt(player);
            player.sendSystemMessage(Component.empty().append(man.getDisplayName()).append(": ")
                .append(Component.translatable("message.tensura_hearthwright.lost_husband." + (h.married() ? "home" : "ex")).withStyle(h.married() ? ChatFormatting.GOLD : ChatFormatting.AQUA)));
        }
    }

    /** MCA put a stone up for him. He isn't in it, so it must not bring back a second one. */
    private static void emptyGrave(MinecraftServer server, Missing m) {
        ServerLevel level = null;
        for (ServerLevel l : server.getAllLevels()) if (l.dimension().location().toString().equals(m.dimension())) level = l;
        if (level == null) return;
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                for (BlockEntity be : List.copyOf(level.getChunk((m.fell().getX() >> 4) + x, (m.fell().getZ() >> 4) + z).getBlockEntities().values())) {
                    if (!be.getClass().getName().startsWith("net.conczin.mca.block.TombstoneBlock")) continue;
                    try {
                        CompoundTag buried = be.saveCustomOnly(level.registryAccess()).getCompound("EntityData"); // the same in 7.7.36 and 7.8.5
                        if (buried.hasUUID("UUID") && buried.getUUID("UUID").equals(m.id())) {
                            be.getClass().getMethod("setEntity", Entity.class).invoke(be, (Object) null);
                        }
                    } catch (ReflectiveOperationException | LinkageError e) {
                        TensuraHearthwrightMod.LOGGER.debug("[Goblin raids] Could not read an MCA tombstone: {}", e.toString());
                    }
                }
            }
        }
    }

    // ---- saved with the world

    private record Missing(UUID id, UUID spouse, String type, CompoundTag body, String dimension, BlockPos fell, long back) {}

    private static final class Lost extends SavedData {
        private final List<Missing> all = new ArrayList<>();

        static Lost get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Lost::new, Lost::load), "hearthwright_lost_husbands");
        }

        void add(Missing m) {
            all.removeIf(x -> x.id().equals(m.id()));
            all.add(m);
            setDirty();
        }

        void remove(Missing m) { if (all.remove(m)) setDirty(); }

        private static Lost load(CompoundTag tag, HolderLookup.Provider registries) {
            Lost lost = new Lost();
            for (Tag t : tag.getList("lost", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) t;
                lost.all.add(new Missing(c.getUUID("id"), c.getUUID("spouse"), c.getString("type"), c.getCompound("body"), c.getString("dimension"), BlockPos.of(c.getLong("fell")), c.getLong("back")));
            }
            return lost;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            for (Missing m : all) {
                CompoundTag c = new CompoundTag();
                c.putUUID("id", m.id());
                c.putUUID("spouse", m.spouse());
                c.putString("type", m.type());
                c.put("body", m.body());
                c.putString("dimension", m.dimension());
                c.putLong("fell", m.fell().asLong());
                c.putLong("back", m.back());
                list.add(c);
            }
            tag.put("lost", list);
            return tag;
        }
    }
}
