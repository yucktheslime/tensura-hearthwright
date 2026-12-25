# Bandits: Notoriety Defector-to-Native MCA Quest Lane

Isolated server-side encounter lane for verified **Bandits: Notoriety `1.0.0-beta.8`** defectors, branched cleanly off PR #38 (`gemini/outlaw-questslink-trigger` @ `5c291a248c6461484465ba2967353b6b13c84f7e`) with zero edits to MCA Outlaw lane files, `en_us.json`, shared CI, `McaAddonRoleplayBridge.java`, or `main`.

## Verified Source Metadata

- **Mod:** `banditsnotoriety` (`1.0.0-beta.8`, CurseForge file `9219835`)
- **JAR SHA-256:** `c2dbf857611e41292ebcabefab0aa358b6cc5a74d2c1b3c2c797374a38861810`
- **Verified entity IDs (runtime-checked):**
  - `banditsnotoriety:bandit`
  - `banditsnotoriety:bandit_leader`
  - `banditsnotoriety:bandit_destroyer`
  - `banditsnotoriety:bandit_elite`
- **Read-only native bridge reused from PR #38:** `BanditsNotorietyNativeBridge` (`com.bandit.BanditEntity.isDefector()Z` and `isLeader()Z`).

## Architecture

1. `BanditDefectorPolicy.java` — Pure dependency-free policy distinguishing `DEFECTOR` vs. `DEFECTOR_LEADER`, fail-closed on missing mod/API, dead/unregistered/unknown entities, active combat, non-defector state, or hostility `>= 50`.
2. `BanditDefectorData.java` — Separate world-local `SavedData` (`tensura_hearthwright_bandit_defector`, `MAX_CLAIMS = 128`, `DEFAULT_WORLD_CAP = 2`, `OFFER_DURATION = 72_000L`, `VILLAGE_COOLDOWN = 168_000L`, `CLAIM_RETENTION = 336_000L`) with `reserve` / `rejected` / `published` / `save` / `load` and `setDirty()`.
3. `BanditDefectorQuestBridge.java` — Reuses verified public `QuestsLink.ready()`, `QuestsLink.open(...)`, and `dev.otectus.mcaquests.quest.situation.QuestDefinitions.resolve`.
4. `BanditDefectorTrigger.java` — Low-rate `ServerTickEvent.Post` trigger (every `100` ticks, max `4` bandits/pass, `BANDIT_RANGE = 48.0`, `RESIDENT_RANGE = 40.0`, `VILLAGE_RADIUS = 192.0`); exposes `offerFor(...)` for GameTests.
5. Native MCA: Quests 2.0.6 resources for `tensura_hearthwright:bandit_defector_report` (`circumstances/`, `quests/`, `story_archetypes/`).
6. Tests & checker: `BanditDefectorPolicyTest.java`, `verification/roleplay-runtime-probe/src/main/java/local/hearthwright/probe/BanditNativeProbe.java`, and `tools/adapters/check_bandit_defector_lane.py`.

## Hard Invariants

- Zero automatic faction changes (never invokes native defector mutation).
- Zero entity replacements, zero forced spawns/chunks, zero duplicate reward authority.
- Server-side only; zero `RuntimeDistCleaner` or client-only references.
- Fail-closed when `banditsnotoriety` or `mcaquests` is absent.

## Native report and verification

Both native defector and leader flags must be read successfully. Entity IDs prove registration, not current leader status. The production trigger checks the actual loaded actor and witness in the same world, distance, current combat/last damage, and nearby threats, before a stable UUID reservation. No mutation of production actors.

The native quest uses a verified MCA Quests 2.0.6 settlement archetype and one consumed book to record a sighting. Native payout is three emeralds, 12 XP and four hearts. It cannot appear as a random direct offer. Localization uses the eight keys prefixed `hearthwright.roleplay.bandit_defector_report.`: title, notice, offer, accept, decline, progress, ready, complete.

The actual runtime probe is the sole GameTest harness; the old noncompiled fixture is removed. Minimal CI checks optional absence fail-closed and the native quest definition. Expanded NeoForge .268 includes native Bandits beta.8 and tests a real registered actor. Only this disposable test fixture invokes the verified public native transition; then the production trigger reads it, publishes one actual MCA report, and the native manager accepts and consumes the book for one payout. The same live UUID is preserved. Pure policy and static tests are separate; actual runtime pass is not asserted until CI verifies it.

## Grim Kingdoms Note (Kept Separate)

Per Astra's `m_57PYqVQDZX6ltmDq` findings, the Grim structure lane remains separate from this PR. Its public candidate modIds (`mr_grim_kingdomsloststructuresruins` standard `2.0.5` and `mr_grim_kingdomsloststructuresruinsvanillaedition` vanilla `2.0.2`, sharing datapack namespace `grim_kingdoms`) will be handled on a dedicated branch that fails closed if both editions are present.
