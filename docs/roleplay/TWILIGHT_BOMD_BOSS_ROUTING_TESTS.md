# Twilight Forest 4.8.3345 & Bosses of Mass Destruction 1.3.3 — Family 36 Boss Routing Verification

Isolated review branch: `gemini/twilight-bomd-boss-routing-tests` (based on `rodwave/hearthwright-native-rc` @ `741496f9`).

**Production routing is NOT duplicated or modified.** Existing `NativeStoryRoutes.java` already maps **family 36 (`twilight_mirror_breach`)** with return dimensions `twilightforest:twilight_forest`, `minecraft:the_nether`, `minecraft:the_end` to:
- **Twilight Forest (8 IDs):** `naga`, `lich`, `minoshroom`, `hydra`, `knight_phantom`, `ur_ghast`, `alpha_yeti`, `snow_queen`.
- **Bosses of Mass Destruction (4 IDs):** `lich`, `obsidilith`, `gauntlet`, `void_blossom`.

## Official File Pins (`tools/stories/adapters/twilight_bomd_pins.json`)

| Mod | Version | CurseForge Project / File ID | Modrinth Version ID | Size (bytes) | SHA-1 (Modrinth) | SHA-256 | Required Deps |
| --- | --- | --- | --- | --- | --- | --- | --- |
| The Twilight Forest | `4.8.3345` | `227639` / `7797302` (`2026-03-22`) | `UNVERIFIED_OFFLINE` (CF-only) | `UNVERIFIED_OFFLINE` (`25.9 MB` display) | `UNVERIFIED_OFFLINE` | `UNVERIFIED_OFFLINE` | none (NeoForge `21.1.209+`) |
| Bosses of Mass Destruction | `1.3.3` | `941573` / `8448640` (`2026-07-17`) | `snhDYBxP` | `1952017` | `446ff63afb858ad49149d24b72541739de83d38d` | `UNVERIFIED_OFFLINE` | `geckolib`, `cloth-config`, `cerbons-api` |

SHA-256 values (and Twilight Forest byte size/SHA-1/SHA-512, since TeamTwilight publishes officially on CurseForge only) are intentionally marked `UNVERIFIED_OFFLINE` for Astra's local JAR hashing.

## Isolated GameTests (`MirrorBreachBossRoutingProbe.java`)

Separate class from PR #49's `CrossModBossRoutingProbe`:
- `twilightForestRouteContractAndFailClosed` — family 36, `twilight_mirror_breach`, all 3 return dims, Overworld rejected, optional-absence fail-closed, world cap, active fighting guard, `EncounterEvidenceData` NBT save/reload dedup.
- `bomdRouteContractAndFailClosed` — same contract checks for `bosses_of_mass_destruction:lich`.
- `twilightForestNativeDeathOffersAuthoredStory` — live `twilightforest:naga` (ground-living fixture, avoiding multi-part/technical variants) → authored `tensura_hearthwright:twilight_mirror_breach` opportunity + genuine MCA giver UUID + generic duplicate refused (fail-closed skip when absent).
- `bomdNativeDeathOffersAuthoredStory` — live `bosses_of_mass_destruction:lich` (standard living fixture, avoiding stationary structure-bound variants) → authored `tensura_hearthwright:twilight_mirror_breach` opportunity + genuine MCA giver UUID + generic duplicate refused (fail-closed skip when absent).

## Running Checks

```bash
python3 -I tools/adapters/check_twilight_bomd_routing.py
```

Java 21 compile & NeoForge `.268` GameTest execution should be run in Astra's local runtime.
