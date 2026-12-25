# Legendary expansion compiled candidate (pending .268 in-world GameTest)
Baseline exact user-authorized source archive SHA-256 c9b6b33bc247c7dab92b5ed5414f74870dfd8e524fd02c83b1a5d3763cd9f175. Tested baseline remains unchanged. First isolated expansion full Java21 / NeoForge 21.1.211 Gradle build SUCCEEDED. Updated optional stack live GameTest pending; not a release.

## Gameplay contracts
- Eight existing minor traits and six original majors retained. 12 new majors below. One major, six total existing slots, no codec migration necessary. UUID-only weighted selection at awakening; neither custom name nor final victim changes the roll, including Wither and Ender Dragon. Final victim stays as permanent title lore; no fake kill from commands/gamble.
- Actual direct hostile boss death can rarely awaken at 5%, or actual existing named-weapon milestone (normal 50 kills/use configured threshold). Boss classification uses existing real boss rules/boss-bar, not the old health-only stat count. Same kill event recorded once. No hard links to Tensura/MCA.
- Non-OP player command: `/hearthwright legend forge` previews cost/chance and native balance, `/hearthwright legend forge confirm` explicit paid attempt using one eligible unawakened custom-named weapon. Default 100,000 existing native magicules, 10% chance. Successful exact stack snapshot saved, no fake kills; failures consume cost, keep item/progress. Insufficient/unavailable native API, disabled module, uneligible item, reroll attempt fail closed without cost. Existing OP-only `legend awaken [power]` retains explicit selection for tests. Existing list, resurface remain OP.
- Lost legends: existing eligible returning nemesis/Tier-2 NPC route stays. Rare actual spawned hostile, non-dragon non-MCA untamed Mob with empty main hand can acquire exact existing LOST snapshot (default 0.1%), guaranteed equipment drop, never crafts a new UUID. Snapshot validation checks internal awakened UUID; extended item expiry no longer marks live item LOST.
- Original 6: genocide, true_edge, sovereign_vitality, life_reaver, skyfall, abyssal_feast. Expanded 12: 
  - death_sentence: direct damaging hit marks one victim by wielder + legend UUID, matching second damaging hit executes. Persistent mark, no timer.
  - glacial_prison: primary receives severe slowness/weakness/freeze.
  - storm_vortex: nearby enemy pull + lift/levitation.
  - inferno_eruption: nearby enemies burn and take magical eruption damage.
  - thunder_chain: nearby secondary enemies take arcing magic damage.
  - void_rift: nearby enemies pulled into disabling damaging gravity.
  - seismic_pulse: nearby enemies pushed outward + shockwave damage.
  - tidal_cage: nearby enemies slowed/fatigued/darkened and driven down.
  - echo_strike: primary receives an extra magical strike equal to actual original health damage.
  - adaptive_aegis: 75% reduction to combat-source health damage while wielding.
  - death_ward: survive fatal strike, half health, 60-second holder-persistent recharge.
  - sovereign_rally: wielder and nearby owned/teamed/named allies receive Strength VI/Speed III/Regeneration IV short refreshed buffs.
- Each strike uses confirmed positive direct melee damage Post; secondary actions execute at server tick end with a guarded chain, so no secondary recursion/progression. New AoE scans max 24 matching local entities, bounded ranges 8–16 blocks; existing Genocide intentionally unchanged and uncapped by this new budget. No player/MCA/tamed/pacted/named-allied collateral per existing enemy predicate. No generated blocks, explosions, real terrain damage or new mana system.
- Visual owner Claude may add language entries/tooltips/VFX independently via `LegacyWeaponRules.MAJOR_IDS`, `displayName(String)`, `description(String)`. No client asset edits.

## Config keys (weapon traits spec)
`expandedLegendaryPowers` default true (new allocation only, saved powers intact); `bossAwakeningChance` .05; `magiculeForgeEnabled` true; `magiculeForgeCost` 100000; `magiculeForgeChance` .10; `lostLegendEnemyEnabled` true; `lostLegendEnemyChance` .001. Existing master/major/progression settings remain. 
## Validation checkpoint
Weighted selector/legacy test: 1,000,032 pure assertions, all 18 observed across 100k UUIDs, Wither and Ender Dragon/variant do not alter roll. Existing elemental transaction suite 216,497 pure checks. Full .211 build successful (22s on second invocation after attaching expected pinned optional compileOnly jars). All five compiled test suites pass: 1,000,032 weighted/pure; 1,808,611 real compiled codec/contract; 180 legend/trait persistence; 216,497 settlement; 18 official damage-container reduction assertions. javap -v audit for five changed server classes found zero direct Minecraft client/Blaze3D/MCA/Tensura class references. Candidate SHA ec79647ffe53067b3b69cdd0f8f96f268ff93ffc32ffcbb0ebb750fed1a9132e, 27,903,721 B. Native forge and full optional .268 stack in-world GameTests still pending. Do not describe as release or live verified.

## Late safety additions
New signature strikes capture exact active server Pre weapon/legend and pair the actual Post with existing identity-LIFO proof logic, rejecting late item swaps, nested untracked damage and zero/canceled strikes. Magicule forge synchronously verifies actual native debit via readback before rolling. Old zero UUIDs are normalized before random allocation. Item expiry settlement uses the actual 21.1.211 extra-lifetime API and confirms discarded new age/snapshot before marking LOST.
