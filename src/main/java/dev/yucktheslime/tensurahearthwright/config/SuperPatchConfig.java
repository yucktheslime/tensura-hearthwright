package dev.yucktheslime.tensurahearthwright.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/**
 * Modular, per-subsystem server configuration for the NeoForge 1.21.1 Super Patch.
 * Every feature requested for Akashic Records of Tensura can be toggled independently.
 */
public final class SuperPatchConfig {
    public static final ModConfigSpec SPEC;

    public enum CastingMode {
        COEXIST,
        YIELD,
        SUPPRESS
    }

    // v0.6.3 Unified Spring-Damper Body Physics (client-side solver shared by OG MCA / TOI / Hearthwright adult modes)
    public static final ModConfigSpec.BooleanValue UNIFIED_PHYSICS_ENABLED;
    public static final ModConfigSpec.BooleanValue UNIFIED_PHYSICS_APPLY_OG_MCA;
    public static final ModConfigSpec.BooleanValue UNIFIED_PHYSICS_APPLY_TOI;
    public static final ModConfigSpec.BooleanValue UNIFIED_PHYSICS_APPLY_HEARTHWRIGHT;
    public static final ModConfigSpec.DoubleValue UNIFIED_PHYSICS_STIFFNESS;
    public static final ModConfigSpec.DoubleValue UNIFIED_PHYSICS_DAMPING;
    public static final ModConfigSpec.DoubleValue UNIFIED_PHYSICS_MAX_DISPLACEMENT;
    public static final ModConfigSpec.DoubleValue UNIFIED_PHYSICS_ARMOR_DAMPENING;
    public static final ModConfigSpec.DoubleValue UNIFIED_PHYSICS_LANDING_IMPULSE_SCALE;
    public static final ModConfigSpec.DoubleValue UNIFIED_PHYSICS_YAW_SWAY_SCALE;
    public static final ModConfigSpec.BooleanValue UNIFIED_PHYSICS_DEFER_IF_EXTERNAL;

    // v0.6.3 Native Tensura goblin society (no custom Hearthwright goblin camps/entities)
    public static final ModConfigSpec.BooleanValue GOBLIN_SPAWN_CUSTOM_CAMPS;
    public static final ModConfigSpec.BooleanValue GOBLIN_NATIVE_TENSURA_SOCIETY;
    public static final ModConfigSpec.BooleanValue GOBLIN_SEED_TENSURA_VILLAGES;
    public static final ModConfigSpec.DoubleValue GOBLIN_RAID_BASE_CHANCE;
    public static final ModConfigSpec.DoubleValue GOBLIN_RAID_DISTURBANCE_CHANCE;
    public static final ModConfigSpec.DoubleValue GOBLIN_RAID_DISTURBANCE_RADIUS;
    public static final ModConfigSpec.IntValue GOBLIN_RAID_MIN_COOLDOWN_TICKS;
    public static final ModConfigSpec.BooleanValue GOBLIN_RAID_MALE_ONLY;

    // Stories: quests with a camp outside the village, a leader to talk to and several endings (needs MCA: Quests)
    public static final ModConfigSpec.BooleanValue STORIES_ENABLED;
    public static final ModConfigSpec.DoubleValue STORY_CHANCE_PER_MINUTE;
    public static final ModConfigSpec.DoubleValue STORY_REST_DAYS;
    public static final ModConfigSpec.IntValue STORY_MAX_AT_ONCE;

    // v0.6.1 Chaos Dragon Egg ritual (player-only Ender Dragon Egg charging)
    public static final ModConfigSpec.BooleanValue CHAOS_RITUAL_ENABLED;
    public static final ModConfigSpec.IntValue CHAOS_RITUAL_REQUIRED_CHARGE;
    public static final ModConfigSpec.IntValue CHAOS_RITUAL_NORMAL_POINTS;
    public static final ModConfigSpec.IntValue CHAOS_RITUAL_ELITE_POINTS;
    public static final ModConfigSpec.IntValue CHAOS_RITUAL_BOSS_POINTS;
    // v0.6.2 Clean-Room Tensura Goblin Society
    public static final ModConfigSpec.BooleanValue GOBLIN_SOCIETY_ENABLED;
    public static final ModConfigSpec.BooleanValue GOBLIN_TENSURA_COMPAT_ENABLED;
    public static final ModConfigSpec.BooleanValue GOBLIN_CAMPS_ENABLED;
    public static final ModConfigSpec.IntValue GOBLIN_CAMP_MIN_VILLAGE_DISTANCE;
    public static final ModConfigSpec.DoubleValue GOBLIN_CAMP_SPAWN_CHANCE;
    public static final ModConfigSpec.BooleanValue GOBLIN_RAIDS_ENABLED;
    public static final ModConfigSpec.BooleanValue GOBLIN_RAID_KILL_LIVESTOCK;
    public static final ModConfigSpec.BooleanValue GOBLIN_RAID_DESTROY_CROPS;
    public static final ModConfigSpec.IntValue GOBLIN_RAID_INTERVAL_TICKS;
    public static final ModConfigSpec.BooleanValue GOBLIN_KIDNAPPING_ENABLED;
    public static final ModConfigSpec.BooleanValue GOBLIN_PROTECT_PLAYER_FAMILY;
    public static final ModConfigSpec.IntValue GOBLIN_ESCAPE_TIMER_TICKS;
    public static final ModConfigSpec.IntValue GOBLIN_RESCUE_REPUTATION_BONUS;
    public static final ModConfigSpec.BooleanValue GOBLIN_KING_RALLY_ENABLED;
    public static final ModConfigSpec.DoubleValue GOBLIN_KING_RALLY_THRESHOLD;
    public static final ModConfigSpec.IntValue GOBLIN_KING_RALLY_COOLDOWN_TICKS;
    public static final ModConfigSpec.DoubleValue GOBLIN_KING_RALLY_RADIUS;
    public static final ModConfigSpec.BooleanValue GOBLIN_HOBGOBLIN_SHIELD_ENABLED;
    public static final ModConfigSpec.IntValue GOBLIN_HOBGOBLIN_SHIELD_COOLDOWN_TICKS;
    public static final ModConfigSpec.BooleanValue GOBLIN_SCEPTER_CROWNING_ENABLED;
    public static final ModConfigSpec.BooleanValue GOBLIN_INHERITANCE_ENABLED;
    public static final ModConfigSpec.DoubleValue GOBLIN_MALE_CHANCE;


    // Module A: Heirloom Blade & Dual-Presence Aura
    public static final ModConfigSpec.BooleanValue HEIRLOOM_AURA_ENABLED;
    public static final ModConfigSpec.ConfigValue<String> HEIRLOOM_BLADE_ITEM_ID;
    public static final ModConfigSpec.DoubleValue HEIRLOOM_ANCHOR_RADIUS;
    public static final ModConfigSpec.DoubleValue HEIRLOOM_BUFF_RADIUS;
    public static final ModConfigSpec.IntValue HEIRLOOM_FRIEND_MIN_HEARTS;
    public static final ModConfigSpec.IntValue HEIRLOOM_RESISTANCE_AMPLIFIER;
    public static final ModConfigSpec.IntValue HEIRLOOM_RESISTANCE_TICKS;
    public static final ModConfigSpec.IntValue HEIRLOOM_REFRESH_INTERVAL_TICKS;
    public static final ModConfigSpec.BooleanValue HEIRLOOM_REQUIRE_ADVANCEMENTS;

    // Module B: Descendant Tensura Magic & EP Inheritance + Active Combat AI
    public static final ModConfigSpec.BooleanValue MAGIC_INHERITANCE_ENABLED;
    public static final ModConfigSpec.BooleanValue SKIP_WORLD_UNIQUE_SKILLS;
    public static final ModConfigSpec.BooleanValue SKIP_INTRINSIC_SKILLS;
    public static final ModConfigSpec.DoubleValue CHILD_EP_INHERIT_RATIO;
    public static final ModConfigSpec.DoubleValue CHILD_MAGICULE_INHERIT_RATIO;
    public static final ModConfigSpec.BooleanValue DESCENDANT_ACTIVE_CASTING_AI;
    public static final ModConfigSpec.EnumValue<CastingMode> DESCENDANT_CASTING_MODE;
    public static final ModConfigSpec.IntValue DESCENDANT_CAST_COOLDOWN_TICKS;
    public static final ModConfigSpec.DoubleValue DESCENDANT_CAST_RANGE;
    public static final ModConfigSpec.DoubleValue DESCENDANT_CAST_MIN_MAGICULES;

    // Module C: Mixed-Race Compatibility (Natural Birth vs Adoption & Hybrids)
    public static final ModConfigSpec.BooleanValue RACE_COMPATIBILITY_ENABLED;
    public static final ModConfigSpec.BooleanValue ALLOW_HUMAN_LIKE_CROSS_BIRTH;
    public static final ModConfigSpec.BooleanValue ENABLE_CUSTOM_HYBRID_RACES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> INCOMPATIBLE_RACE_TAGS;

    // Module D: Descendant Reputation, Respect & Fear Aura
    public static final ModConfigSpec.BooleanValue DESCENDANT_REPUTATION_ENABLED;
    public static final ModConfigSpec.DoubleValue REPUTATION_CARRYOVER_RATIO;
    public static final ModConfigSpec.DoubleValue LINEAGE_AURA_RADIUS;
    public static final ModConfigSpec.IntValue LINEAGE_AURA_INTERVAL_TICKS;

    // Module E: MCA PvP Guard & Family Retaliation
    public static final ModConfigSpec.BooleanValue PVP_GUARD_DEFENSE_ENABLED;
    public static final ModConfigSpec.IntValue PVP_AGGRESSOR_MEMORY_TICKS;
    public static final ModConfigSpec.DoubleValue PVP_DEFENSE_RADIUS;

    // Module F: Iron's Spells MCA Companion Casting Bridge
    public static final ModConfigSpec.BooleanValue IRONS_SPELLS_MCA_BRIDGE_ENABLED;
    public static final ModConfigSpec.IntValue IRONS_SPELLS_COOLDOWN_TICKS;
    public static final ModConfigSpec.DoubleValue IRONS_SPELLS_CAST_RANGE;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> IRONS_SPELLS_ALLOWED_SPELLS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> IRONS_SPELLS_MAGE_PROFESSIONS;
    public static final ModConfigSpec.BooleanValue IRONS_SPELLS_ALLOW_ADDON_SPELLS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> IRONS_SPELLS_DENIED_SPELLS;

