package dev.yucktheslime.tensurahearthwright.compat;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import dev.yucktheslime.tensurahearthwright.data.RaceHeightLock;
import dev.yucktheslime.tensurahearthwright.modules.appearance.RaceHeightLockHandler;
import dev.yucktheslime.tensurahearthwright.modules.appearance.VisualRefreshHandler;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Works around the separate mod "MCA Colony Integration" (BahaBlastMC). That mod decides who is hired, who returns, and keeps names and MCA
 * identity. It knows nothing about Tensura, so this class only carries what is ours from the old body to the new one: race, race parts, body
 * sliders, hair color and our own notes. It never converts, spawns, removes or renames anyone, and it does nothing without that mod.
 */
@EventBusSubscriber(modid = TensuraHearthwrightMod.MOD_ID)
public final class ColonyCarryOver {
    private static final String OURS = "tensura_hearthwright", PARTS = "attachments", NOTES = "notes", HAIR = "hair";
    private static final ResourceLocation HEIGHT = ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "citizen_race_height");

    /** Somebody who just vanished, or somebody who just appeared. */
    private record Left(boolean citizen, String name, ServerLevel level, Vec3 at, CompoundTag look, String key, int tick) {}
    private record Came(LivingEntity body, boolean citizen, int tick) {}

    private static final List<Left> LEFT = new ArrayList<>();
    private static final List<Came> CAME = new ArrayList<>();

    private ColonyCarryOver() {}

    /** The looks of hired villagers by colony and citizen number, because MineColonies makes a new body for a citizen now and then. */
    static final class Citizens extends SavedData {
        private CompoundTag looks = new CompoundTag();

        static Citizens get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Citizens::new, Citizens::load), "hearthwright_colony_looks");
        }

        private static Citizens load(CompoundTag tag, HolderLookup.Provider registries) {
            Citizens c = new Citizens();
            c.looks = tag.getCompound("looks");
            return c;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.put("looks", looks);
            return tag;
        }

        CompoundTag look(String key) { return looks.contains(key) ? looks.getCompound(key) : null; }
        void put(String key, CompoundTag look) { looks.put(key, look); setDirty(); }
        void remove(String key) { if (looks.contains(key)) { looks.remove(key); setDirty(); } }
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof LivingEntity body) || !active()) return;
        // killed, unloaded and dimension changes are not conversions
        if (body.getRemovalReason() != Entity.RemovalReason.DISCARDED || body.isDeadOrDying()) return;
        boolean citizen = MineColoniesBridge.isColonyCitizen(body);
        if (!citizen && !McaBridge.isMcaVillager(body)) return;
        CompoundTag look = read(body);
        if (look != null) LEFT.add(new Left(citizen, name(body), level, body.position(), look, citizen ? MineColoniesBridge.citizenKey(body) : null, level.getServer().getTickCount()));
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof LivingEntity body) || !active()) return;
        boolean citizen = MineColoniesBridge.isColonyCitizen(body);
        // a citizen that loads may need its stored look, a villager that loads has its own
        if (citizen || !event.loadedFromDisk() && McaBridge.isMcaVillager(body)) CAME.add(new Came(body, citizen, level.getServer().getTickCount()));
    }

    /** Both halves may happen in either order, and names can come a little later, so they are matched for two seconds. */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (CAME.isEmpty() && LEFT.isEmpty()) return;
        int now = event.getServer().getTickCount();
        for (Came c : List.copyOf(CAME)) {
            if (c.body().isRemoved() || now - c.tick() > 40) { CAME.remove(c); continue; }
            Left match = match(c);
            if (match != null) {
                LEFT.remove(match);
                CAME.remove(c);
                write(c.body(), match.look());
                remember(event.getServer(), c, match);
            } else if (c.citizen() && now - c.tick() >= 20) {
                String key = MineColoniesBridge.citizenKey(c.body());
                CompoundTag look = key == null ? null : Citizens.get(event.getServer()).look(key);
                if (look != null) { write(c.body(), look); CAME.remove(c); }
            }
        }
        LEFT.removeIf(l -> now - l.tick() > 40);
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) { LEFT.clear(); CAME.clear(); }

    private static void remember(MinecraftServer server, Came c, Left from) {
        if (c.citizen()) {
            String key = MineColoniesBridge.citizenKey(c.body());
            if (key != null) Citizens.get(server).put(key, from.look());
        } else if (from.key() != null) {
            Citizens.get(server).remove(from.key());
        }
        TensuraHearthwrightMod.LOGGER.info("[Tensura Hearthwright] Kept the race and looks of {} as {}", from.name(), c.citizen() ? "colony citizen" : "MCA villager");
    }

    /** The same name, and the other kind of body. The nearest one wins, and nobody farther away than a colony is wide. */
    private static Left match(Came c) {
        String name = name(c.body());
        Left best = null;
        double nearest = 160 * 160;
        for (Left l : LEFT) {
            if (l.citizen() == c.citizen() || l.level() != c.body().level() || name.isEmpty() || !name.equals(l.name())) continue;
            double d = l.at().distanceToSqr(c.body().position());
            if (d < nearest) { nearest = d; best = l; }
        }
        return best;
    }

    private static boolean active() { return ModCompat.isMcaColonyIntegrationLoaded() && !McaOnlyColonyPolicy.active(); }

    private static String name(LivingEntity e) { return e.getName().getString().trim(); }

    // ---- what is ours

    private static CompoundTag read(LivingEntity e) {
        var ops = e.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        CompoundTag parts = new CompoundTag(), look = new CompoundTag();
        if (e.hasData(ModAttachments.DESCENDANT_TENSURA.get()))
            DescendantTensuraData.CODEC.encodeStart(ops, e.getData(ModAttachments.DESCENDANT_TENSURA.get())).result().ifPresent(t -> parts.put("race", t));
        if (e.hasData(ModAttachments.MODULAR_APPEARANCE.get()))
            dev.yucktheslime.tensurahearthwright.data.ModularAppearanceData.CODEC.encodeStart(ops, e.getData(ModAttachments.MODULAR_APPEARANCE.get())).result().ifPresent(t -> parts.put("traits", t));
        if (e.hasData(ModAttachments.HEARTHWRIGHT_BODY.get()))
            dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyData.CODEC.encodeStart(ops, e.getData(ModAttachments.HEARTHWRIGHT_BODY.get())).result().ifPresent(t -> parts.put("body", t));
        CompoundTag notes = new CompoundTag();
        for (String key : e.getPersistentData().getAllKeys()) if (key.startsWith(OURS)) notes.put(key, e.getPersistentData().get(key).copy());
        if (parts.isEmpty() && notes.isEmpty()) return null;
        look.put(PARTS, parts);
        look.put(NOTES, notes);
        int hair = McaModularAppearanceBridge.hairDye(e);
        if ((hair & 0xFFFFFF) != 0) look.putInt(HAIR, hair);
        else if (e.getPersistentData().getCompound(OURS + "_carried").contains(HAIR)) look.putInt(HAIR, e.getPersistentData().getCompound(OURS + "_carried").getInt(HAIR));
        return look;
    }

    /** Fills in what the new body lacks. Anything the other mod already brought back wins. */
    private static void write(LivingEntity e, CompoundTag look) {
        var ops = e.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        CompoundTag parts = look.getCompound(PARTS), notes = look.getCompound(NOTES);
        boolean raced = e.hasData(ModAttachments.DESCENDANT_TENSURA.get()) && e.getData(ModAttachments.DESCENDANT_TENSURA.get()).seeded();
        if (!raced && parts.contains("race"))
            DescendantTensuraData.CODEC.parse(ops, parts.get("race")).result().ifPresent(d -> e.setData(ModAttachments.DESCENDANT_TENSURA.get(), d));
        if (!e.hasData(ModAttachments.MODULAR_APPEARANCE.get()) && parts.contains("traits"))
            dev.yucktheslime.tensurahearthwright.data.ModularAppearanceData.CODEC.parse(ops, parts.get("traits")).result().ifPresent(d -> e.setData(ModAttachments.MODULAR_APPEARANCE.get(), d));
        if (!e.hasData(ModAttachments.HEARTHWRIGHT_BODY.get()) && parts.contains("body"))
            dev.yucktheslime.tensurahearthwright.body.HearthwrightBodyData.CODEC.parse(ops, parts.get("body")).result().ifPresent(d -> e.setData(ModAttachments.HEARTHWRIGHT_BODY.get(), d));
        for (String key : notes.getAllKeys()) {
            Tag note = notes.get(key);
            if (!e.getPersistentData().contains(key)) e.getPersistentData().put(key, note.copy());
        }
        if (look.contains(HAIR)) {
            if (McaBridge.isMcaVillager(e)) {
                if ((McaModularAppearanceBridge.hairDye(e) & 0xFFFFFF) == 0) McaModularAppearanceBridge.dyeMca(e, null, look.getInt(HAIR), null);
            } else { // a citizen has no MCA hair, so keep the color for the way back
                CompoundTag carried = new CompoundTag();
                carried.putInt(HAIR, look.getInt(HAIR));
                e.getPersistentData().put(OURS + "_carried", carried);
            }
        }
        if (McaBridge.isMcaVillager(e)) e.getPersistentData().remove(OURS + "_carried");
        else height(e);
        VisualRefreshHandler.broadcastAll(e);
    }

    /** Citizens are drawn at human size, so only the race's own factor is needed. It respects the doorway cap from the config. */
    private static void height(LivingEntity citizen) {
        AttributeInstance scale = citizen.getAttribute(Attributes.SCALE);
        if (scale == null || !citizen.hasData(ModAttachments.DESCENDANT_TENSURA.get())) return;
        DescendantTensuraData d = citizen.getData(ModAttachments.DESCENDANT_TENSURA.get());
        if (!d.seeded() || d.appearance() == null) return;
        long seed = citizen.getUUID().getMostSignificantBits() ^ citizen.getUUID().getLeastSignificantBits();
        float tall = RaceHeightLock.capScale(RaceHeightLock.resolveRelative(d.appearance(), d.motherRaceId(), d.fatherRaceId(), seed), RaceHeightLockHandler.maxTownsfolkScale());
        scale.removeModifier(HEIGHT);
        if (Math.abs(tall - 1f) > 1.0e-3) scale.addTransientModifier(new AttributeModifier(HEIGHT, tall - 1f, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        citizen.refreshDimensions();
    }
}
