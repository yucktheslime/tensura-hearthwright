package dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.fml.ModList;

/**
 * Source-only, read-only NeoForge adapter that inspects already-loaded entities and optional
 * mod presence without replacing entities, forcing spawns/chunks, or creating a second reward
 * authority.
 *
 * <p>Integration point for Astra: call {@link #evaluateLoadedEntity} from an existing loaded
 * encounter callback or gossip/recon check, then route any returned {@link NativeEncounterOffer}
 * into MCA: Quests / Hearthwright's single authoritative quest bridge.
 */
public final class OutlawBanditGrimEncounterAdapter {

    private final OutlawBanditGrimPolicy.EncounterLedger ledger;

    public OutlawBanditGrimEncounterAdapter() {
        this(new OutlawBanditGrimPolicy.EncounterLedger());
    }

    public OutlawBanditGrimEncounterAdapter(OutlawBanditGrimPolicy.EncounterLedger ledger) {
        this.ledger = ledger;
    }

    /**
     * Read-only offer descriptor passed upward to MCA: Quests / Hearthwright.
     */
    public record NativeEncounterOffer(
            OutlawBanditGrimPolicy.Lane lane,
            OutlawBanditGrimPolicy.MatchReason reason,
            UUID entityUuid,
            String entityTypeId,
            String structureKey,
            String nativeHookId,
            boolean surrenderEligible
    ) {
    }

    public boolean isMcaOutlawsLoaded() {
        return ModList.get().isLoaded(OutlawBanditGrimPolicy.MCA_OUTLAWS_MOD_ID);
    }

    public boolean isGrimKingdomsLoaded() {
        return ModList.get().isLoaded(OutlawBanditGrimPolicy.GRIM_KINGDOMS_NAMESPACE);
    }

    public boolean isBanditsNotorietyCandidateLoaded() {
        return ModList.get().isLoaded(OutlawBanditGrimPolicy.BANDITS_NOTORIETY_MOD_ID_CANDIDATE);
    }

    public Optional<NativeEncounterOffer> evaluateLoadedEntity(
            LivingEntity entity,
            boolean inCombat,
            int effectiveHostility,
            int parleyThreshold,
            String activeStructureKey,
            long gameTick
    ) {
        if (entity == null || !entity.isAlive()) {
            return Optional.empty();
        }
        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (key == null) {
            return Optional.empty();
        }
        String entityTypeId = key.toString();
        boolean registeredAtRuntime = BuiltInRegistries.ENTITY_TYPE.containsKey(key);
        boolean unarmed = entity instanceof Mob mob && mob.getMainHandItem().isEmpty();

        OutlawBanditGrimPolicy.EncounterObservation obs = new OutlawBanditGrimPolicy.EncounterObservation(
                entity.getUUID(),
                entityTypeId,
                registeredAtRuntime,
                entity.isAlive(),
                inCombat,
                unarmed,
                effectiveHostility,
                activeStructureKey,
                isMcaOutlawsLoaded(),
                isGrimKingdomsLoaded(),
                isBanditsNotorietyCandidateLoaded(),
                gameTick
        );

        OutlawBanditGrimPolicy.EncounterMatch match = OutlawBanditGrimPolicy.classify(obs, parleyThreshold);
        if (!OutlawBanditGrimPolicy.canOfferNativeQuest(match, inCombat, effectiveHostility, parleyThreshold)) {
            return Optional.empty();
        }
        if (!ledger.tryRecordOffer(entity.getUUID(), gameTick)) {
            return Optional.empty();
        }

        return Optional.of(new NativeEncounterOffer(
                match.lane(),
                match.reason(),
                match.entityUuid(),
                match.entityTypeId(),
                match.structureKey(),
                match.nativeHookId(),
                match.surrenderEligible()
        ));
    }

    public OutlawBanditGrimPolicy.EncounterLedger ledger() {
        return ledger;
    }
}
