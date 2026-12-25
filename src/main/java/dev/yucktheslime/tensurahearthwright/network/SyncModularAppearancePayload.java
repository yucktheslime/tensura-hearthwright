package dev.yucktheslime.tensurahearthwright.network;

import dev.yucktheslime.tensurahearthwright.TensuraHearthwrightMod;
import dev.yucktheslime.tensurahearthwright.compat.McaModularAppearanceBridge;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.data.AppearanceGenetics;
import dev.yucktheslime.tensurahearthwright.data.DescendantTensuraData;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearance;
import dev.yucktheslime.tensurahearthwright.data.ModularAppearanceData;
import dev.yucktheslime.tensurahearthwright.data.ModularTraitCatalog;
import dev.yucktheslime.tensurahearthwright.mcaeditor.VillagerEditAccess;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Bidirectional multiplayer sync for ModularAppearanceData.
 * Server validates permission, distance and parts against the target's own race, and reconciles real MCA
 * Traits.DWARFISM without trusting client lineage.
 */
public record SyncModularAppearancePayload(int entityId, ModularAppearanceData data) implements CustomPacketPayload {

    public static final Type<SyncModularAppearancePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(TensuraHearthwrightMod.MOD_ID, "sync_modular_appearance")
    );

    public static final StreamCodec<ByteBuf, SyncModularAppearancePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SyncModularAppearancePayload::entityId,
            ModularAppearanceData.STREAM_CODEC, SyncModularAppearancePayload::data,
            SyncModularAppearancePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnServer(SyncModularAppearancePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sender)) return;
            Entity target = sender.level().getEntity(payload.entityId());
            if (!(target instanceof LivingEntity living)) return;

            boolean allowed = living == sender
                    || (VillagerEditAccess.mayEdit(sender, living) && VillagerEditAccess.inRange(sender, living));
            if (!allowed || sender.isSpectator() || !living.isAlive()) return;

            AppearanceGenetics race = authoritativeRace(living);
            if (race == null) return; // no Tensura race, so no race parts

            ModularAppearanceData prev = living.hasData(ModAttachments.MODULAR_APPEARANCE.get())
                    ? living.getData(ModAttachments.MODULAR_APPEARANCE.get())
                    : ModularAppearanceData.EMPTY;

            boolean ownedDwarf = McaModularAppearanceBridge.reconcileDwarfism(living, race.subtypeId(), prev.raceOwnedDwarfism());
            ModularAppearanceData cleaned = new ModularAppearanceData(
                    allowedParts(living, payload.data().appearance(), prev.appearance(), race), ownedDwarf, true);

            cleaned = ModularAppearanceData.enforceBeardGender(living, cleaned);
            living.setData(ModAttachments.MODULAR_APPEARANCE.get(), cleaned);
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(living, new SyncModularAppearancePayload(living.getId(), cleaned));
        });
    }

    /** The race as the server knows it, resolved as RaceVisualState does for drawing. Null without a Tensura race. */
    private static AppearanceGenetics authoritativeRace(LivingEntity living) {
        long seed = living.getUUID().getMostSignificantBits() ^ living.getUUID().getLeastSignificantBits();
        if (living instanceof Player player) {
            String raceId = TensuraBridge.getRaceId(player).map(Object::toString).orElse("");
            return raceId.isBlank() ? null : AppearanceGenetics.defaultForRace(raceId, seed);
        }
        if (!living.hasData(ModAttachments.DESCENDANT_TENSURA.get())) return null;
        DescendantTensuraData dt = living.getData(ModAttachments.DESCENDANT_TENSURA.get());
        if (!dt.seeded()) return null;
        if (!AppearanceGenetics.DEFAULT.equals(dt.appearance())) return dt.appearance();
        String parentRace = dt.motherRaceId().isBlank() ? dt.fatherRaceId() : dt.motherRaceId();
        return parentRace.isBlank() ? dt.appearance() : AppearanceGenetics.defaultForRace(parentRace, seed);
    }

    /** Takes the client's colours and stature, but in each slot only a part this race may have; otherwise the old part stays. */
    private static ModularAppearance allowedParts(LivingEntity living, ModularAppearance wanted, ModularAppearance old, AppearanceGenetics race) {
        Map<String, List<String>> options = ModularTraitCatalog.options(
                race.raceId(), race.subtypeId(), race.secondarySubtypeId(), race.humanoidForm(), true);
        Map<String, String> parts = new HashMap<>(old.selected());
        wanted.selected().forEach((slot, part) -> {
            boolean mayChange = !slot.equals("beard") || McaModularAppearanceBridge.allowsBeard(living);
            if (mayChange && options.getOrDefault(slot, List.of()).contains(part)) parts.put(slot, part);
        });
        return new ModularAppearance(parts, wanted.furRgb(), wanted.furTipRgb(), wanted.beardRgb(), wanted.hornRgb(),
                wanted.featherRgb(), wanted.scaleRgb(), wanted.nativeHair(), wanted.nativeHairId(), wanted.statureGene());
    }

    public static void handleOnClient(SyncModularAppearancePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() == null || context.player().level() == null) return;
            Entity target = context.player().level().getEntity(payload.entityId());
            if (target instanceof LivingEntity living) {
                living.setData(ModAttachments.MODULAR_APPEARANCE.get(), payload.data());
            }
        });
    }
}
