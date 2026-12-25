# Outlaws, Bandits & Grim Kingdoms Adapters (Schema v3)

This isolated adapter layer integrates live encounters across **MCA Illagers to Outlaws**, **Bandits: Notoriety**, and **Grim Kingdoms** with **MCA: Quests 2.0.6** while preserving strict fail-closed and identity-preservation invariants.

## What Changed in Schema v3

1. **`OutlawMcaQuestBridge.java` (zero guessed packages)**
   - Removed all guessed `NarrativeApi` reflection package lookups.
   - Reuses the repository's verified public wrapper:
     - `dev.yucktheslime.tensurahearthwright.modules.roleplay.story.QuestsLink.ready()`
     - `QuestsLink.open(ServerLevel, String circumstance, String category, int village, UUID giver, long ticks, String key)`
   - Verifies native quest definitions via `dev.otectus.mcaquests.quest.situation.QuestDefinitions.resolve(ResourceLocation)`.

2. **Server Trigger & Persisted Ledger**
   - `OutlawParleyData.java`: world-local `SavedData` (`tensura_hearthwright_outlaw_parley`, `MAX_CLAIMS = 128`, `DEFAULT_WORLD_CAP = 2`, `OFFER_DURATION = 72_000L`, `VILLAGE_COOLDOWN = 168_000L`, `CLAIM_RETENTION = 336_000L`).
     - Reserves immediately before `QuestsLink.open(...)`.
     - Releases via `rejected(UUID)` only when `QuestsLink.open(...)` explicitly returns `null`.
     - Keeps reservation fail-closed on ambiguous exceptions.
   - `OutlawParleyTrigger.java`: low-rate `@EventBusSubscriber` on `ServerTickEvent.Post` (every `100` ticks, max `4` outlaws per pass, `OUTLAW_RANGE = 48.0`, `RESIDENT_RANGE = 40.0`, `VILLAGE_RADIUS = 192.0`). Exposes `offerFor(...)` for GameTest verification.

3. **Native MCA: Quests 2.0.6 Definitions (`outlaw_parley_report`)**
   - `src/main/resources/data/tensura_hearthwright/mcaquests/circumstances/outlaw_parley_report.json`
   - `src/main/resources/data/tensura_hearthwright/mcaquests/quests/outlaw_parley_report.json`
   - `src/main/resources/data/tensura_hearthwright/mcaquests/story_archetypes/outlaw_parley_report.json`

4. **Bandits: Notoriety `1.0.0-beta.8` Verified Read-Only Bridge**
   - CurseForge file ID `9219835` (`banditsnotoriety-1.0.0-beta.8.jar`, `3,597,508 B`, SHA-256 `c2dbf857611e41292ebcabefab0aa358b6cc5a74d2c1b3c2c797374a38861810`, `modId = "banditsnotoriety"`, NeoForge >= `21.1.235`).
   - Exact verified entity IDs:
     - `banditsnotoriety:bandit`
     - `banditsnotoriety:bandit_leader`
     - `banditsnotoriety:bandit_destroyer`
     - `banditsnotoriety:bandit_elite`
   - `BanditsNotorietyNativeBridge.java` reads `com.bandit.BanditEntity.isDefector()Z` and `isLeader()Z` only.
   - **Never invokes `becomeDefector()V`**.

5. **Native GameTest**
   - `verification/outlaw-adapters/OutlawParleyGameTest.java` checks persisted ledger dedup/reload, explicit-rejection release, angry/unarmed non-surrendered fail-closed gates, and outlaw UUID preservation.

## Hard Invariants

- Never invokes `Redemption.redeem` (MCA Outlaws) or `becomeDefector()` (Bandits: Notoriety).
- Zero entity replacements, zero forced spawns/chunks, zero second reward authority.
- Server-side only; zero `RuntimeDistCleaner` or client-only references.
- Fail-closed on absent optional mods, missing native API, active combat, anger, last-stand, non-surrendered, or non-defector states.

## Localization Keys for Astra to Merge into `en_us.json`

Per file-boundary discipline, `en_us.json` was not modified on this branch. Please merge:

```json
{
  "circumstance.tensura_hearthwright.outlaw_parley_report.title": "A Surrendered Outlaw",
  "circumstance.tensura_hearthwright.outlaw_parley_report.description": "A local outlaw laid down arms near the village. Check in with a resident to report what happened."
}
```