    // Module I: Near-Death NPC Reawakening
    public static final ModConfigSpec.BooleanValue REAWAKENING_ENABLED;
    public static final ModConfigSpec.DoubleValue REAWAKENING_TIER1_HP_THRESHOLD;
    public static final ModConfigSpec.DoubleValue REAWAKENING_TIER1_CHANCE;
    public static final ModConfigSpec.DoubleValue REAWAKENING_TIER1_EP_BOOST;
    public static final ModConfigSpec.DoubleValue REAWAKENING_TIER2_HP_THRESHOLD;
    public static final ModConfigSpec.DoubleValue REAWAKENING_TIER2_CHANCE;
    public static final ModConfigSpec.DoubleValue REAWAKENING_TIER2_EP_BOOST;
    public static final ModConfigSpec.IntValue REAWAKENING_COOLDOWN_TICKS;

    // Module J: Nemesis, Betrayal & Hidden Allegiance
    public static final ModConfigSpec.BooleanValue NEMESIS_ENABLED;
    public static final ModConfigSpec.BooleanValue FACTION_ENABLED;
    public static final ModConfigSpec.IntValue FACTION_EMERGENT_CAP;
    public static final ModConfigSpec.DoubleValue FACTION_EMERGENT_CHANCE;
    public static final ModConfigSpec.DoubleValue NEMESIS_HIDDEN_ALLEGIANCE_CHANCE;
    public static final ModConfigSpec.IntValue NEMESIS_WARNING_RESENTMENT;
    public static final ModConfigSpec.IntValue NEMESIS_BETRAYAL_RESENTMENT;
    public static final ModConfigSpec.BooleanValue NEMESIS_ALLOW_ESCAPE;
    public static final ModConfigSpec.DoubleValue NEMESIS_ESCAPE_HP_THRESHOLD;
    public static final ModConfigSpec.IntValue NEMESIS_RETURN_COOLDOWN_TICKS;

    // Module K: Subordinate Corpse Rescue & Betrayal Theft
    public static final ModConfigSpec.BooleanValue CORPSE_RESCUE_ENABLED;
    public static final ModConfigSpec.IntValue CORPSE_RESCUE_MIN_HEARTS;
    public static final ModConfigSpec.BooleanValue CORPSE_RESCUE_ALLOW_RESENTFUL_RESCUER;
    public static final ModConfigSpec.IntValue CORPSE_RESCUE_DELAY_TICKS;
    public static final ModConfigSpec.DoubleValue CORPSE_RESCUE_RADIUS;
    public static final ModConfigSpec.BooleanValue CORPSE_RESCUE_BETRAYAL_THEFT_ENABLED;
    public static final ModConfigSpec.DoubleValue CORPSE_RESCUE_BETRAYAL_THEFT_CHANCE;

    // Module L: Named Weapon Legends & Unlosable Relics
    public static final ModConfigSpec.BooleanValue WEAPON_LEGENDS_ENABLED;
    public static final ModConfigSpec.IntValue WEAPON_LEGENDS_AWAKEN_KILLS;
    public static final ModConfigSpec.DoubleValue WEAPON_LEGENDS_RESURFACE_CHANCE;
    public static final ModConfigSpec.IntValue WEAPON_LEGENDS_VILLAGER_REACTION_COOLDOWN_TICKS;

    // Module M: Parent-Child Resentment & Mixed-Race Family Flavor
    public static final ModConfigSpec.BooleanValue FAMILY_DRAMA_ENABLED;
    public static final ModConfigSpec.DoubleValue FAMILY_DRAMA_CHILD_RESENTMENT_CHANCE;
    public static final ModConfigSpec.BooleanValue FAMILY_DRAMA_SINGLE_PARENT_RESENTMENT;
    public static final ModConfigSpec.BooleanValue FAMILY_DRAMA_AMBIENT_FLAVOR_ENABLED;
    public static final ModConfigSpec.IntValue FAMILY_DRAMA_AMBIENT_COOLDOWN_TICKS;

    // Module G: Kingdom & Rapid Colony Soft Integration
    public static final ModConfigSpec.BooleanValue KINGDOM_SOFT_HOOKS_ENABLED;

    // Module H: Visual Race Models & Slime Form Hooks
    public static final ModConfigSpec.BooleanValue RACE_VISUAL_HOOKS_ENABLED;

    // v0.2.0: Optional townsfolk doorway scale cap + coming-of-age moment
    public static final ModConfigSpec.DoubleValue MAX_TOWNSFOLK_SCALE;
    public static final ModConfigSpec.BooleanValue COMING_OF_AGE_EFFECT_ENABLED;


    // Phase 6 (v0.4.0): Advanced Boss & True Dragon AI, Elemental Affinity, Spell Circles, Pacts, Alerts & Gluttony
    public static final ModConfigSpec.BooleanValue BOSS_AI_ENABLED;
    public static final ModConfigSpec.DoubleValue BOSS_ADAPTIVE_MEMORY_DECAY;
    public static final ModConfigSpec.DoubleValue BOSS_PHASE2_HP_THRESHOLD;
    public static final ModConfigSpec.DoubleValue BOSS_PHASE3_HP_THRESHOLD;
    public static final ModConfigSpec.BooleanValue BOSS_ALLOW_DESTRUCTIVE_ANTI_CHEESE;
    public static final ModConfigSpec.DoubleValue BOSS_MAX_DPS_PERCENT_PER_SECOND;
    public static final ModConfigSpec.DoubleValue TRUE_DRAGON_HEALTH;
    public static final ModConfigSpec.BooleanValue TRUE_DRAGON_RIVALRY;
    public static final ModConfigSpec.BooleanValue ONE_DRAGON_PER_LINEAGE;
    public static final ModConfigSpec.IntValue OCEAN_GUARDIAN_DOMAIN_RADIUS;
    public static final ModConfigSpec.DoubleValue DRAGON_FORM_DAYS;
    public static final ModConfigSpec.DoubleValue PERSON_FORM_DAYS;
    public static final ModConfigSpec.BooleanValue TRUE_DRAGON_TRUE_DAMAGE;
    public static final ModConfigSpec.DoubleValue TRUE_DAMAGE_HEALTH_SHARE;
    public static final ModConfigSpec.BooleanValue DRAGON_FIGHTS_SCAR_LAND;
    public static final ModConfigSpec.BooleanValue DRAGON_FIGHTS_BREAK_BLOCKS;
    public static final ModConfigSpec.BooleanValue DRAGON_FORM_SPELLS;
    public static final ModConfigSpec.DoubleValue DRAGON_BLOW_TIMES;
    public static final ModConfigSpec.DoubleValue DRAGON_BLOW_SHARE;
    public static final ModConfigSpec.IntValue KINGDOMS_WAR_SAVE_SECONDS;
    public static final ModConfigSpec.IntValue DRAGON_STOPS_HEALING;
    public static final ModConfigSpec.BooleanValue DRAGON_TENSURA_SKILLS;
    public static final ModConfigSpec.IntValue DRAGON_DODGE;
    public static final ModConfigSpec.BooleanValue CHAOS_TRUE_DAMAGE;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ONE_PER_WORLD_BOSSES;
    public static final ModConfigSpec.BooleanValue NATURAL_VILLAGER_RACES;
    public static final ModConfigSpec.DoubleValue HUMAN_VILLAGE_SHARE;
    public static final ModConfigSpec.BooleanValue WILDERNESS_GOBLINS_ENABLED;
    public static final ModConfigSpec.DoubleValue WILDERNESS_GOBLIN_CHANCE;
    public static final ModConfigSpec.IntValue WILDERNESS_GOBLIN_INTERVAL;
    public static final ModConfigSpec.IntValue WILDERNESS_GOBLIN_CAP;
    public static final ModConfigSpec.BooleanValue NAMED_EVOLUTION;
    public static final ModConfigSpec.BooleanValue HOBGOBLINS_ARE_PEOPLE;
    public static final ModConfigSpec.DoubleValue NAMED_EVOLUTION_TIMES;

    public static final ModConfigSpec.BooleanValue ELEMENTAL_AFFINITY_ENABLED;
    public static final ModConfigSpec.DoubleValue ELEMENTAL_WEAKNESS_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue ELEMENTAL_RESISTANCE_MULTIPLIER;

    public static final ModConfigSpec.BooleanValue DRAGON_ENTITIES_ENABLED;
    public static final ModConfigSpec.BooleanValue DRAGON_SPELL_CIRCLES_ENABLED;
    public static final ModConfigSpec.BooleanValue BOSS_COMBAT_VFX_ENABLED;
    public static final ModConfigSpec.BooleanValue NATIVE_TENSURA_VFX_BLEND_ENABLED;
    public static final ModConfigSpec.BooleanValue NATIVE_IRONS_SPELLS_VFX_BLEND_ENABLED;
    public static final ModConfigSpec.IntValue MAX_VFX_PARTICLES_PER_CAST;
    public static final ModConfigSpec.BooleanValue DRAGON_BREATH_V042_ENABLED;
    public static final ModConfigSpec.BooleanValue DRAGON_BREATH_ALLOW_TERRAIN_GRIEFING;
    public static final ModConfigSpec.BooleanValue DRAGON_BREATH_STARDUST_NOVA_ENABLED;
    public static final ModConfigSpec.DoubleValue DRAGON_BREATH_BASE_MAX_MAGICULES;
    public static final ModConfigSpec.DoubleValue DRAGON_BREATH_BASE_REGEN_PER_TICK;
    public static final ModConfigSpec.DoubleValue DRAGON_BREATH_STARDUST_INTERRUPT_DAMAGE;
    public static final ModConfigSpec.BooleanValue DRAGON_HUMANOID_ADAPTER_ENABLED;
    public static final ModConfigSpec.BooleanValue DRAGON_PACT_SYSTEM_ENABLED;

    public static final ModConfigSpec.BooleanValue WORLD_BOSS_ALERTS_ENABLED;
    public static final ModConfigSpec.IntValue RESTLESS_DRAGON_ALERT_INTERVAL_TICKS;
    public static final ModConfigSpec.IntValue MONSTER_SWARM_ALERT_INTERVAL_TICKS;
    public static final ModConfigSpec.DoubleValue TITLED_BOSS_SPAWN_CHANCE;

