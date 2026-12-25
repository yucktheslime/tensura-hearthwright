package dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.fml.ModList;

/**
 * Source-only, read-only NeoForge adapter that inspects already-loaded entities and optional
 * mod presence without replacing entities, forcing spawns/chunks, or creating a second reward
 * authority.
 *
 * <p>For {@code mcaoutlaws}, prefers {@link McaOutlawsNativeBridge#read(net.minecraft.world.entity.Entity)}
 * over guessing from main-hand emptiness, and never calls {@code Redemption.redeem}.
 * <p>For {@code banditsnotoriety}, prefers {@link BanditsNotorietyNativeBridge#read(net.minecraft.world.entity.Entity)}
 * and never calls {@code becomeDefector()}.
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

    public boolean isBanditsNotorietyLoaded() {
        return ModList.get().isLoaded(OutlawBanditGrimPolicy.BANDITS_NOTORIETY_MOD_ID);
    }

    public boolean isBanditsNotorietyCandidateLoaded() {
        return isBanditsNotorietyLoaded();
    }

    /**
     * Evaluates a loaded entity using verified native {@code mcaoutlaws} surrender/anger/last-stand
     * state and seeds at most one native MCA: Quests opportunity via
     * {@link OutlawMcaQuestBridge#tryOpenOutlawParleyCircumstance(ServerLevel, int, UUID, UUID, long, String)}.
     */
    public OutlawMcaQuestBridge.OpportunityResult tryOpenSurrenderedParleyOpportunity(
            ServerLevel level,
            int villageId,
            UUID giverUuid,
            LivingEntity entity,
            boolean inCombat,
            int effectiveHostility,
            int parleyThreshold,
            String activeStructureKey,
            long durationTicks,
            long gameTick
    ) {
        if (level == null || villageId < 0 || giverUuid == null || entity == null || !entity.isAlive()) {
            return OutlawMcaQuestBridge.OpportunityResult.skipped(
                    "invalid_or_dead_entity",
                    OutlawMcaQuestBridge.OUTLAW_PARLEY_CIRCUMSTANCE_ID,
                    entity == null ? null : entity.getUUID()
            );
        }
        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (key == null) {
            return OutlawMcaQuestBridge.OpportunityResult.skipped(
                    "missing_entity_key",
                    OutlawMcaQuestBridge.OUTLAW_PARLEY_CIRCUMSTANCE_ID,
                    entity.getUUID()
            );
        }

        boolean registered = BuiltInRegistries.ENTITY_TYPE.containsKey(key);
        OutlawBanditGrimPolicy.NativeOutlawSnapshot nativeState = McaOutlawsNativeBridge.read(entity);
        OutlawBanditGrimPolicy.EncounterMatch match = OutlawBanditGrimPolicy.classifyNativeOutlawParley(
                entity.getUUID(),
                key.toString(),
                registered,
                entity.isAlive(),
                inCombat,
                effectiveHostility,
                parleyThreshold,
                activeStructureKey,
                isMcaOutlawsLoaded(),
                nativeState
        );
        if (!OutlawBanditGrimPolicy.canOfferNativeQuest(match, inCombat, effectiveHostility, parleyThreshold)) {
            return OutlawMcaQuestBridge.OpportunityResult.skipped(
                    match.reason().name(),
                    OutlawMcaQuestBridge.OUTLAW_PARLEY_CIRCUMSTANCE_ID,
                    entity.getUUID()
            );
        }
        if (!ledger.tryRecordOffer(entity.getUUID(), gameTick)) {
            return OutlawMcaQuestBridge.OpportunityResult.skipped(
                    OutlawBanditGrimPolicy.MatchReason.IGNORED_COOLDOWN_ACTIVE.name(),
                    OutlawMcaQuestBridge.OUTLAW_PARLEY_CIRCUMSTANCE_ID,
                    entity.getUUID()
            );
        }
        return OutlawMcaQuestBridge.tryOpenOutlawParleyCircumstance(
                level,
                villageId,
                giverUuid,
                entity.getUUID(),
                durationTicks,
                OutlawMcaQuestBridge.OUTLAW_PARLEY_CIRCUMSTANCE_ID
        );
    }

    /**
     * Evaluator for loaded entities across {@code mcaoutlaws}, {@code banditsnotoriety},
     * and {@code grim_kingdoms} structures.
     */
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
        boolean mcaOutlawsLoaded = isMcaOutlawsLoaded();
        boolean banditsLoaded = isBanditsNotorietyLoaded();

        OutlawBanditGrimPolicy.EncounterMatch match;
        if (banditsLoaded && OutlawBanditGrimPolicy.isVerifiedBanditEntityId(entityTypeId)) {
            OutlawBanditGrimPolicy.NativeBanditSnapshot banditState = BanditsNotorietyNativeBridge.read(entity);
            match = OutlawBanditGrimPolicy.classifyNativeBanditDefector(
                    entity.getUUID(),
                    entityTypeId,
                    registeredAtRuntime,
                    entity.isAlive(),
                    inCombat,
                    effectiveHostility,
                    parleyThreshold,
                    activeStructureKey,
                    true,
                    banditState
            );
        } else if (mcaOutlawsLoaded && OutlawBanditGrimPolicy.isVerifiedOutlawIllagerId(entityTypeId)) {
            OutlawBanditGrimPolicy.NativeOutlawSnapshot nativeState = McaOutlawsNativeBridge.read(entity);
            match = OutlawBanditGrimPolicy.classifyNativeOutlawParley(
                    entity.getUUID(),
                    entityTypeId,
                    registeredAtRuntime,
                    entity.isAlive(),
                    inCombat,
                    effectiveHostility,
                    parleyThreshold,
                    activeStructureKey,
                    true,
                    nativeState
            );
        } else {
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
                    mcaOutlawsLoaded,
                    isGrimKingdomsLoaded(),
                    banditsLoaded,
                    gameTick
            );
            match = OutlawBanditGrimPolicy.classify(obs, parleyThreshold);
        }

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
