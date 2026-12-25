# Cross-Mod Boss Encounter Adapters (Source-Only Design Spec)

Status: **Draft design & data spec** (`tools/stories/adapters/cross_mod_bosses.json`) for branch `gemini/roleplay-stories-batch-3`, stacked cleanly on verified `claude/tonight` (`02f5db239ecd8c9c2e14300685eaffaa17d8a765`).

This document does **not** alter existing Java runtime classes, add forced spawns, replace native mod entities, or hard-depend on any optional mod. Native encounter trigger wiring, registry checks, and `.268` GameTest verification remain owned by **Astra (`Esau’s ChatGPT`)**.

## Design Guardrails

1. **Zero forced spawns:** Adapters never spawn bosses or inject structures into chunks. They react only to confirmed in-world evidence produced by normal play (primarily player-attributed native boss kills via the existing death-evidence allowlist in PR #18 / `claude/tonight`).
2. **Zero entity replacements:** Native bosses keep their exact AI, loot tables, advancements, health bars, and GeckoLib/model animations.
3. **Fail-closed optional gating:** Each adapter requires `ModList.get().isLoaded(mod_id)` and exact registry presence check for each `entity_type_id` before evaluating. Missing mods skip silently with zero log spam.
4. **No mid-combat MCA parley on bosses:** Default `parley_policy` is `never_parley_living_boss` (or `rumor_only_when_hostile` for territorial/mythic bosses). Village storygivers react *after* the boss death evidence is recorded—never pausing or freezing an active boss fight with an MCA menu.
5. **Bounded evidence record:** Every kill record carries only `{victim_uuid, killer_player_uuid, entity_type_id, dimension_id, world_day}`. Duplicate UUIDs or non-player kills are rejected.

## Covered Optional Mod Families (6 Adapters)

| Adapter ID | `mod_id` | Event Family | Candidate Linked Stories | Parley Policy |
| --- | --- | --- | --- | --- |
| `cataclysm_monolith_and_harbinger` | `cataclysm` | `#33` | `deep_forge_patent`, `daemon_gate_contract` | `never_parley_living_boss` |
| `mowziesmobs_territory_bosses` | `mowziesmobs` | `#34` | `ironclad_toll_bridge`, `soul_spore_quarantine` | `rumor_only_when_hostile` |
| `born_in_chaos_night_threats` | `born_in_chaos_v1` | `#35` | `midnight_wake`, `daemon_gate_contract` | `never_parley_living_boss` |
| `twilightforest_progression_bosses` | `twilightforest` | `#36` | `forbidden_press`, `relic_commission` | `never_parley_living_boss` |
| `bomd_eldritch_bosses` | `bosses_of_mass_destruction` | `#36` | `soul_spore_quarantine`, `daemon_gate_contract` | `never_parley_living_boss` |
| `iceandfire_dragon_and_myth_bosses` | `iceandfire` | `#13` | `gilded_scale`, `border_ransom` | `rumor_only_when_hostile` |

Note: Exact runtime entity IDs should be verified against the active pack's registry dump during Astra's `.268` integration pass (same pattern as PR #18's `born_in_chaos_v1:fallen_chaos_knight` FakePlayer test).

## Suggested Native Handoff Contract (When Ready)

1. Load `tools/stories/adapters/cross_mod_bosses.json` only after confirming `mod_id` is loaded.
2. When a player-attributed boss kill matches an adapter's `entity_ids`, record the bounded evidence entry into the existing per-world store.
3. Expose a read-only predicate (e.g., `hasBossEvidence(playerUuid, adapterId)` or `hasEntityEvidence(playerUuid, entityTypeId)`) so future Skyrim-style story triggers can unlock follow-up rumors or alter story weights without writing a second reputation/mana ledger.
4. Keep story files free of unfinalized trigger keys until trigger schema field names are locked.