    public static final ModConfigSpec.BooleanValue GLUTTONY_ESCALATION_ENABLED;
    public static final ModConfigSpec.IntValue GLUTTONY_ABSORPTION_THRESHOLD;
    public static final ModConfigSpec.IntValue GLUTTONY_WITHER_STORM_THRESHOLD;

    // Phase 7 (v0.5.0): Reputation Reactions & Add-on Coexistence
    public static final ModConfigSpec.BooleanValue REPUTATION_REACTIONS_ENABLED;
    public static final ModConfigSpec.BooleanValue DEMI_HUMAN_REACTION_ATTITUDES;
    public static final ModConfigSpec.BooleanValue REPUTATION_REACTION_CHAT_ENABLED;
    public static final ModConfigSpec.DoubleValue REPUTATION_REACTION_RADIUS;
    public static final ModConfigSpec.IntValue REPUTATION_REACTION_SCAN_INTERVAL_TICKS;
    public static final ModConfigSpec.IntValue REPUTATION_REACTION_COOLDOWN_TICKS;
    public static final ModConfigSpec.IntValue REPUTATION_KNEEL_HOLD_TICKS;
    public static final ModConfigSpec.BooleanValue RESPECT_EXTERNAL_MCA_SOCIAL_MODS;
    public static final ModConfigSpec.BooleanValue DEFER_REACTION_CHAT_TO_MCA_SOCIAL_EXPANSION;
    public static final ModConfigSpec.BooleanValue REQUIRE_NAMED_OR_EVOLVED_FOR_MONSTER_HUMANOID_SOCIAL;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.push("heirloomBlade");
        HEIRLOOM_AURA_ENABLED = b
            .comment("Enable the native Java Heirloom Blade dual-presence Resistance aura (disable if running the KubeJS script version).")
            .define("enabled", true);
        HEIRLOOM_BLADE_ITEM_ID = b
            .comment("Item registry ID of the Heirloom Blade.")
            .define("bladeItemId", "kubejs:hearthguard_heirloom_blade");
        HEIRLOOM_ANCHOR_RADIUS = b
            .comment("Radius (blocks) in which BOTH an MCA friend and a MineColonies guard must be present.")
            .defineInRange("anchorRadius", 16.0, 4.0, 64.0);
        HEIRLOOM_BUFF_RADIUS = b
            .comment("Radius (blocks) around the player receiving temporary Resistance when both anchors are active.")
            .defineInRange("buffRadius", 16.0, 4.0, 64.0);
        HEIRLOOM_FRIEND_MIN_HEARTS = b
            .comment("Minimum MCA hearts required to count as an MCA friend anchor.")
            .defineInRange("friendMinHearts", 50, 1, 1000);
        HEIRLOOM_RESISTANCE_AMPLIFIER = b
            .comment("Resistance potion amplifier (0 = Resistance I, 1 = Resistance II).")
            .defineInRange("resistanceAmplifier", 0, 0, 4);
        HEIRLOOM_RESISTANCE_TICKS = b
            .comment("Short Resistance duration (ticks) refreshed periodically so unloaded villagers never retain Resistance indefinitely (default 60 ticks = 3s).")
            .defineInRange("resistanceTicks", 60, 20, 200);
        HEIRLOOM_REFRESH_INTERVAL_TICKS = b
            .comment("Server tick cadence for periodic aura reconciliation (default 20 ticks = 1s; death/logout/dimension changes reconcile immediately).")
            .defineInRange("refreshIntervalTicks", 20, 1, 100);
        HEIRLOOM_REQUIRE_ADVANCEMENTS = b
            .comment("Require mca:friend, minecolonies:minecolonies/build_guard_tower, and tensura:low_magisteel to activate the aura.")
            .define("requireAdvancements", true);
        b.pop();

        b.push("descendantMagicInheritance");
        MAGIC_INHERITANCE_ENABLED = b
            .comment("Allow MCA children of players to inherit non-unique Tensura magic/skills and a fraction of parent EP/Magicules.")
            .define("enabled", true);
        SKIP_WORLD_UNIQUE_SKILLS = b
            .comment("Never duplicate world-unique skills tracked in Tensura ITrulyUnique storage.")
            .define("skipWorldUniqueSkills", true);
        SKIP_INTRINSIC_SKILLS = b
            .comment("Filter out intrinsic / race-bound Tensura skills (SkillType.INTRINSIC & TensuraRace intrinsic learnables) so they do not leak onto incompatible hybrids.")
            .define("skipIntrinsicSkills", true);
        CHILD_EP_INHERIT_RATIO = b
            .comment("Fraction of parent EP seeded onto a newborn descendant.")
            .defineInRange("childEpInheritRatio", 0.15, 0.0, 1.0);
        CHILD_MAGICULE_INHERIT_RATIO = b
            .comment("Fraction of parent Magicules seeded onto a newborn descendant.")
            .defineInRange("childMagiculeInheritRatio", 0.25, 0.0, 1.0);
        DESCENDANT_ACTIVE_CASTING_AI = b
            .comment("Enable combat spellcasting AI goal on MCA villagers/descendants with inherited Tensura skills.")
            .define("activeCastingAi", true);
        DESCENDANT_CASTING_MODE = b
            .comment("How descendant Tensura casting interacts with melee/bow AI: COEXIST (cast alongside melee), YIELD (only cast outside melee range), SUPPRESS (hold standoff distance while casting).")
            .defineEnum("castingMode", CastingMode.COEXIST);
        DESCENDANT_CAST_COOLDOWN_TICKS = b
            .comment("Minimum ticks between descendant Tensura combat skill casts.")
            .defineInRange("castCooldownTicks", 80, 20, 1200);
        DESCENDANT_CAST_RANGE = b
            .comment("Maximum range (blocks) at which descendants cast inherited Tensura skills.")
            .defineInRange("castRange", 16.0, 4.0, 48.0);
        DESCENDANT_CAST_MIN_MAGICULES = b
            .comment("Minimum magicule reserve required before a descendant attempts a Tensura skill cast.")
            .defineInRange("castMinMagicules", 20.0, 0.0, 1000000.0);
        b.pop();

        b.push("raceCompatibility");
        RACE_COMPATIBILITY_ENABLED = b
            .comment("Enforce natural birth vs. adoption compatibility rules based on parents' Tensura races.")
            .define("enabled", true);
        ALLOW_HUMAN_LIKE_CROSS_BIRTH = b
            .comment("Allow natural birth between any two races in #tensura:races/human_like (Human, Elf, Dwarf, Merfolk, Beastfolk).")
            .define("allowHumanLikeCrossBirth", true);
        ENABLE_CUSTOM_HYBRID_RACES = b
            .comment("Allow eligible compatible cross-race pairs to roll custom ManasCore hybrid races when registered.")
            .define("enableCustomHybridRaces", false);
        INCOMPATIBLE_RACE_TAGS = b
            .comment("Tensura race tags that cannot naturally conceive with mortal/different-category races and redirect to Adoption.")
            .defineListAllowEmpty(
                "incompatibleRaceTags",
                List.of("tensura:races/slime", "tensura:races/undead", "tensura:races/daemon", "tensura:races/spiritual"),
                o -> o instanceof String s && !s.isBlank()
            );
        b.pop();

        b.push("descendantReputation");
        DESCENDANT_REPUTATION_ENABLED = b
            .comment("Enable optional parent-to-child village reputation carryover and True Demon Lord / Hero lineage aura.")
            .define("enabled", false);
        REPUTATION_CARRYOVER_RATIO = b
            .comment("Fraction of parent village reputation carried over to descendants as initial heart respect.")
            .defineInRange("reputationCarryoverRatio", 0.35, 0.0, 1.0);
        LINEAGE_AURA_RADIUS = b
            .comment("Radius (blocks) of the True Demon Lord / True Hero descendant lineage aura.")
            .defineInRange("lineageAuraRadius", 12.0, 4.0, 32.0);
        LINEAGE_AURA_INTERVAL_TICKS = b
            .comment("Server tick interval for applying the descendant lineage aura (short 60-tick effects).")
            .defineInRange("lineageAuraIntervalTicks", 40, 20, 200);
        b.pop();

        b.push("pvpGuardDefense");
        PVP_GUARD_DEFENSE_ENABLED = b
            .comment("Allow MCA guards and following family members to defend their player against hostile PvP aggressors.")
            .define("enabled", true);
        PVP_AGGRESSOR_MEMORY_TICKS = b
            .comment("How long (ticks) a player who attacked your owner remains a valid PvP retaliation target.")
            .defineInRange("aggressorMemoryTicks", 400, 40, 6000);
        PVP_DEFENSE_RADIUS = b
            .comment("Radius (blocks) around a victim in which friendly MCA guards and family members respond to a PvP aggressor.")
            .defineInRange("defenseRadius", 24.0, 8.0, 64.0);
        b.pop();

