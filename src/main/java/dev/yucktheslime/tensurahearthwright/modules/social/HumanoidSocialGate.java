package dev.yucktheslime.tensurahearthwright.modules.social;

import dev.yucktheslime.tensurahearthwright.compat.ModCompat;
import dev.yucktheslime.tensurahearthwright.compat.TensuraBridge;
import dev.yucktheslime.tensurahearthwright.config.HumanoidSocialConfig;
import dev.yucktheslime.tensurahearthwright.config.HumanoidSocialConfig.Policy;
import dev.yucktheslime.tensurahearthwright.registry.ModAttachments;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;

import java.util.Set;

/**
 * Server-authoritative eligibility only; does not subscribe to interaction events,
 * run animations, change entities or open screens. Existing hooks own those actions.
 * TensuraBridge is Hearthwright's existing reflection-only optional integration.
 */
public final class HumanoidSocialGate {
    public static final String HUMAN_LIKE = "tensura:races/human_like";
    public static final String HUMAN_LIKE_SHORT = "tensura:human_like";
    private static final String KEY = "tensura_hearthwright:humanoid_social_v1";
    private static final String DRAGON = "tensura_hearthwright:true_dragon";
    private HumanoidSocialGate() {}

    public enum PromotionStage {
        NOT_ELIGIBLE, DISABLED, NATURAL_HUMANOID, UNKNOWN,
        WILD, TAMED, NAMED, NAMED_NOT_BOUND, EVOLVED_UNBOUND_OR_UNNAMED,
        EVOLVED_BEAST, NAMED_HUMANOID, HUMANOID_READY;
        public boolean permitsSocial() {
            return this == NATURAL_HUMANOID || this == HUMANOID_READY || this == NAMED_HUMANOID || this == DISABLED;
        }
    }
    /** Immutable facts used by the pure policy. Current form is not an evolution proxy. */
    public record Evidence(String race, Set<String> raceTags, String entityType, boolean monsterOrigin,
                           boolean bound, boolean magicallyNamed, boolean evolved, boolean humanoidForm,
                           boolean explicitNonHumanoid) {
        public Evidence {
            race = race == null ? "" : race;
            raceTags = raceTags == null ? Set.of() : Set.copyOf(raceTags);
            entityType = entityType == null ? "" : entityType;
        }
    }

    public static boolean canUseHumanoidSocial(LivingEntity entity) {
        return getPromotionStage(entity).permitsSocial();
    }

    public static PromotionStage getPromotionStage(LivingEntity entity) {
        // Authority lives on the logical server. Client rendering consumes an approved cue.
        if (entity == null || entity instanceof Player || !entity.isAlive() || entity.level().isClientSide)
            return PromotionStage.NOT_ELIGIBLE;
        Policy policy = HumanoidSocialConfig.policy();
        if (!policy.enabled()) return PromotionStage.DISABLED;
        return evaluate(readEvidence(entity), policy);
    }

    /** An exact, side-effect-free decision; usable by regression tests. */
    public static PromotionStage evaluate(Evidence e, Policy p) {
        if (!p.enabled()) return PromotionStage.DISABLED;
        // Exact optional registrar profile wins over generic humanoid skin/keyword hints.
        if(dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.beast(e.race()))return e.evolved()?PromotionStage.EVOLVED_BEAST:PromotionStage.NOT_ELIGIBLE;
        if(dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.needsBody(e.race())&&(!e.humanoidForm()||e.explicitNonHumanoid()))return e.evolved()?PromotionStage.EVOLVED_BEAST:PromotionStage.NOT_ELIGIBLE;
        boolean knownMonster = isKnownMonster(e, p);
        // Beast/monster lineage takes precedence over a human_like tag or an MCA skin.
        if (!knownMonster) {
            if (e.explicitNonHumanoid()) return PromotionStage.NOT_ELIGIBLE;
            if (p.naturalRaces().contains(e.race())||dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.natural(e.race())) return PromotionStage.NATURAL_HUMANOID;
            if (e.race().isEmpty() && p.allowNativeHumanoids() && p.naturalEntities().contains(e.entityType()))
                return PromotionStage.NATURAL_HUMANOID;
            if (p.trustUnknownHumanLike() && !e.race().isEmpty()
                && (e.raceTags().contains(HUMAN_LIKE) || e.raceTags().contains(HUMAN_LIKE_SHORT)))
                return PromotionStage.NATURAL_HUMANOID;
            return PromotionStage.UNKNOWN;
        }
        if (e.evolved()) {
            if (!e.bound() || !e.magicallyNamed()) return PromotionStage.EVOLVED_UNBOUND_OR_UNNAMED;
            return e.humanoidForm() && !e.explicitNonHumanoid()
                ? PromotionStage.HUMANOID_READY : PromotionStage.EVOLVED_BEAST;
        }
        // Goblins, orcs, slimes, ogres, lizardmen and all others except animals join in as soon as they have a name and a master, evolved or not.
        if (e.magicallyNamed() && e.bound() && peopleShaped(e)) return PromotionStage.NAMED_HUMANOID;
        if (e.magicallyNamed()) return e.bound() ? PromotionStage.NAMED : PromotionStage.NAMED_NOT_BOUND;
        return e.bound() ? PromotionStage.TAMED : PromotionStage.WILD;
    }

