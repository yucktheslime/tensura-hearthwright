package dev.yucktheslime.tensurahearthwright.modules.boss;

import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/**
 * Identity-Preserving Dragon <-> Humanoid Adapter (zero entity replacement on MCA/Tensura!).
 * Retains 100% of canonical dragonIdentityUuid, ownerUuid, pactPath, trustScore,
 * progressionStage, storedInventoryTags, mana, cooldowns, learnedSkills, and MCA humanoid layers
 * across every form transition, while broadcasting GROUND_TRANSFORM spell circle cues.
 */
public final class DragonFormAdapter {
    public record TransitionResult(
        boolean success,
        boolean nowHumanoid,
        String animationClip,
        DragonIdentityData preservedIdentity,
        String reason
    ) {}

    private DragonFormAdapter() {}

    /**
     * Pure-state form transition (directly unit-testable and used by live entities).
     */
    public static TransitionResult transition(DragonIdentityData current, boolean toHumanoid) {
        if (current == null || !current.isPresent()) {
            return new TransitionResult(false, false, "", DragonIdentityData.EMPTY, "No canonical dragon identity present.");
        }
        if (current.humanoidFormActive() == toHumanoid) {
            return new TransitionResult(false, toHumanoid, "", current,
                toHumanoid ? "Already in humanoid form." : "Already in dragon form.");
        }
        DragonIdentityData updated = current.withFormActive(toHumanoid);
        String clip = toHumanoid ? "dragon_to_humanoid_transform" : "humanoid_to_dragon_transform";
        return new TransitionResult(true, toHumanoid, clip, updated,
            toHumanoid ? "Shifted to MCA-layered humanoid form with canonical identity intact."
                       : "Shifted to True Dragon form with canonical identity intact.");
    }

    /**
     * Live world transition on an entity carrying ModAttachments.DRAGON_IDENTITY.
     * Broadcasts the GROUND_TRANSFORM elemental magic circle cue and preserves all canonical fields.
     */
    public static TransitionResult transitionEntity(ServerLevel level, LivingEntity entity, boolean toHumanoid) {
        DragonIdentityData data = entity.getData(ModAttachments.DRAGON_IDENTITY.get());
        boolean supported = dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationService.supported(entity);
        if (supported && toHumanoid && !dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationService.mayEnterHumanoid(entity)) {
            return new TransitionResult(false, data.humanoidFormActive(), "", data, "Humanization requirements not fulfilled.");
        }
        TransitionResult result = transition(data, toHumanoid);
        if (result.success()) {
            if (supported && !dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationService.applyProjection(entity, toHumanoid)) {
                return new TransitionResult(false, data.humanoidFormActive(), "", data, "Actual form projection unavailable.");
            }
            entity.setData(ModAttachments.DRAGON_IDENTITY.get(), result.preservedIdentity());
            if (supported) {
                dev.yucktheslime.tensurahearthwright.modules.dragon.DragonHumanizationService.afterFormCommit(entity, toHumanoid);
            }
            if (level != null) {
                ElementalAffinity elem = ElementalAffinity.fromId(result.preservedIdentity().element());
                BossSpellController.broadcastCircle(
                    level, entity, elem, toHumanoid ? SpellCircleRenderData.ANCHOR_DRAGON_TO_HUMANOID
                        : SpellCircleRenderData.ANCHOR_HUMANOID_TO_DRAGON,
                    entity.getX(), entity.getY() + 0.1, entity.getZ(), 5.5f, 14, 34
                );
            }
        }
        return result;
    }
}
