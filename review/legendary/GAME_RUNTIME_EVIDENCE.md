# Hearthwright – actual Minecraft GameTest evidence

## Exact tested builds
- Minecraft **1.21.1**, NeoForge **21.1.211**, Java 21 development GameTestServer.
- Optional mods loaded: exact GeckoLib **4.9.6** and MCA Reborn **7.7.36-beta.3+1.21.1**. Both game runs reported the four Hearthwright MCA mixin targets applied cleanly.
- Baseline: `tensura_hearthwright-0.6.7-merged-backend.jar`, SHA-256 `4e7772e5cac5ea6aa9933f70b8138b40a0739430185feb60a3cfe0e08b022c41`.
- Legendary candidate: `tensura_hearthwright-0.6.7-legendary-candidate.jar`, SHA-256 `8e8ca2774f32a38ee71d2c927a25e6740cd7509a346b2f9694ee06658fa4a410`.
- Test method: official NeoForge ModDevGradle GameTest entrypoint, real Minecraft server world in an isolated disposable directory. Standard Java and Minecraft runtime were legitimately prepared by official development tooling. No user account connected, no player-world files edited, no EULA state manually overridden. No Minecraft assets or third-party binaries are contained in this archive.

## Verified results

| Test | Baseline | Legendary candidate |
|---|---|---|
| Actual ServerLevel True Dragon construction, multipart registration and physical form width; lineage/pact owner/UUID/form NBT save-load | PASS; 750 HP | PASS; 750 HP |
| Fifty actual world mob death events while holding a named netherite sword; exact 50 kills, awakening, unbreakable | PASS; Oathkeeper's Legend | PASS; Abyssal Feast — Sheep Legacy; actual last-victim title and trait component |
| Registered Brigadier `/hearthwright legend list` and `resurface` | PASS; no awaken command | PASS; new awaken path present |
| OP command `/hearthwright legend awaken genocide`; actual held weapon component, unbreakable, explicit major trait, registry record, zero invented kills | Not present | PASS via NeoForge's official FakePlayer fixture |
| Actual inherited `Player.attack` critical kill against Zombie; matching nearby Zombie outside normal sweep dies, different Husk lives, only the direct kill increments history | Not present | PASS after two real server ticks |
| Actual critical attack against hittable Storm True Dragon multipart chest; matching nearby Storm dies, Frost shares type ID but survives, only direct kill counts | Candidate-only skipped | PASS after two real server ticks |

The exact baseline reported all 4 framework-registered methods passed; 3 substantive baseline tests and a fourth candidate-only test explicitly skipped. The exact candidate reported **all 4 required GameTests passed**, encompassing the assertions above. Both worlds saved and stopped normally. Initial candidate attempt with the vanilla connected GameTest mock player failed before command/weapon assertions because MCA sent a real client-only destiny GUI payload to that mock connection. The final test replaces this harness fixture with NeoForge FakePlayer, a supported ServerPlayer automation/testing fixture with no network login, while leaving the exact candidate JAR unchanged.

## Evidence files
- `logs/baseline-official-run.log` lines 167–200: actual server start, MCA mixins, probe assertions, clean stop and success.
- `logs/candidate-fakeplayer.log` lines 122–157: actual server start; both Storm deaths; exact-type discrimination; registered command; actual attack cascade; all four passed; clean stop.
- `logs/candidate-initial-mock-fixture-failure.log`: retained failed harness attempt for transparency, not proof of a gameplay regression.
- `harness/`: original standalone test source, test structure NBT, and build instructions. Final harness uses the FakePlayer fixture and multipart assertion. Baseline was run before those candidate-only fixture refinements; all substantive baseline logic is unchanged.

## Explicit limitations
This is real in-world server execution, not merely a successful compile, but **not a complete graphical/full-pack playthrough**. The test runtime was NeoForge .211, not the user's installed .268. Tensura, ManasCore, Iron's Spells, Ice and Fire Community Edition, Better Combat, Gravestone, AttributeFix, and the other 238-pack integrations were not present. This does not verify client rendering/visuals/FPS, authentic network player connections, autonomous dragon flight/targeting/AI, eligibility/ritual-based transformation, Stage-5 wyvern ascension, actual full-pack death inventory recovery, modded weapon compatibility, NPC world population/naming, or Tensura/Iron's magicule/learned spell integrations. The first dragon test explicitly uses direct body projection to assess dimensions and persistence, not bypassed gameplay eligibility. These outstanding behaviors need focused integration and actual client playtests separately.

The original standalone official NeoForge installer failed because the approved network route timed out fetching Mojang's version manifest. A separate official ModDevGradle pipeline succeeded with the environment's approved per-command proxy. The actual game tests above therefore provide a repeatable headless verification route. The test archive is source+logs only.