        b.push("companionSpellcasting");
        IRONS_SPELLS_MCA_BRIDGE_ENABLED = b
            .comment("Enable soft-dependency Iron's Spells 'n Spellbooks casting bridge for designated MCA mage villagers.")
            .define("ironsSpellsMcaBridgeEnabled", true);
        IRONS_SPELLS_COOLDOWN_TICKS = b
            .comment("Minimum ticks between Iron's Spells companion casts.")
            .defineInRange("ironsSpellsCooldownTicks", 100, 20, 1200);
        IRONS_SPELLS_CAST_RANGE = b
            .comment("Maximum range (blocks) for MCA Iron's Spells companion casting.")
            .defineInRange("ironsSpellsCastRange", 16.0, 4.0, 48.0);
        IRONS_SPELLS_ALLOWED_SPELLS = b
            .comment("Permitted spell IDs for adult MCA NPC learning and casting; a villager still must acquire each concrete spell. Supports \"namespace:*\" wildcards, e.g. \"cataclysm_spellbooks:*\" or \"grandsigil:*\".")
            .defineListAllowEmpty(
                "allowedSpells",
                List.of(
                    "irons_spellbooks:*",
                    "wind_spellbooks:*"
                ),
                o -> o instanceof String s && !s.isBlank()
            );
        IRONS_SPELLS_MAGE_PROFESSIONS = b
            .comment("MCA/Vanilla villager profession IDs eligible to use the Iron's Spells companion bridge.")
            .defineListAllowEmpty(
                "mageProfessions",
                List.of("minecraft:cleric", "minecraft:librarian", "mca:cultist"),
                o -> o instanceof String s && !s.isBlank()
            );
        IRONS_SPELLS_ALLOW_ADDON_SPELLS = b
            .comment("Automatically add every enabled spell registered by installed Iron's Spells add-ons (cataclysm_spellbooks, grandsigil, monsters_and_spellbooks, fivecelestialpillars, somakespells, aether_spellbooks, alshanex_familiars, gtbcs_geomancy_plus, irons_apothic, reliquified_irons_spellbooks, kubejs_irons_spells) to the MCA companion casting pool.")
            .define("allowAddonSpells", true);
        IRONS_SPELLS_DENIED_SPELLS = b
            .comment("Blocklist of Iron's Spells IDs (or \"namespace:*\" wildcards) that MCA companion casters must never cast. Applied last, after allowedSpells and add-on expansion. Example: ban a world-scale ultimate with \"grandsigil:ice_age\".")
            .defineListAllowEmpty(
                "deniedSpells",
                List.of(),
                o -> o instanceof String s && !s.isBlank()
            );
        b.pop();

        b.push("kingdomIntegration");
        KINGDOM_SOFT_HOOKS_ENABLED = b
            .comment("Enable soft-dependency hooks for MCA: Kingdoms, MineColonies: War 'n Nobility, PoliticsMod, and pack ecosystem mods.")
            .define("enabled", true);
        b.pop();

        b.push("visualModelsAndMorph");
        RACE_VISUAL_HOOKS_ENABLED = b
            .comment("Enable client visual trait & slime player model hooks. Default true: ships with clean makeshift models (translucent bouncy slime-gel shell, elven ears, beast tail, daemon horns) that Astra's final models can replace via RaceVisualHooks.registerRendererHook(...).")
            .define("enabled", true);
        b.pop();

        b.push("townsfolkScaleAndComingOfAge");
        MAX_TOWNSFOLK_SCALE = b
            .comment("Optional ceiling for the Minecraft Attributes.SCALE of raced MCA villagers (VillagerEntityMCA). 0.0 (default) = uncapped, so canonical Giant 1.35-1.50x heights stay exact. When > 0.0, the final SCALE is clamped to this value so Giants and other tall races fit through 2-block MineColonies doorways (e.g. 1.0 keeps everyone at or below standard MCA villager SCALE).")
            .defineInRange("maxTownsfolkScale", 0.0, 0.0, 16.0);
        COMING_OF_AGE_EFFECT_ENABLED = b
            .comment("Play a one-time subtle sparkle/happy-villager particle puff and gentle chime when a raced MCA villager reaches adulthood and unlocks an adult-only trait (adult-male Dwarf beard, Ogre/Daemon horns, Dragonewt/Harpy wings).")
            .define("comingOfAgeEffect", true);
        b.pop();

        b.push("npcReawakening");
        REAWAKENING_ENABLED = b
            .comment("Enable Module I: Near-Death NPC Reawakening for combat-engaged MCA villagers (tier 0 -> 1 -> 2, strictly capped).")
            .define("enabled", true);
        REAWAKENING_TIER1_HP_THRESHOLD = b
            .comment("HP fraction at or below which Tier 1 Reawakening can trigger (0.25 = 25% max HP).")
            .defineInRange("tier1HealthThreshold", 0.25, 0.05, 0.75);
        REAWAKENING_TIER1_CHANCE = b
            .comment("Chance (0.0..1.0) for Tier 1 Reawakening when threshold is crossed.")
            .defineInRange("tier1Chance", 0.20, 0.0, 1.0);
        REAWAKENING_TIER1_EP_BOOST = b
            .comment("Tensura EP bonus granted on Tier 1 Reawakening (when Tensura is loaded).")
            .defineInRange("tier1EpBoost", 1500.0, 0.0, 1000000.0);
        REAWAKENING_TIER2_HP_THRESHOLD = b
            .comment("HP fraction at or below which Tier 2 Reawakening can trigger (0.20 = 20% max HP).")
            .defineInRange("tier2HealthThreshold", 0.20, 0.05, 0.75);
        REAWAKENING_TIER2_CHANCE = b
            .comment("Chance (0.0..1.0) for rarer Tier 2 Reawakening with mini-boss title.")
            .defineInRange("tier2Chance", 0.15, 0.0, 1.0);
        REAWAKENING_TIER2_EP_BOOST = b
            .comment("Tensura EP bonus granted on Tier 2 Reawakening (when Tensura is loaded).")
            .defineInRange("tier2EpBoost", 5000.0, 0.0, 5000000.0);
        REAWAKENING_COOLDOWN_TICKS = b
            .comment("Minimum ticks after Tier 1 before Tier 2 Reawakening can trigger.")
            .defineInRange("cooldownTicks", 600, 20, 72000);
        b.pop();

        b.push("nemesisBetrayal");
        NEMESIS_ENABLED = b
            .comment("Enable Module J: Nemesis, Betrayal & Hidden Allegiance for MCA villagers.")
            .define("enabled", true);
        FACTION_ENABLED = b.comment("Enable bounded persistent hidden faction alliance, owner and real opposition mechanics.").define("factionsEnabled", true);
        FACTION_EMERGENT_CAP = b.comment("Maximum emergent factions founded by actual betrayed elite villagers, including historical owners.").defineInRange("emergentFactionCap", 4, 0, 8);
        FACTION_EMERGENT_CHANCE = b.comment("Chance for a qualified proven veteran betrayal to found an emergent faction.").defineInRange("emergentFactionChance", 0.2, 0.0, 1.0);
        NEMESIS_HIDDEN_ALLEGIANCE_CHANCE = b
            .comment("Chance (0.0..1.0) for a newly evaluated teen or adult MCA villager to roll a subtle hidden allegiance rank.")
            .defineInRange("hiddenAllegianceChance", 0.08, 0.0, 1.0);
        NEMESIS_WARNING_RESENTMENT = b
            .comment("Resentment score (0..100) at which the visible lead-up warning fires once.")
            .defineInRange("warningResentment", 60, 10, 95);
        NEMESIS_BETRAYAL_RESENTMENT = b
            .comment("Resentment score (0..100) at which the villager flips hostile to the specific player.")
            .defineInRange("betrayalResentment", 85, 20, 100);
        NEMESIS_ALLOW_ESCAPE = b
            .comment("Allow betrayed Nemeses to smoke-bomb escape at low HP and return stronger later.")
            .define("allowNemesisEscape", true);
        NEMESIS_ESCAPE_HP_THRESHOLD = b
            .comment("HP fraction at or below which a betrayed Nemesis triggers smoke-bomb escape.")
            .defineInRange("escapeHpThreshold", 0.20, 0.05, 0.50);
        NEMESIS_RETURN_COOLDOWN_TICKS = b
            .comment("Minimum ticks after escape before a Nemesis can respawn near their grudge target.")
            .defineInRange("returnCooldownTicks", 6000, 100, 240000);
        b.pop();

        b.push("corpseRescue");
        CORPSE_RESCUE_ENABLED = b
            .comment("Enable Module K: Subordinate Corpse Rescue & Betrayal Theft.")
            .define("enabled", true);
        CORPSE_RESCUE_MIN_HEARTS = b
            .comment("Minimum MCA hearts for a non-family friend to qualify as a loyal rescuer.")
            .defineInRange("minRescueHearts", 40, 0, 500);
        CORPSE_RESCUE_ALLOW_RESENTFUL_RESCUER = b
            .comment("Allow a nearby resentful family member or villager to respond when no loyal rescuer is present.")
            .define("allowResentfulRescuer", true);
        CORPSE_RESCUE_DELAY_TICKS = b
            .comment("Cinematic delivery delay in ticks (60 = 3s) before rescued items arrive after respawn.")
            .defineInRange("rescueDelayTicks", 60, 0, 1200);
        CORPSE_RESCUE_RADIUS = b
            .comment("Search radius (blocks) around death site for an eligible MCA rescuer.")
            .defineInRange("rescueRadius", 64.0, 8.0, 256.0);
        CORPSE_RESCUE_BETRAYAL_THEFT_ENABLED = b
            .comment("Allow resentful rescuers (resentment >= 50 or negative MCA hearts) to steal your best gear and vanish into NemesisRegistry.")
            .define("betrayalTheftEnabled", true);
        CORPSE_RESCUE_BETRAYAL_THEFT_CHANCE = b
            .comment("Chance (0.0..1.0) for a resentful rescuer to trigger Betrayal Theft.")
            .defineInRange("betrayalTheftChance", 0.65, 0.0, 1.0);
        b.pop();

        b.push("weaponLegends");
        WEAPON_LEGENDS_ENABLED = b
            .comment("Enable Module L: Named Weapon Legends & Unlosable Relics.")
            .define("enabled", true);
        WEAPON_LEGENDS_AWAKEN_KILLS = b
            .comment("Kills required on a custom-named weapon to awaken it into an Unbreakable Named Legend.")
            .defineInRange("awakenKillThreshold", 50, 1, 10000);
        WEAPON_LEGENDS_RESURFACE_CHANCE = b
            .comment("Chance (0.0..1.0) for a lost Legendary Weapon to resurface on a Tier-2 Reawakened NPC or returning Nemesis.")
            .defineInRange("resurfaceChance", 0.50, 0.0, 1.0);
        WEAPON_LEGENDS_VILLAGER_REACTION_COOLDOWN_TICKS = b
            .comment("Cooldown ticks per villager between contextual reactions to a player's awakened Legendary Weapon.")
            .defineInRange("villagerReactionCooldownTicks", 2400, 100, 72000);
        b.pop();

