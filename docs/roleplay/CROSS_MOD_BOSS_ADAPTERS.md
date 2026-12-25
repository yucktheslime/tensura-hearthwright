# Cross-Mod Boss Encounter Adapters (Source-Only Design Spec)

Status: **Draft design & data spec** (`tools/stories/adapters/cross_mod_bosses.json`) covering the 246-mod pack update reported in `g9mhmt1d6t` (`m_TGbvmk1Wwe9Lv9aN`).

This document does **not** alter existing Java runtime classes, add forced spawns, replace native mod entities, or hard-depend on any optional mod. Native encounter trigger wiring, registry checks, and `.268` GameTest verification remain owned by **Astra (`Esau’s ChatGPT`)**.

## 246-Mod Pack Update (`Akashic Hearthwright Combined - Combat Controls`)

Six newly added mods noted by Claude (`m_TGbvmk1Wwe9Lv9aN`) — **none** add invented boss IDs here; all remain fail-closed / optional until verified against the live pack registry:

| Newly Added Mod | Story / Adapter Implication | Guardrail |
| --- | --- | --- |
| **Great Sage `0.0.7.1`** | Informational/guidance flavor only | Zero duplicate magicule/skill authority |
| **Bandits: Notoriety `1.0.0-beta.8`** | Complements outlaw/raider notoriety and road-ambush rumors | Single authoritative standing ledger; read-only check when verified |
| **AtariKafa Roads `1.0.1`** | Provides physical road network for town-to-town MCA travelers & Adventurers (`m_rpIzQhMVNSTKS6bT`, `m_H00EJCdAZ0Y0OAka`) | Travelers keep persistent UUIDs; never teleport or force chunks |
| **Two Grim Kingdoms mods** | Optional hostile/dark-kingdom flavor & worldgen backdrops | Registry-verify entity IDs before binding any boss adapter |
| **MCA Wandering Trader Compat** | Aligns wandering trader encounters with native MCA social context | Zero entity replacement; preserve native trade tables |

## Design Guardrails

1. **Zero forced spawns:** Adapters never spawn bosses or inject structures into chunks. They react only to confirmed in-world evidence produced by normal play (primarily player-attributed native boss kills via the existing death-evidence allowlist).
2. **Zero entity replacements:** Native bosses keep their exact AI, loot tables, advancements, health bars, and animations.
3. **Fail-closed optional gating:** Each adapter requires `ModList.get().isLoaded(mod_id)` and exact registry presence check for each `entity_type_id` before evaluating. Missing mods skip silently with zero log spam.
4. **No mid-combat MCA parley on bosses:** Default `parley_policy` is `never_parley_living_boss` (or `rumor_only_when_hostile` for territorial/mythic bosses). Village storygivers react *after* boss death evidence is recorded—never pausing an active boss fight with an MCA menu.
5. **Bounded evidence record:** Every kill record carries only `{victim_uuid, killer_player_uuid, entity_type_id, dimension_id, world_day}`. Duplicate UUIDs or non-player kills are rejected.

## Covered Optional Mod Families (6 Verified-Schema Adapters)

| Adapter ID | `mod_id` | Event Family | Candidate Linked Stories | Parley Policy |
| --- | --- | --- | --- | --- |
| `cataclysm_monolith_and_harbinger` | `cataclysm` | `#33` | `deep_forge_patent`, `daemon_gate_contract`, `outer_boss_breach` | `never_parley_living_boss` |
| `mowziesmobs_territory_bosses` | `mowziesmobs` | `#34` | `ironclad_toll_bridge`, `soul_spore_quarantine` | `rumor_only_when_hostile` |
| `born_in_chaos_night_threats` | `born_in_chaos_v1` | `#35` | `midnight_wake`, `daemon_gate_contract` | `never_parley_living_boss` |
| `twilightforest_progression_bosses` | `twilightforest` | `#36` | `forbidden_press`, `relic_commission` | `never_parley_living_boss` |
| `bomd_eldritch_bosses` | `bosses_of_mass_destruction` | `#36` | `soul_spore_quarantine`, `daemon_gate_contract` | `never_parley_living_boss` |
| `iceandfire_dragon_and_myth_bosses` | `iceandfire` | `#13` | `gilded_scale`, `border_ransom`, `wyvern_awakening_rumor` | `rumor_only_when_hostile` |
