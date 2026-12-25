# Cataclysm 3.33 + Lionfish API 3.1 & Mowzie's Mobs 1.8.2 — Boss Story-Routing Verification

Isolated review branch: `rodwave/crossmod-boss-routing-verified-fixtures` (Gemini PR49 corrected against `rodwave/hearthwright-native-rc` 741496f9).

**Production routing is NOT duplicated or modified.** Existing `NativeStoryRoutes.java` already maps:
- **Family 33 (`ancient_foundry_abyssal`, return dims `minecraft:the_nether`, `minecraft:the_end`):** 8 Cataclysm boss IDs (`netherite_monstrosity`, `ender_guardian`, `ignis`, `the_harbinger`, `the_leviathan`, `ancient_remnant`, `maledictus`, `scylla`).
- **Family 34 (`sun_cult_frost_giant`, return dims `[]`):** 4 Mowzie's Mobs boss IDs (`umvuthi`, `frostmaw`, `sculptor`, `ferrous_wroughtnaut`).

## Official File Pins (`tools/stories/adapters/cataclysm_mowzie_pins.json`)

| Mod | Version | CurseForge Project / File ID | Modrinth Version ID | Size (bytes) | SHA-1 (Modrinth) | SHA-256 | Required Deps |
| --- | --- | --- | --- | --- | --- | --- | --- |
| L_Ender's Cataclysm | `3.33` | `551586` / `8931182` (`2026-09-20`) | `PsPYpoCC` | `73375667` | `f0310277167c82fd16a5c2bab220b5c5c262f133` | `371956d0c2e3b56729ee93b955e936875d210e372fe734cdb74326d89ef79875` | `lionfish-api`, `curios` |
| Lionfish API | `3.1` | `1001614` / `8345326` (`2026-06-30`) | `fTRMVgyZ` | `91596` | `353ca00ed118eb67cf11085abbbd699884722326` | `aeebf0692650afbbc78259c0d4e3d5b7edf037707e8ae5d56045066d83a19cf6` | none |
| Mowzie's Mobs | `1.8.2` | `250498` / `7760267` (`2026-03-15`) | `xgAXTl17` | `36042925` | `d64475cd77444b056ece6472c79d40293dc63c6c` | `b8e7e39fb6430326de7fbb193db56588ee8bd04d0054527924fe588f37131e4f` | `geckolib` |

Note: Cataclysm file `8706841` (`2026-08-22`) also carried the `1.21.1-3.33` display name before the `8931182` (`2026-09-20`) license-mismatch hotfix. Official Modrinth primary downloads were independently measured: all byte sizes, SHA-1, and SHA-512 matched published metadata; SHA-256 was computed locally. Exact official CurseForge downloads were then independently streamed, measuring the same byte sizes and identical SHA-256 values for all three files. These are test candidates, not a claim about Esau's actual installed pack. Actual JAR metadata requires Cataclysm: Curios >=9.2.2+1.21.1 and Lionfish 3.1; Lionfish requires NeoForge >=21.1.219; Mowzie requires GeckoLib >=4.8.3 and NeoForge [21.1.1,21.2).

## Isolated GameTests (`CrossModBossRoutingProbe.java`)

Modeled directly on verified `NativeStoryRoutingProbe` (`741496f9`), but both families are DAY and require longer site radii than the Midnight Wake fixture:
- `cataclysmRouteContractAndFailClosed` — verifies family 33, `ancient_foundry_abyssal`, return dimensions, optional-absence fail-closed, world cap, active fighting guard, and `EncounterEvidenceData` NBT save/reload dedup.
- `mowzieRouteContractAndFailClosed` — verifies family 34, `sun_cult_frost_giant`, empty return dimensions, optional-absence fail-closed, world cap, active fighting guard, and `EncounterEvidenceData` NBT save/reload dedup.
- `cataclysmNativeDeathOffersAuthoredStory` — live `cataclysm:netherite_monstrosity` death in isolated MCA village → authored `tensura_hearthwright:ancient_foundry_abyssal` opportunity + genuine MCA giver UUID + generic duplicate refused (fail-closed skip when `cataclysm` absent).
- `mowzieNativeDeathOffersAuthoredStory` — live `mowziesmobs:ferrous_wroughtnaut` death in isolated MCA village → authored `tensura_hearthwright:sun_cult_frost_giant` opportunity + genuine MCA giver UUID + generic duplicate refused (fail-closed skip when `mowziesmobs` absent).

## Running Checks

```bash
python3 -I tools/adapters/check_cataclysm_mowzie_routing.py
```

The live cases must each run in a fresh isolated server, with only the chosen optional boss pack plus its real dependencies. The existing Born in Chaos probe and the two live cases share native world story and evidence caps (2); do not run them in the same persistent world. Absence is a real registry guard, not a live boss pass. The fixture uses actual loaded/ticking boss and resident, positive sliver of preconditioned health, native Cataclysm attack state zero (actual public setter), and native Mowzie vulnerable flag plus rear attack, then a genuine player-attributed native hurt. It does not call die, post fake death events, or insert the live evidence. This establishes native death routing, not full boss fight/AI/visual balance. Select only one namespace per fresh server via `neoforge.enabledGameTestNamespaces`: `hearthwright_cataclysm_probe` or `hearthwright_mowzie_probe`; each points to the exact same checked-in floor template blob under its own namespace. The pure mapping contracts stay in `hearthwright_runtime_probe` and do not load optional bosses. Actual optional tests remain separately runnable when absent (dormant assertion), but the positive matrix must set `hearthwright.requiredCrossmodBoss=cataclysm` or `mowziesmobs` accordingly; a missing required mod then fails instead of passing dormant. Compile and actual NeoForge GameTest execution pending.