        b.push("familyDrama");
        FAMILY_DRAMA_ENABLED = b
            .comment("Enable Module M: Parent-Child Resentment & Mixed-Race / High-Lineage Family Flavor.")
            .define("enabled", true);
        FAMILY_DRAMA_CHILD_RESENTMENT_CHANCE = b
            .comment("Chance (0.0..1.0) for a newborn descendant to roll initial childhood resentment.")
            .defineInRange("childResentmentChance", 0.15, 0.0, 1.0);
        FAMILY_DRAMA_SINGLE_PARENT_RESENTMENT = b
            .comment("When true, childhood resentment targets one parent instead of both.")
            .define("singleParentResentment", true);
        FAMILY_DRAMA_AMBIENT_FLAVOR_ENABLED = b
            .comment("Enable lightweight periodic ambient remarks near mixed-race or high-lineage descendants.")
            .define("ambientFlavorEnabled", true);
        FAMILY_DRAMA_AMBIENT_COOLDOWN_TICKS = b
            .comment("Cooldown ticks per villager between ambient family flavor lines.")
            .defineInRange("ambientCooldownTicks", 3600, 200, 72000);
        b.pop();


        b.push("bossAi");
        BOSS_AI_ENABLED = b
            .comment("Enable v0.4.0 Adaptive Tactical Boss & True Dragon AI (BossTacticalBrain, 3-phase state machine, counter-tactics).")
            .define("enabled", true);
        BOSS_ADAPTIVE_MEMORY_DECAY = b
            .comment("Exponential decay factor per observation sample for PlayerCombatMemory and ThreatTable.")
            .defineInRange("adaptiveMemoryDecay", 0.94, 0.50, 0.995);
        BOSS_PHASE2_HP_THRESHOLD = b
            .comment("HP ratio threshold for transitioning from TERRITORIAL to AWAKENED phase.")
            .defineInRange("phase2HpThreshold", 0.65, 0.35, 0.90);
        BOSS_PHASE3_HP_THRESHOLD = b
            .comment("HP ratio threshold for transitioning from AWAKENED to CATASTROPHE phase.")
            .defineInRange("phase3HpThreshold", 0.30, 0.10, 0.60);
        BOSS_ALLOW_DESTRUCTIVE_ANTI_CHEESE = b
            .comment("Allow Seismic Slam to shatter narrow 1-block cheese pillars beneath players (also respects mobGriefing game rule).")
            .define("allowDestructiveAntiCheese", true);
        BOSS_MAX_DPS_PERCENT_PER_SECOND = b
            .comment("Rolling 20-tick (1-second) max HP damage fraction a True Dragon can take per second (0.0 disables cap; /kill and void always bypass).")
            .defineInRange("maxDpsPercentPerSecond", 0.12, 0.0, 1.0);
        TRUE_DRAGON_HEALTH = b
            .comment("Health of a grown Storm, Frost or Scorch True Dragon. The elemental ones get 1.15x, Chaos 1.5x, titled bosses more on top. Above 1024 this needs AttributeFix.")
            .defineInRange("trueDragonHealth", 20000.0, 100.0, 500000.0);
        TRUE_DRAGON_RIVALRY = b
            .comment("Wild grown True Dragons attack other True Dragons near them, until one is beaten.")
            .define("trueDragonRivalry", true);
        ONE_DRAGON_PER_LINEAGE = b
            .comment("Only one living True Dragon of each kind in the whole world. Commands can still make more, for testing.")
            .define("oneTrueDragonPerLineage", true);
        OCEAN_GUARDIAN_DOMAIN_RADIUS = b.comment("Water guardian safety distance from another True Dragon roost and last observed position.").defineInRange("oceanGuardianDomainRadius", 128, 64, 512);
        DRAGON_FORM_DAYS = b
            .comment("Minecraft days a True Dragon that can take human form spends as a dragon before it changes by itself. 0 = never changes by itself.")
            .defineInRange("daysInDragonForm", 3.0, 0.0, 1000.0);
        PERSON_FORM_DAYS = b
            .comment("Minecraft days it then spends as a person.")
            .defineInRange("daysInHumanForm", 2.0, 0.05, 1000.0);
        TRUE_DRAGON_TRUE_DAMAGE = b
            .comment("In their last phase, the narrow breath ray and the ultimate roar of True Dragons ignore armor, enchantments and potions.")
            .define("trueDamageEnabled", true);
        TRUE_DAMAGE_HEALTH_SHARE = b
            .comment("Those moves also take this share of the victim's full health.")
            .defineInRange("trueDamageHealthShare", 0.05, 0.0, 0.5);
        DRAGON_FIGHTS_SCAR_LAND = b
            .comment("Fights with wild True Dragons burn, freeze or tear up natural ground. Never near villages or on built blocks. Also needs mobGriefing.")
            .define("fightsScarTheLand", true);
        DRAGON_FIGHTS_BREAK_BLOCKS = b
            .comment("When a wild True Dragon fights another dragon, their attacks tear craters. Most only break natural ground away from villages; a Chaos dragon breaks anything, villages too. Chests are never broken. Also needs mobGriefing.")
            .define("dragonFightsBreakBlocks", true);
        DRAGON_FORM_SPELLS = b
            .comment("True Dragons also cast Iron's Spells of their element in dragon form. What they throw is several times bigger than usual.")
            .define("spellsInDragonForm", true);
        DRAGON_BLOW_TIMES = b
            .comment("Everything a wild True Dragon hits with does this many times its damage. Bonded dragons keep their old strength.")
            .defineInRange("bossDamageMultiplier", 3.0, 1.0, 100.0);
        DRAGON_BLOW_SHARE = b
            .comment("And at least this share of the victim's full health, before armor. Claws and teeth take half again as much, other dragons lose much less.")
            .defineInRange("bossDamageHealthShare", 0.08, 0.0, 1.0);
        DRAGON_TENSURA_SKILLS = b
            .comment("True Dragons know skills of Tensura's own bosses: resistances, immunity to their own element, regeneration and Ultra Instinct, which dodges.")
            .define("trueDragonsKnowTensuraSkills", true);
        DRAGON_DODGE = b
            .comment("Chance in percent that a True Dragon dodges a blow or a shot, on top of the 10 from Ultra Instinct. A Chaos Dragon dodges twice this.")
            .defineInRange("trueDragonDodgePercent", 10, 0, 45);
        DRAGON_STOPS_HEALING = b
            .comment("Whatever a True Dragon wounds cannot heal for so many seconds. Players are left out. 0 = off.")
            .defineInRange("trueDragonsStopHealingSeconds", 5, 0, 60);
        CHAOS_TRUE_DAMAGE = b
            .comment("Everything the Chaos True Dragon hits with goes through armor, enchantments, potions, barriers and resistances.")
            .define("chaosDragonTrueDamage", true);
        KINGDOMS_WAR_SAVE_SECONDS = b
            .comment("MCA Kingdoms freezes the game for a moment every 2 seconds to save its village wars. This makes it wait so many seconds between them. 2 = leave it alone.")
            .defineInRange("mcaKingdomsWarSaveSeconds", 60, 2, 3600);
        ONE_PER_WORLD_BOSSES = b
            .comment("Bosses that may appear by themselves only once in a world, and never again after they die. With @spawner behind the name it never appears in the wild, only from its own spawner. Eggs, commands and summoning items always work.")
            .defineListAllowEmpty("onePerWorldBosses", List.of("foxboss_leon_cromwell:leon_cromwell@spawner", "foxboss:milim", "tensura_neb:luminous_valentine"), () -> "", o -> o instanceof String);
        b.pop();

        b.push("naturalRaces");
        NATURAL_VILLAGER_RACES = b
            .comment("New villages can belong to goblins, orcs, slimes, dwarves, elves, beastfolk, ogres or lizardmen. Villagers that already exist never change.")
            .define("enabled", true);
        HUMAN_VILLAGE_SHARE = b
            .comment("How many of the new villages are human.")
            .defineInRange("humanVillageShare", 0.5, 0.0, 1.0);
        HOBGOBLINS_ARE_PEOPLE = b
            .comment("Every hobgoblin of Tensura becomes an MCA villager with the hobgoblin race. It keeps its name, master, strength, skills and gear.")
            .define("hobgoblinsArePeople", true);
        NAMED_EVOLUTION = b
            .comment("A villager of any race gets stronger when a strong player names it through Tensura, and goblins, orcs, ogres, lizardmen, lesser daemons and giants evolve.")
            .define("namedVillagersEvolve", true);
        NAMED_EVOLUTION_TIMES = b
            .comment("How many times the full magicules of the one being named the player needs for that. A weaker player still gives the name and the bond.")
            .defineInRange("timesStrongerToEvolve", 2.0, 1.0, 1000.0);
        b.pop();

        b.push("wildernessMcaGoblins");
        WILDERNESS_GOBLINS_ENABLED = b.comment("Occasional new native MCA adult goblin/hobgoblin people outside known settlements; never converts native Tensura goblins.")
            .define("enabled", true);
        WILDERNESS_GOBLIN_CHANCE = b.comment("Per world attempt, not per player or chunk. Default eight percent.")
            .defineInRange("chance", 0.08, 0.0, 1.0);
        WILDERNESS_GOBLIN_INTERVAL = b.comment("Minimum world attempt spacing in ticks; loaded daylight only.")
            .defineInRange("intervalTicks", 1200, 200, 24000);
        WILDERNESS_GOBLIN_CAP = b.comment("World-wide living encounter cap, including unloaded identities. Disabled spawning does not remove anyone.")
            .defineInRange("livingCap", 16, 0, 64);
        b.pop();

        b.push("elementalAffinity");
        ELEMENTAL_AFFINITY_ENABLED = b
            .comment("Enable 8x8 Elemental Affinity weakness/resistance matrix on dragons and bosses.")
            .define("enabled", true);
        ELEMENTAL_WEAKNESS_MULTIPLIER = b
            .comment("Damage multiplier for super-effective elemental matchups.")
            .defineInRange("weaknessMultiplier", 1.35, 1.0, 3.0);
        ELEMENTAL_RESISTANCE_MULTIPLIER = b
            .comment("Damage multiplier for resisted elemental matchups.")
            .defineInRange("resistanceMultiplier", 0.70, 0.1, 1.0);
        b.pop();

