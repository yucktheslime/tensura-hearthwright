# Outlaws, Bandits & Grim Kingdoms Integration Adapters

Isolated, source-only, identity-preserving encounter adapters for the three frontier-threat mods added to Esau's active 246-mod pack (*Akashic Hearthwright Combined - Combat Controls*).

- **Base branch:** `rodwave/hearthwright-playable-rc` (`94dece4fcbf1fa1b2820fae973c76013049f6752`, PR #33)
- **Package:** `dev.yucktheslime.tensurahearthwright.modules.roleplay.outlaws`
- **Existing files modified:** **0** (story JSONs, shared engine, roads/title/expedition lanes, and locked dragon/egg/baby assets untouched)

## Hard Invariants

1. **Identity-preserving:** Tracks the live entity `UUID`; never clones or replaces entities.
2. **Fail-closed:** Returns empty/ignored if the optional mod is absent, the entity is unregistered or dead, the player is in combat, or `effectiveHostility >= parleyThreshold`.
3. **Zero side effects:** No forced spawns (`addFreshEntity`, `spawn`), no forced chunks (`setChunkForced`), no entity removal/conversion (`discard`, `convertTo`), and no second reward authority (`addItem`, `giveExperiencePoints`).
4. **No fabricated IDs:** Publicly unverified `banditsnotoriety:*` entity IDs are **not** hardcoded.

## Verified Facts vs. Explicit Verification Gaps

| Lane | Mod / Pack Version | What Is Verified | Explicit Verification Gap |
| --- | --- | --- | --- |
| `mca_outlaws` | **MCA Illagers to Outlaws** `0.3.1` (`mcaoutlaws`, Coding_Potato) | Redraws vanilla illagers (`minecraft:pillager`, `minecraft:vindicator`, `minecraft:evoker`, `minecraft:illusioner`) as MCA humans without changing entity IDs. Unarmed spawn/disarm defaults (10%), emerald redemption, `minecraft:evoker` never surrenders. | Exact Java event/API classes inside `mcaoutlaws-neoforge-1.21.1-0.3.1.jar` were not decompiled. |
| `grim_kingdoms` | **Grim Kingdoms: Lost Structures & Ruins** (HardWater, 2 mods installed) | Structure namespace `grim_kingdoms` (e.g., `grim_kingdoms:blackridge_watch`). Vanilla Edition adds zero new items or entities; populates castles/forts with vanilla mobs. | Exact JAR filenames, `neoforge.mods.toml` `modId`s, and versions of the two installed Grim Kingdoms mods need local pack inspection. |
| `bandits_notoriety` | **Bandits: Notoriety** `1.0.0-beta.8` (dukbagee, jar prefix `banditsnotoriety`) | Tier 1–4 bandits, unique leaders, notorious raids after sleep, and low-health fleeing Defectors. | Exact `neoforge.mods.toml` `modId`, entity type registry IDs, and Defector/Notoriety Java APIs for `1.0.0-beta.8` are not publicly documented. |

## Files Added

- `src/main/java/dev/yucktheslime/tensurahearthwright/modules/roleplay/outlaws/OutlawBanditGrimPolicy.java` — pure Java fail-closed classification, surrender check, bounded UUID cooldown/dedup `EncounterLedger`.
- `src/main/java/dev/yucktheslime/tensurahearthwright/modules/roleplay/outlaws/OutlawBanditGrimCatalog.java` — pure Java lane metadata & native MCA quest hook descriptors.
- `src/main/java/dev/yucktheslime/tensurahearthwright/modules/roleplay/outlaws/OutlawBanditGrimEncounterAdapter.java` — source-only NeoForge read-only adapter wrapping `ModList.get().isLoaded(...)` and `BuiltInRegistries.ENTITY_TYPE`.
- `tools/stories/adapters/outlaws_bandits_grim.json` — machine-readable manifest mirroring the verified facts & gaps.
- `verification/outlaw-adapters/OutlawBanditGrimPolicyTest.java` — standalone Java unit test runner (zero external dependencies).
- `tools/adapters/check_outlaw_adapters.py` — Python static validator (JSON schema, Java syntax/brace balance, forbidden-call scan, zero fake IDs, mirrored policy contract checks).

## Integration Contract for Astra

Call `OutlawBanditGrimEncounterAdapter.evaluateLoadedEntity(...)` from an existing loaded-entity callback or gossip/recon path. Route any returned `NativeEncounterOffer` into Hearthwright's single authoritative quest bridge (`McaAddonRoleplayBridge` / `BossAftermathQuests` / `WorldEventRouting`) so MCA: Quests remains the sole owner of objectives and payouts.

Before promoting `bandits_notoriety` or `grim_kingdoms` from runtime-namespace matching to pinned IDs, inspect the exact `neoforge.mods.toml` and `data/*/worldgen/structure/` / entity registrations inside the active pack JARs and run a real Java 21 / NeoForge `.211` compile plus `.268` GameTest pass.