    /** Every kind of monster, not only the ones on our lists. Its race says more than its entity, so that is asked first. */
    private static boolean peopleShaped(Evidence e) {
        if (e.explicitNonHumanoid()) return false;
        return SocialShapes.joinsIn(e.race().isEmpty() ? e.entityType() : e.race());
    }

    private static boolean isKnownMonster(Evidence e, Policy p) {
        return e.monsterOrigin() || (dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.get(e.race())!=null&&!dev.yucktheslime.tensurahearthwright.data.AddonRaceAppearance.natural(e.race())) || p.monsterRaces().contains(e.race())
            || p.monsterEntities().contains(e.entityType())
            || (e.entityType().startsWith("tensura:") && p.monsterRaces().contains(e.entityType()))
            || Set.of("iceandfire:fire_dragon", "iceandfire:ice_dragon", "iceandfire:lightning_dragon").contains(e.entityType())
            || e.entityType().startsWith("tensura_hearthwright:dragon_")
            || e.raceTags().contains("tensura:races/slime") || e.raceTags().contains("tensura:slime")
            || e.raceTags().contains("tensura:races/daemon") || e.raceTags().contains("tensura:daemon")
            || e.raceTags().contains("tensura:races/undead") || e.raceTags().contains("tensura:undead");
    }

    public static Evidence readEvidence(LivingEntity entity) {
        String type = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
        CompoundTag facts = entity.getPersistentData().getCompound(KEY);
        String race = "";
        Set<String> tags = Set.of();
        if (ModCompat.isTensuraLoaded()) {
            // Existing bridge uses RaceAPI + ManasCore registry and accepts both tag spellings.
            race = TensuraBridge.getRaceId(entity).map(Object::toString).orElse("");
            tags = TensuraBridge.getRaceTags(entity);
        }
        boolean bound = facts.getBoolean("bound");
        if (!facts.contains("bound") && entity instanceof TamableAnimal animal)
            bound = animal.isTame() && animal.getOwnerUUID() != null;
        boolean hasForm = facts.contains("humanoidForm");
        boolean humanoid = facts.getBoolean("humanoidForm");
        boolean named = facts.getBoolean("magicallyNamed") && !facts.getString("canonicalName").isBlank();
        boolean evolved = facts.getBoolean("evolved");
        // Hearthwright dragon identity is the actual pact and current form authority.
        // Do not call ensureIdentityAttachment(), which would mutate an entity just to query it.
        if (DRAGON.equals(type)) {
            bound = false;
            humanoid = false;
            hasForm = true;
            if (entity.hasData(ModAttachments.DRAGON_IDENTITY.get())) {
                var d = entity.getData(ModAttachments.DRAGON_IDENTITY.get());
                if (d.isPresent()) {
                    bound = d.ownerUuidParsed().isPresent() && d.pactPath() != null
                        && Set.of("battle_defeat", "raised_from_hatchling", "major_favor").contains(d.pactPath());
                    humanoid = d.humanoidFormActive();
                }
            }
            // Boss titles/custom names and true_dragon entity type are NOT magical naming or evolution proof.
        }
        return new Evidence(race, tags, type, facts.getBoolean("monsterOrigin"), bound, named, evolved,
            humanoid, hasForm && !humanoid);
    }

    /** Trusted server callbacks only: no client packets, commands, or name-tag heuristics. */
    private static void update(LivingEntity e, boolean explicitOrigin, java.util.function.Consumer<CompoundTag> edit) {
        if (e == null || e instanceof Player || e.level().isClientSide) return;
        if (!explicitOrigin && !isKnownMonster(readEvidence(e), HumanoidSocialConfig.policy())) return;
        CompoundTag data = e.getPersistentData().getCompound(KEY);
        data.putBoolean("monsterOrigin", true);
        edit.accept(data);
        e.getPersistentData().put(KEY, data);
    }

    /** Call at first observed monster origin, BEFORE any evolution can change the race/type. */
    public static void markMonsterOrigin(LivingEntity e) { update(e, true, d -> {}); }

    /** Accepted taming/pact/subordinate relationship, or false when it is revoked. */
    public static void recordSubordination(LivingEntity e, boolean bound) {
        update(e, false, d -> d.putBoolean("bound", bound));
    }

    /** Call only AFTER successful Tensura magical naming, not vanilla anvil/name-tag/display title. */
    public static void recordMagicalNaming(LivingEntity e, String canonicalName) {
        if (canonicalName == null || canonicalName.isBlank()) throw new IllegalArgumentException("Canonical name required");
        update(e, false, d -> { d.putString("canonicalName", canonicalName); d.putBoolean("magicallyNamed", true); });
    }

    public static void revokeMagicalNaming(LivingEntity e) {
        update(e, false, d -> { d.remove("canonicalName"); d.putBoolean("magicallyNamed", false); });
    }

    /** Called only after verified actual evolution/awakening, with the current verified model form. */
    public static void recordEvolution(LivingEntity e, boolean evolved, boolean currentlyHumanoid) {
        update(e, false, d -> { d.putBoolean("evolved", evolved); d.putBoolean("humanoidForm", currentlyHumanoid); });
    }

    /** Current authoritative form change; NEVER grants naming/evolution/taming. */
    public static void recordForm(LivingEntity e, boolean humanoid) {
        update(e, false, d -> d.putBoolean("humanoidForm", humanoid));
    }
}