        b.push("dragonEntities");
        DRAGON_ENTITIES_ENABLED = b
            .comment("Enable v0.4.0 True Dragons, Secondary Drakes/Wyvern, Hatchlings, and Hollow Eggs.")
            .define("enabled", true);
        DRAGON_SPELL_CIRCLES_ENABLED = b
            .comment("Enable animated 8-element spell circle network cues and client rendering.")
            .define("spellCirclesEnabled", true);
        BOSS_COMBAT_VFX_ENABLED = b
            .comment("Enable v0.4.1 Boss Combat VFX (breath beam, roar shockwave, ground fissure, elemental spire, chaos rift).")
            .define("bossCombatVfxEnabled", true);
        NATIVE_TENSURA_VFX_BLEND_ENABLED = b
            .comment("Blend native Tensura: Reincarnated runtime particles with Boss Combat VFX when Tensura is installed.")
            .define("nativeTensuraVfxBlendEnabled", true);
        NATIVE_IRONS_SPELLS_VFX_BLEND_ENABLED = b
            .comment("Blend native Iron's Spells 'n Spellbooks runtime particles with Boss Combat VFX when installed.")
            .define("nativeIronsSpellsVfxBlendEnabled", true);
        MAX_VFX_PARTICLES_PER_CAST = b
            .comment("Hard per-cast particle budget for coordinated Boss Combat VFX bursts (0..120).")
            .defineInRange("maxVfxParticlesPerCast", 36, 0, 120);
        DRAGON_HUMANOID_ADAPTER_ENABLED = b
            .comment("Enable identity-preserving Dragon <-> Humanoid form transitions.")
            .define("humanoidAdapterEnabled", true);
        DRAGON_PACT_SYSTEM_ENABLED = b
            .comment("Enable the 3-path difficult Dragon Pact system (explicitly rejects feed-to-tame).")
            .define("pactSystemEnabled", true);
        b.pop();

        b.push("dragonBreath");
        DRAGON_BREATH_V042_ENABLED = b
            .comment("Enable v0.4.2 True Dragon breath redesign (internal magicule reserve, Focused Discharge vs. Wide Sustained Breath, mouth/hand anchor sync, 8-element profiles).")
            .define("enabled", true);
        DRAGON_BREATH_ALLOW_TERRAIN_GRIEFING = b
            .comment("Allow True Dragon breath discharges to ignite/frost terrain blocks (default false for safety; also requires mobGriefing game rule).")
            .define("allowBreathTerrainGriefing", false);
        DRAGON_BREATH_STARDUST_NOVA_ENABLED = b
            .comment("Allow the optional rare high-tier Drago Nova-inspired Stardust Ultimate for dragons that have explicitly unlocked the rare Stardust lineage/skill.")
            .define("stardustNovaEnabled", true);
        DRAGON_BREATH_BASE_MAX_MAGICULES = b
            .comment("Base spendable internal magicule reserve for True Dragon breath attacks (strictly separate from Tensura EP).")
            .defineInRange("baseMaxMagicules", 150.0, 40.0, 2000.0);
        DRAGON_BREATH_BASE_REGEN_PER_TICK = b
            .comment("Base internal magicule regeneration per server tick once post-cast recovery finishes.")
            .defineInRange("baseRegenPerTick", 0.35, 0.05, 20.0);
        DRAGON_BREATH_STARDUST_INTERRUPT_DAMAGE = b
            .comment("Counterplay stagger damage threshold required during the 44-tick Stardust Nova telegraph to interrupt the cast.")
            .defineInRange("stardustInterruptDamage", 18.0, 4.0, 500.0);
        b.pop();

        b.push("worldBossAlerts");
        WORLD_BOSS_ALERTS_ENABLED = b
            .comment("Enable periodic Restless Dragon and Monster Swarm world alerts.")
            .define("enabled", true);
        RESTLESS_DRAGON_ALERT_INTERVAL_TICKS = b
            .comment("Ticks between periodic Restless Dragon world alerts (0 disables periodic broadcasts).")
            .defineInRange("restlessDragonIntervalTicks", 24000, 0, 720000);
        MONSTER_SWARM_ALERT_INTERVAL_TICKS = b
            .comment("Ticks between periodic Monster Swarm world alerts (0 disables periodic broadcasts).")
            .defineInRange("monsterSwarmIntervalTicks", 36000, 0, 720000);
        TITLED_BOSS_SPAWN_CHANCE = b
            .comment("Chance (0.0..1.0) for a naturally spawned True Dragon to elevate into a Rare Titled Boss Dragon.")
            .defineInRange("titledBossSpawnChance", 0.15, 0.0, 1.0);
        b.pop();

        b.push("gluttonyEscalation");
        GLUTTONY_ESCALATION_ENABLED = b
            .comment("Enable Gluttony-tier boss absorption & escalation (Orc Disaster -> Wither Storm progression hook).")
            .define("enabled", true);
        GLUTTONY_ABSORPTION_THRESHOLD = b
            .comment("Kills/absorptions required for a Gluttony boss to reach Orc Disaster Awakening tier.")
            .defineInRange("absorptionThreshold", 5, 1, 500);
        GLUTTONY_WITHER_STORM_THRESHOLD = b
            .comment("Kills/absorptions required to reach Wither Storm Calamity tier.")
            .defineInRange("witherStormThreshold", 15, 2, 1000);
        b.pop();

        b.push("reputationReactions");
        DEMI_HUMAN_REACTION_ATTITUDES=b.comment("Individual fictional demi-human first-impression attitudes; never modifies MCA relationships or makes races hostile.").define("demiHumanReactionAttitudes",true);
        REPUTATION_REACTIONS_ENABLED = b
            .comment("Enable v0.5.0 Reputation Reactions (kneel, deep bow, guard salute, cower, legendary weapon presentation).")
            .define("enabled", true);
        REPUTATION_REACTION_CHAT_ENABLED = b
            .comment("Emit built-in standalone offline generic dialogue lines when NPCs react (requires zero AI mods).")
            .define("chatEnabled", true);
        REPUTATION_REACTION_RADIUS = b
            .comment("Horizontal scan radius (blocks) around players for nearby humanoid NPCs to react.")
            .defineInRange("radius", 12.0, 3.0, 48.0);
        REPUTATION_REACTION_SCAN_INTERVAL_TICKS = b
            .comment("Server ticks between reputation reaction proximity scans.")
            .defineInRange("scanIntervalTicks", 40, 20, 600);
        REPUTATION_REACTION_COOLDOWN_TICKS = b
            .comment("Per-NPC cooldown (ticks) before the same NPC performs another automatic reputation reaction.")
            .defineInRange("cooldownTicks", 600, 40, 72000);
        REPUTATION_KNEEL_HOLD_TICKS = b
            .comment("Ticks to hold the continuous kneel_loop clip before transitioning seamlessly into kneel_exit.")
            .defineInRange("kneelHoldTicks", 64, 0, 600);
        RESPECT_EXTERNAL_MCA_SOCIAL_MODS = b
            .comment("Coexistence: yield overlapping MCA heart/chat mutations when external MCA social mods (such as MCA Social Expansion) are installed.")
            .define("respectExternalMcaSocialMods", true);
        DEFER_REACTION_CHAT_TO_MCA_SOCIAL_EXPANSION = b
            .comment("Coexistence: suppress Hearthwright's automatic reaction chat lines when MCA Social Expansion is detected, while still playing physical reaction animations.")
            .define("deferReactionChatToMcaSocialExpansion", true);
        REQUIRE_NAMED_OR_EVOLVED_FOR_MONSTER_HUMANOID_SOCIAL = b
            .comment("Lore accuracy: wild non-humanoid monsters/dragons in beast form do not perform humanoid reputation reactions until named/evolved into humanoid form.")
            .define("requireNamedOrEvolvedForMonsterHumanoidSocial", true);
        b.pop();

        b.push("chaosDragonRitual");
        CHAOS_RITUAL_ENABLED = b
            .comment("Enable the v0.6.1 player-only ritual: kills made while carrying a minecraft:dragon_egg charge it until it awakens as a Chaos Dragon Egg.")
            .define("enabled", true);
        CHAOS_RITUAL_REQUIRED_CHARGE = b
            .comment("Charge points required for a carried Ender Dragon Egg to awaken into a Chaos Dragon Egg.")
            .defineInRange("requiredCharge", 50, 1, 100000);
        CHAOS_RITUAL_NORMAL_POINTS = b
            .comment("Charge points granted per normal hostile mob killed by the carrying player.")
            .defineInRange("normalMobPoints", 1, 0, 10000);
        CHAOS_RITUAL_ELITE_POINTS = b
            .comment("Charge points granted per mini-boss / elite hostile killed by the carrying player.")
            .defineInRange("eliteMobPoints", 5, 0, 10000);
        CHAOS_RITUAL_BOSS_POINTS = b
            .comment("Charge points granted per boss killed by the carrying player.")
            .defineInRange("bossPoints", 15, 0, 10000);
        b.pop();


