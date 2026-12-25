# Tensura: Reincarnated 2.0.1.5 Boss Routing Tests (Families 30 & 32)

Separate GameTest probe suite verifying the existing production mappings in `NativeStoryRoutes.java` without modifying production routing or story definitions.

## Scope & Files

- `verification/roleplay-runtime-probe/src/main/java/local/hearthwright/probe/TensuraBossRoutingProbe.java` — isolated GameTest class (`@GameTestHolder("hearthwright_runtime_probe")`)
- `tools/adapters/check_tensura_boss_routing.py` — static contract verification script
- `docs/roleplay/TENSURA_CHARYBDIS_ORC_ROUTING_TESTS.md` — this lane note

No edits were made to `NativeStoryRoutes.java`, `en_us.json`, shared CI workflows, or PR #45 / #49 / #50 files.

## Verified Production Mappings & Authored Gates

Base branch: `rodwave/hearthwright-native-rc` (`717896a7bdbfd60caffe929498e920426c27df11`)

| Family | Binding | Entity ID(s) | Story / Quest ID | Authored Time Gate | Authored Site Range | Probe Ring Radius |
| --- | --- | --- | --- | --- | --- | --- |
| 30 | `SKY_WAKE` | `tensura:charybdis` | `megalodon_charybdis` (`tensura_hearthwright:megalodon_charybdis`) | `day` (`6000L`) | `48..96` blocks | `72` blocks |
| 32 | `FAMINE_MARCH` | `tensura:orc_lord`, `tensura:orc_disaster` | `orc_lord_famine_march` (`tensura_hearthwright:orc_lord_famine_march`) | `day` (`6000L`) | `64..108` blocks | `86` blocks |

`NativeStoryRoutes.java` timing constants: `MIN_AGE = 200L`, `MAX_AGE = 24000L`, `FALLBACK_AGE = MAX_AGE - 1200L`.

Both `mcaquests/story_archetypes/*.json` entries require:
- `location_mode: "settlement"`
- `giver_role: "primary"`, `require_adult: true`, `allow_any_resident: true`
- `duration_ticks: 24000`, `cooldown_ticks: 240000`, `narrative_complexity_min: 1`

## GameTest Methods

1. `tensuraRouteContractAndFailClosed` (`batch = "tensura_boss_contract"`):
   - Positive routing for `tensura:charybdis` (family 30) and `tensura:orc_lord` / `tensura:orc_disaster` (family 32).
   - Negative cross-family checks (Charybdis rejected under 32; Orc Lord / Orc Disaster rejected under 30).
   - Fail-closed checks for absent story definition, absent entity/mod predicate, world story cap (`6`), and active fighting.
   - `EncounterEvidenceData` NBT save/reload round-trip, generic-aftermath exclusion, and settlement-scoped cooldown expiry.
2. `charybdisDeathOffersAuthoredStory` (`batch = "tensura_charybdis_offer"`, isolated offset `2048, 0, 2048`).
3. `orcLordDeathOffersAuthoredStory` (`batch = "tensura_orc_lord_offer"`, isolated offset `3072, 0, 2048`).
4. `orcDisasterDeathOffersAuthoredStory` (`batch = "tensura_orc_disaster_offer"`, isolated offset `4096, 0, 2048`).

Each death-offer probe:
- Checks `BuiltInRegistries.ENTITY_TYPE.containsKey(bossKey)` before spawning.
- Uses an isolated enclosed MCA building with an adult resident villager and `FakePlayer` witness.
- Asserts `!boss.isRemoved() && boss.isAlive()` before dealing `playerAttack(witness)` fatal damage — if Tensura's native race/entity lifecycle self-removes a boss in the fixture, the test fails honestly with the exact entity ID instead of fabricating an event.
- Verifies `NOT_ROUTED` immediately after death (before `MIN_AGE`), `NOT_ROUTED` for wrong witness, `WAIT` when `ready=false`, `STARTED` under daytime `6000L` with outer site chunks loaded, generic duplicate refused, and exact `NarrativeApi.availableOpportunities` row (`circumstanceId`, `questDefinitionId`, `giverNpcUuid`).

## Verification Status & VM Limitations

- **Verified in VM:** Python 3 static contract checks (`python3 -I tools/adapters/check_tensura_boss_routing.py`).
- **Not run in VM:** Java 21 / NeoForge `.211` Gradle compile and `.268` runtime GameTests — this VM only has OpenJDK 17 (`java`) with no `javac`, Gradle wrapper, or NeoForge dependencies.

## Astra Test Instructions

1. Pull branch `gemini/tensura-charybdis-orc-routing-tests` against `rodwave/hearthwright-native-rc`.
2. Run the runtime probe GameTest batches covering `tensura_boss_contract`, `tensura_charybdis_offer`, `tensura_orc_lord_offer`, and `tensura_orc_disaster_offer` with core Tensura `2.0.1.5` + ManasCore + MCA: Quests `2.0.6`.
3. If `tensura:charybdis`, `tensura:orc_lord`, or `tensura:orc_disaster` self-removes before kill due to Tensura's native lifecycle, keep the failure diagnostic verbatim and isolate which fixture condition (e.g., altitude/biome/boss state) is required rather than faking a death event.
