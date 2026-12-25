# Cataclysm 3.33 + Lionfish API 3.1 & Mowzie's Mobs 1.8.2 — Boss Story-Routing Verification

Isolated review branch: `gemini/cataclysm-mowzie-boss-routing-tests` (based on `rodwave/hearthwright-native-rc`).

**Production routing is NOT duplicated or modified.** Existing `NativeStoryRoutes.java` already maps:
- **Family 33 (`ancient_foundry_abyssal`, return dims `minecraft:the_nether`, `minecraft:the_end`):** 8 Cataclysm boss IDs (`netherite_monstrosity`, `ender_guardian`, `ignis`, `the_harbinger`, `the_leviathan`, `ancient_remnant`, `maledictus`, `scylla`).
- **Family 34 (`sun_cult_frost_giant`, return dims `[]`):** 4 Mowzie's Mobs boss IDs (`umvuthi`, `frostmaw`, `sculptor`, `ferrous_wroughtnaut`).

## Official File Pins (`tools/stories/adapters/cataclysm_mowzie_pins.json`)

| Mod | Version | CurseForge Project / File ID | Modrinth Version ID | Size (bytes) | SHA-1 (Modrinth) | SHA-256 | Required Deps |
| --- | --- | --- | --- | --- | --- | --- | --- |
| L_Ender's Cataclysm | `3.33` | `551586` / `8931182` (`2026-09-20`) | `PsPYpoCC` | `73375667` | `f0310277167c82fd16a5c2bab220b5c5c262f133` | `UNVERIFIED_OFFLINE` | `lionfish-api`, `curios` |
| Lionfish API | `3.1` | `1001614` / `8345326` (`2026-06-30`) | `fTRMVgyZ` | `91596` | `353ca00ed118eb67cf11085abbbd699884722326` | `UNVERIFIED_OFFLINE` | none |
| Mowzie's Mobs | `1.8.2` | `250498` / `7760267` (`2026-03-15`) | `xgAXTl17` | `36042925` | `d64475cd77444b056ece6472c79d40293dc63c6c` | `UNVERIFIED_OFFLINE` | `geckolib` |

Note: Cataclysm file `8706841` (`2026-08-22`) also carried the `1.21.1-3.33` display name before the `8931182` (`2026-09-20`) license-mismatch hotfix. SHA-256 values are intentionally marked `UNVERIFIED_OFFLINE` because neither Modrinth API nor CurseForge web pages publish SHA-256; Astra should confirm from the local JARs.

## Isolated GameTests (`CrossModBossRoutingProbe.java`)

Modeled directly on `NativeStoryRoutingProbe` (`95584f20`):
- `cataclysmRouteContractAndFailClosed` — verifies family 33, `ancient_foundry_abyssal`, return dimensions, optional-absence fail-closed, world cap, active fighting guard, and `EncounterEvidenceData` NBT save/reload dedup.
- `mowzieRouteContractAndFailClosed` — verifies family 34, `sun_cult_frost_giant`, empty return dimensions, optional-absence fail-closed, world cap, active fighting guard, and `EncounterEvidenceData` NBT save/reload dedup.
- `cataclysmNativeDeathOffersAuthoredStory` — live `cataclysm:netherite_monstrosity` death in isolated MCA village → authored `tensura_hearthwright:ancient_foundry_abyssal` opportunity + genuine MCA giver UUID + generic duplicate refused (fail-closed skip when `cataclysm` absent).
- `mowzieNativeDeathOffersAuthoredStory` — live `mowziesmobs:ferrous_wroughtnaut` death in isolated MCA village → authored `tensura_hearthwright:sun_cult_frost_giant` opportunity + genuine MCA giver UUID + generic duplicate refused (fail-closed skip when `mowziesmobs` absent).

## Running Checks

```bash
python3 -I tools/adapters/check_cataclysm_mowzie_routing.py
```

Java 21 compile & NeoForge `.268` GameTest execution should be run in Astra's local runtime.