        b.push("goblinSociety");
        GOBLIN_SOCIETY_ENABLED = b
            .comment("Master toggle for v0.6.2 Clean-Room Tensura Goblin Society (camps, raids, kidnapping/rescue, scepter, inheritance).")
            .define("enabled", true);
        GOBLIN_TENSURA_COMPAT_ENABLED = b
            .comment("Respect named, tamed, and player-allied Tensura goblins (never attack or recruit them into hostile raids).")
            .define("tensuraGoblinCompatEnabled", true);
        GOBLIN_CAMPS_ENABLED = b
            .comment("Enable Forest Goblin Camps with 1 Goblin King, 3 captive villagers, and an adoptable Straw Cradle.")
            .define("forestCampsEnabled", false);
        GOBLIN_CAMP_MIN_VILLAGE_DISTANCE = b
            .comment("Minimum distance (blocks) between Forest Goblin Camps and villages / other camps.")
            .defineInRange("campMinVillageDistance", 160, 32, 1024);
        GOBLIN_CAMP_SPAWN_CHANCE = b
            .comment("Per-interval probability of generating a Forest Goblin Camp when a player is in a forest away from villages.")
            .defineInRange("campSpawnChance", 0.06, 0.0, 1.0);
        GOBLIN_RAIDS_ENABLED = b
            .comment("Enable wandering 9-goblin village raid warbands (3 Common, 3 Hobgoblin, 3 Leaders).")
            .define("wanderingRaidsEnabled", true);
        GOBLIN_RAID_KILL_LIVESTOCK = b
            .comment("Allow raiding goblins to kill nearby livestock.")
            .define("raidsKillLivestock", true);
        GOBLIN_RAID_DESTROY_CROPS = b
            .comment("Allow raiding goblins to destroy nearby crops.")
            .define("raidsDestroyCrops", true);
        GOBLIN_RAID_INTERVAL_TICKS = b
            .comment("Tick cadence for periodic Goblin Society camp/raid checks.")
            .defineInRange("raidCheckIntervalTicks", 6000, 200, 72000);
        GOBLIN_KIDNAPPING_ENABLED = b
            .comment("Allow Goblin Leaders to kidnap eligible MCA/vanilla villagers in-place (zero entity replacement).")
            .define("kidnappingEnabled", true);
        GOBLIN_PROTECT_PLAYER_FAMILY = b
            .comment("Protect a player's spouse and children from Goblin kidnapping.")
            .define("protectPlayerFamily", true);
        GOBLIN_ESCAPE_TIMER_TICKS = b
            .comment("Ticks before a fleeing Goblin Leader escapes with a captive and leaves a Missing Person Poster (default 3600 = 3 minutes).")
            .defineInRange("escapeTimerTicks", 3600, 100, 72000);
        GOBLIN_RESCUE_REPUTATION_BONUS = b
            .comment("Base Hearthwright reputation standing & MCA heart bonus awarded for rescuing an abducted villager.")
            .defineInRange("rescueReputationBonus", 25, 1, 200);
        GOBLIN_KING_RALLY_ENABLED = b
            .comment("Allow Goblin Kings (wild or scepter-crowned) at <=50% HP to trigger Royal Rally combat buffs for nearby goblins.")
            .define("kingRallyEnabled", true);
        GOBLIN_KING_RALLY_THRESHOLD = b
            .comment("HP fraction at or below which a Goblin King triggers Royal Rally (default 0.50).")
            .defineInRange("kingRallyHpThreshold", 0.50, 0.10, 0.90);
        GOBLIN_KING_RALLY_COOLDOWN_TICKS = b
            .comment("Cooldown ticks between Royal Rally triggers.")
            .defineInRange("kingRallyCooldownTicks", 300, 20, 6000);
        GOBLIN_KING_RALLY_RADIUS = b
            .comment("Radius (blocks) around a Goblin King that receives Royal Rally combat buffs.")
            .defineInRange("kingRallyRadius", 20.0, 4.0, 64.0);
        GOBLIN_HOBGOBLIN_SHIELD_ENABLED = b
            .comment("Enable Hobgoblin frontal melee/projectile shield-blocking on cooldown.")
            .define("hobgoblinShieldEnabled", true);
        GOBLIN_HOBGOBLIN_SHIELD_COOLDOWN_TICKS = b
            .comment("Cooldown ticks between Hobgoblin shield blocks.")
            .defineInRange("hobgoblinShieldCooldownTicks", 60, 10, 600);
        GOBLIN_SCEPTER_CROWNING_ENABLED = b
            .comment("Allow using the Goblin King's Scepter to crown a player-allied Goblin as an allied Goblin King.")
            .define("scepterCrowningEnabled", true);
        GOBLIN_SPAWN_CUSTOM_CAMPS = b
            .comment("v0.6.3: spawn Hearthwright's own custom Forest Goblin Camps. Default false: Tensura's existing goblin villages remain the sole goblin camps.")
            .define("spawnCustomGoblinCamps", false);
        GOBLIN_NATIVE_TENSURA_SOCIETY = b
            .comment("v0.6.3: run Goblin Society features on Tensura: Reincarnated's own tensura:goblin entities (raids, kidnapping, king designation) instead of Hearthwright custom goblins.")
            .define("nativeTensuraGoblinSociety", true);
        GOBLIN_SEED_TENSURA_VILLAGES = b
            .comment("v0.6.3: add a Straw Cradle (adoptable Goblin Baby) and restrained female MCA captives inside Tensura goblin villages without building new camps.")
            .define("seedTensuraGoblinVillages", true);
        GOBLIN_RAID_BASE_CHANCE = b
            .comment("v0.6.3: base chance per rare scheduler check for a wandering Tensura goblin raid while the forest is balanced (lore: raids are rare).")
            .defineInRange("raidBaseChance", 0.02, 0.0, 1.0);
        GOBLIN_RAID_DISTURBANCE_CHANCE = b
            .comment("v0.6.3: chance per scheduler check when a lore disturbance is active nearby (hostile/angered True Dragon, awakened Chaos Dragon, or boss/disaster-class threat).")
            .defineInRange("raidDisturbanceChance", 0.15, 0.0, 1.0);
        GOBLIN_RAID_DISTURBANCE_RADIUS = b
            .comment("v0.6.3: radius (blocks) searched around a player for lore disturbance sources.")
            .defineInRange("raidDisturbanceRadius", 128.0, 16.0, 512.0);
        GOBLIN_RAID_MIN_COOLDOWN_TICKS = b
            .comment("v0.6.3: minimum ticks between naturally scheduled raids in a world (default 72000 = 3 in-game days).")
            .defineInRange("raidMinCooldownTicks", 72000, 1200, 2400000);
        GOBLIN_RAID_MALE_ONLY = b
            .comment("v0.6.3: only male Tensura goblins/hobgoblins join raids and attack squads; female goblins stay at the Tensura goblin camps.")
            .define("raidMaleOnly", true);
        GOBLIN_INHERITANCE_ENABLED = b
            .comment("Enable Goblin offspring inheritance rules (inherits tensura:goblin race and ~90% male chance across generations).")
            .define("goblinInheritanceEnabled", true);
        GOBLIN_MALE_CHANCE = b
            .comment("Male probability for Goblin offspring when goblinInheritanceEnabled is true (default 0.90).")
            .defineInRange("goblinMaleChance", 0.90, 0.0, 1.0);
        b.pop();

        b.push("stories");
        STORIES_ENABLED = b
            .comment("Let villagers call players for help with a story of their own: a camp outside the village, a leader to talk to, several endings. Needs MCA: Quests. Operators can always start one with /hearthwright_story start.")
            .define("enabled", true);
        STORY_CHANCE_PER_MINUTE = b
            .comment("Chance per minute that a story begins while a player is in a village where nothing else is going on (0.04 = about once in 25 minutes).")
            .defineInRange("chancePerMinute", 0.04, 0.0, 1.0);
        STORY_REST_DAYS = b
            .comment("In-game days a village stays quiet after a story. Each story also has its own, longer rest before it comes back to the same village.")
            .defineInRange("villageRestDays", 2.0, 0.0, 100.0);
        STORY_MAX_AT_ONCE = b
            .comment("How many stories can go on in the world at the same time.")
            .defineInRange("maxAtOnce", 2, 1, 16);
        b.pop();

        b.push("unifiedBodyPhysics");
        UNIFIED_PHYSICS_ENABLED = b
            .comment("Master toggle for v0.6.3 unified client-side spring-damper body physics across OG MCA, TOI, and Hearthwright adult body modes (adult-only, clothed).")
            .define("enabled", true);
        UNIFIED_PHYSICS_APPLY_OG_MCA = b.comment("Apply unified physics to the OG MCA body mode.").define("applyToOgMca", true);
        UNIFIED_PHYSICS_APPLY_TOI = b.comment("Apply unified physics to the Trade of Immersion (TOI) body mode.").define("applyToToi", true);
        UNIFIED_PHYSICS_APPLY_HEARTHWRIGHT = b.comment("Apply unified physics to the Hearthwright voxel body mode.").define("applyToHearthwright", true);
        UNIFIED_PHYSICS_STIFFNESS = b.comment("Spring stiffness (higher = snappier return to rest).").defineInRange("stiffness", 52.0, 10.0, 400.0);
        UNIFIED_PHYSICS_DAMPING = b.comment("Spring damping (higher = less oscillation).").defineInRange("damping", 5.0, 1.0, 80.0);
        UNIFIED_PHYSICS_MAX_DISPLACEMENT = b.comment("Maximum displacement of the clothed response (model units, subtle).").defineInRange("maxDisplacement", 1.8, 0.0, 2.0);
        UNIFIED_PHYSICS_ARMOR_DAMPENING = b.comment("Response multiplier while wearing chest armor (0 = fully suppressed, 1 = no dampening).").defineInRange("armorDampeningFactor", 0.45, 0.0, 1.0);
        UNIFIED_PHYSICS_LANDING_IMPULSE_SCALE = b.comment("Scale of the landing impulse.").defineInRange("landingImpulseScale", 2.0, 0.0, 4.0);
        UNIFIED_PHYSICS_YAW_SWAY_SCALE = b.comment("Scale of lateral sway from body yaw rotation.").defineInRange("yawSwayScale", 1.8, 0.0, 4.0);
        UNIFIED_PHYSICS_DEFER_IF_EXTERNAL = b
            .comment("If true and MCA: Female Gender Physics (mcabp) is installed, Hearthwright yields unified physics to it (avoids double physics). Default false: Hearthwright owns unified physics.")
            .define("deferIfExternalPhysicsPresent", false);
        b.pop();

        DragonHumanizationConfig.define(b);
        HumanoidSocialConfig.define(b);
        shadow(b);
        b.push("crossReverie");
        CROSS_REVERIE_TERRAIN=b.comment("White Nova terrain conversion and Apocalypse Abyss's small rubble crater, on loaded natural ground only: never near villages, chests or other blocks with contents, claims and buildings. Off: the land stays as it was.").define("whiteNovaTerrain",true);
        CROSS_REVERIE_TRUE_DAMAGE=b.comment("Annihilation Sphere and the tendrils of Gravity Abyss deal a capped share of their damage as true damage that bypasses armor and resistances.").define("annihilationTrueDamage",true);
        CROSS_REVERIE_TRUE_DAMAGE_CAP=b.comment("Maximum true damage per Annihilation Sphere hit, and per stab of Gravity Abyss's tendrils.").defineInRange("annihilationTrueDamageCap",400.0,0.0,10000.0);
        CROSS_REVERIE_MULTIPLEX_COPIES=b.comment("Maximum number of spell copies Multiplex Magic splits into, one per enemy. The main target takes full damage and each other copy half.").defineInRange("multiplexCopies",5,1,8);
        CROSS_REVERIE_MULTIPLEX_WAIT=b.comment("Seconds a Multiplex Magic portal waits for a projectile before closing. An empty close refunds half the cost.").defineInRange("multiplexPortalSeconds",6,1,9);
        b.push("abyssalThrone");
        THRONE_ENABLED=b.comment("Grant Demon Lord from Another World and allow Abyssal Throne.").define("enabled",true);
        THRONE_RADIUS=b.comment("Abyssal Throne domain radius in blocks.").defineInRange("radius",48,8,64);
        THRONE_COST=b.comment("Fraction of maximum magicules Abyssal Throne costs.").defineInRange("magiculeCost",.80,.05,1.0);
        THRONE_COOLDOWN=b.comment("Abyssal Throne cooldown in seconds.").defineInRange("cooldownSeconds",600,0,7200);
        THRONE_INSTANT_KILL=b.comment("Non-boss hostiles inside the domain are defeated outright. Off: they take the spell's ordinary damage.").define("defeatNonBosses",true);
        THRONE_BOSS_TRUE=b.comment("Bosses take capped true damage. Off: they take the spell's ordinary damage.").define("bossTrueDamage",true);
        THRONE_TRUE_CAP=b.comment("Maximum true damage per boss or player hit.").defineInRange("trueDamageCap",2000.0,0.0,100000.0);
        THRONE_PROTECT_PLAYERS=b.comment("Players are never affected by Abyssal Throne. Off: legal PvP targets take capped damage.").define("protectPlayers",true);
        THRONE_BIND=b.comment("Chains drag enemies inside the domain upward; survivors return to where they stood.").define("bindEnemies",true);
        THRONE_CUTSCENE=b.comment("Play the Abyssal Throne cutscene.").define("cutscene",true);
        THRONE_SKY=b.comment("Draw the blood-red dome, black sun and eclipse.").define("domainSky",true);
        THRONE_CHASM=b.comment("Draw the fake abyssal cracks on the ground. No blocks are ever changed.").define("fakeChasm",true);
        THRONE_METEORS=b.comment("Draw fake meteors and falling stars.").define("meteors",true);
        THRONE_SHADOW=b.comment("Draw the giant demon lord shadow.").define("demonShadow",true);
        THRONE_SEALS=b.comment("Draw the crown-and-throne sky seal and the seals under enemies.").define("seals",true);
        THRONE_CHAINS=b.comment("Draw the chains of black light.").define("chains",true);
        THRONE_SPACE=b.comment("Show the space backdrop and planets during the cutscene climax.").define("spaceClimax",true);
        THRONE_FLASH=b.comment("End the climax in a blinding white flash.").define("whiteFlash",true);
        THRONE_SHATTER=b.comment("The sky of the domain cracks and falls apart when it ends.").define("shatter",true);
        b.pop();
        b.pop();
        SPEC = b.build();
    }

    // The Shadow Slime
    /** What the Atomics may break. */
    public enum ShadowDestruction { OFF, LAND, EVERYTHING }
    public static ModConfigSpec.BooleanValue CROSS_REVERIE_TERRAIN, CROSS_REVERIE_TRUE_DAMAGE;
    public static ModConfigSpec.DoubleValue CROSS_REVERIE_TRUE_DAMAGE_CAP;
    public static ModConfigSpec.BooleanValue THRONE_ENABLED,THRONE_INSTANT_KILL,THRONE_BOSS_TRUE,THRONE_PROTECT_PLAYERS,THRONE_BIND,THRONE_CUTSCENE,THRONE_SKY,THRONE_CHASM,THRONE_METEORS,THRONE_SHADOW,THRONE_SEALS,THRONE_CHAINS,THRONE_SHATTER,THRONE_SPACE,THRONE_FLASH;
    public static ModConfigSpec.IntValue THRONE_RADIUS,THRONE_COOLDOWN,CROSS_REVERIE_MULTIPLEX_COPIES;
    public static ModConfigSpec.IntValue CROSS_REVERIE_MULTIPLEX_WAIT;
    public static int multiplexWait(){return SPEC.isLoaded()?CROSS_REVERIE_MULTIPLEX_WAIT.get():6;}
    public static int multiplexCopies(){return SPEC.isLoaded()?CROSS_REVERIE_MULTIPLEX_COPIES.get():5;}
    public static ModConfigSpec.DoubleValue THRONE_COST,THRONE_TRUE_CAP;
    public static boolean throne(ModConfigSpec.BooleanValue v){return !SPEC.isLoaded()||v.get();}
    public static ModConfigSpec.BooleanValue SHADOW_SLIME;
    public static ModConfigSpec.DoubleValue SHADOW_OWNER_CHANCE, SHADOW_CHANCE, SHADOW_POWER, SHADOW_VOICE_VOLUME, SHADOW_CHARGE_VOLUME, SHADOW_RELEASE_VOLUME, SHADOW_BLAST_VOLUME;
    public static ModConfigSpec.IntValue SHADOW_ATOMIC_SIZE, SHADOW_BOX, SHADOW_BIOME_SIZE, SHADOW_WORLD_SIZE, SHADOW_GALAXY_SIZE, SHADOW_BUDGET, SHADOW_RECOVERY_RING_COLOR;
    public static ModConfigSpec.EnumValue<ShadowDestruction> SHADOW_DESTRUCTION, SHADOW_RELEASE_DESTRUCTION, SHADOW_WORLD_DESTRUCTION;
    public static ModConfigSpec.BooleanValue SHADOW_WORDS, SHADOW_CINEMA, SHADOW_DEBRIS, SHADOW_SPIRITS;

    private static void shadow(ModConfigSpec.Builder b) {
        b.push("shadowSlime");
        SHADOW_SLIME = b.comment("Slime players pick their color and can change between slime and human form, and black slimes may awaken the shadow in them.").define("enabled", true);
        SHADOW_OWNER_CHANCE = b.comment("One-time chance at first black slime color selection to reserve the sole hidden trait in this world. Failed rolls cannot be retried by reset.").defineInRange("ownerChance", 0.20, 0.0, 1.0);
        SHADOW_CHANCE = b.comment("Chance that the dark answers a black slime who was nearly killed by something stronger, asked once per Minecraft day. It grows by 0.15 every time it stays silent. 1 = always.")
            .defineInRange("awakeningChance", 0.35, 0.0, 1.0);
        SHADOW_POWER = b.comment("How hard every Atomic hits. 2 = twice as hard.").defineInRange("blastPower", 1.0, 0.1, 100.0);
        SHADOW_DESTRUCTION = b.comment("What Atomic may destroy.",
            "OFF: it only hurts enemies, no block breaks.",
            "LAND: a crater in wild land. Villages, buildings and the ground they stand on, and everything within nine blocks of a chest, bed, furnace or sign stay.",
            "EVERYTHING: the crater takes every block a pickaxe can break, houses too. Chests with something in them only fall to the bottom, with all they hold.",
            "Only enemies are ever hurt, by any of the Atomics: never players, villagers, family, companions, pets or animals.").defineEnum("atomicDestruction", ShadowDestruction.LAND);
        SHADOW_RELEASE_DESTRUCTION = b.comment("What All-Range Atomic (Full Release) may destroy: OFF, LAND or EVERYTHING, the same as above. All-Range Atomic (Controlled) never breaks anything.")
            .defineEnum("fullReleaseDestruction", ShadowDestruction.EVERYTHING);
        SHADOW_WORLD_DESTRUCTION = b.comment("What the World Buster may destroy: OFF, LAND or EVERYTHING, the same as above.")
            .defineEnum("worldBusterDestruction", ShadowDestruction.EVERYTHING);
        SHADOW_ATOMIC_SIZE = b.comment("How far the crater of Atomic reaches, in blocks.").defineInRange("atomicCrater", 10, 3, 32);
        SHADOW_BOX = b.comment("All-Range Atomic (Controlled): from the middle of its box to a wall, in blocks.").defineInRange("boxSize", 16, 8, 32);
        SHADOW_BIOME_SIZE = b.comment("All-Range Atomic (Full Release): how far it reaches, in blocks. 96 is about the size of a small biome.").defineInRange("fullReleaseRadius", 96, 24, 256);
        SHADOW_WORLD_SIZE = b.comment("World Buster: how far it reaches, in blocks.").defineInRange("worldBusterRadius", 120, 24, 256);
        SHADOW_GALAXY_SIZE = b.comment("Almighty Atomic: how far enemies are hurt, in blocks. It happens out in space and never breaks a block.").defineInRange("almightyRadius", 120, 24, 256);
        SHADOW_SPIRITS = b.comment("World Buster: a Full Release slime needs a spirit of every common element (earth, flame, space, water, wind) for it.").define("worldBusterNeedsSpirits", true);
        SHADOW_BUDGET = b.comment("Milliseconds per tick the server may spend on a crater. More: it is done sooner. Less: other things run smoother meanwhile.").defineInRange("craterMillisecondsPerTick", 10, 1, 45);
        SHADOW_WORDS = b.comment("Before an Atomic opens its words are spoken and written on the screen, and enemies near it stand still until then. Off: it opens at once.").define("words", true);
        SHADOW_VOICE_VOLUME = b.comment("Atomic dialogue volume. 0 = mute; does not change attack timing.").defineInRange("voiceVolume", 1.0, 0.0, 1.0);
        SHADOW_CHARGE_VOLUME = b.comment("Continuous charging and incantation energy volume.").defineInRange("chargeVolume", 1.0, 0.0, 1.0);
        SHADOW_RELEASE_VOLUME = b.comment("Pre-release compression whoosh volume.").defineInRange("releaseVolume", 1.0, 0.0, 1.0);
        SHADOW_BLAST_VOLUME = b.comment("Impact and pressure-wave or healing sound volume.").defineInRange("blastVolume", 1.0, 0.0, 1.0);
        SHADOW_RECOVERY_RING_COLOR = b.comment("Recovery Atomic overhead halo RGB; default green, aura remains purple.").defineInRange("recoveryRingColor", 0x42FF86, 0, 0xFFFFFF);
        SHADOW_DEBRIS = b.comment("Visual flying energy-carried fragments in Full Release. Off disables only cosmetic cubes; the terrain changes directly and never spawns block drops in either mode.").define("cosmeticDebris", true);
        SHADOW_CINEMA = b.comment("All-Range Atomic (Full Release), World Buster and Almighty Atomic: whoever lets it go sees it like in a film. Sneaking ends that at any time.").define("cinematic", true);
        b.pop();
    }

    private SuperPatchConfig() {}
}
