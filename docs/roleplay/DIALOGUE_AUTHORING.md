# Hearthwright roleplay dialogue foundation (schema v1)

Owner: Rod Wave (runtime); Gemini (story prose); Claude (review and coordination).
This is a new review-only branch, not an approved graphical release. Keep PR #13's tested core unchanged.

## Content files
Each event has one UTF-8 JSON file at
`data/tensura_hearthwright/hearthwright_dialogues/<id>.json`
inside a server datapack or the mod resources. The pilot `watch_patrol.json` is a working-format illustration, not one of Gemini's finalized event arcs. Names are lowercase ASCII identifiers, 1–64 characters. A tree has up to 64 nodes; each has 1–5 choices. NPC lines up to 240 characters; choice labels up to 42 characters (native MCA's compact text UI). No control characters or pipe separators in labels.

{
  "schema": 1,
  "id": "example",
  "start": "offer",
  "progress": "progress",
  "ready": "ready",
  "objective": {"kind":"kill","entity":"minecraft:zombie","count":3},
  "nodes": [
    {"id":"offer","line":"An authored NPC line.","choices":[
      {"id":"accept","label":"I'll help.","next":"progress","action":"ACCEPT","phases":["OFFERED"]}
    ]}
  ]
}

The actual complete example under resources has all required nodes; incomplete example above intentionally omits progress and ready. Supported phase names: OFFERED, ACTIVE, READY, COMPLETED, DECLINED, FAILED. Action names: NONE (conversation only), ACCEPT (offered only), DECLINE (offered only), COMPLETE (ready only), FAIL (active only), LEAVE (return to MCA main list; no next needed). A non-LEAVE choice must link to an existing node. NPC lines can reference {kills} and {required}. All terminal nodes should provide a LEAVE choice restricted to their phase.

## Current vertical slice and future hooks
The schema's first executable objective is a server-observed kill of an exact entity registry ID, count 1..1000. No script commands, raw reward definitions, LLM-defined outcomes, random NPC spawning, or world mutation accepted from prose. The larger event families need richer typed objectives, persistent faction/branch consequence contracts, title promotion, NPC/role bindings, boss parley and rewards; Gemini should author all trees and explicitly mark required future runtime hooks instead of flattening them to kill quests. External boss interaction and MCA villager boss promotion are separate future adapters; ordinary MCA villagers are never replaced.

Pilot admin setup (permission level 2): bind one real existing adult MCA villager via
`/hearthwright_roleplay offer @e[type=mca:male_villager,distance=..8,limit=1,sort=nearest] watch_patrol`
(use actual registered MCA type / UUID in this profile). Open their normal Talk menu, select World events, accept, kill three zombies, return to that same villager and finish. No automatic seed or item payout in this pilot. World-only UUID-bound state persists in Overworld SavedData; separate player records. Rebinding an existing event is rejected, no entity replacement or forced chunks. Range, line of sight, alive/adult/not targeting, native hostility and hearts gate the menu. One-use random question tokens and exact choice labels reject stale/tampered selections. Unknown tree/unsupported JSON fail closed. /reload atomically swaps catalog and old changed choices are rejected. New worlds start empty. No LLM needed for fallback text.

## Manual client gate
Verify actual MCA 7.7.36-beta.3 native choice render and return; a neutral adult, two players, hostility, stale answer/other NPC, after reload, save/restart, optional MCA absent. Test full installed pack before main merge. Pure Java contract tests do not verify actual rendered UI or runtime mixin success.

## Native add-on delegation (Esau's actual pack)
When MCA: Quests 2.0.6 is present, it owns quest progress and payouts. Standalone kill progress is disabled when either Quests or Conversations is loaded. With Conversations 2.1.3 present we leave its existing UI alone; it already integrates with native Quests, Crime, Kingdoms and Capitals. The pilot has companion-native definition and story archetype files under `data/tensura_hearthwright/mcaquests/{quests,story_archetypes}`, both validated against the exact add-on's bundled JSON schemas. The explicit admin offer publishes `tensura_hearthwright:watch_patrol_requested` through the native narrative API, deduplicated by the actual giver UUID. No automatic fake raid is generated. If Conversations is absent but Quests is present, the base MCA menu can open the native commission via the exact public API. No duplicate reward path. An unavailable optional API fails closed, not into a second quest engine.

The two native JSON definitions are a starting point, not proof of native quest generation or client display; actual pack compile and graphical test remain mandatory. For the full catalog, Gemini should author native Quests narrative graphs and Conversations topics and localizations instead of new competing menus. See MCA_ADDON_INTEGRATION.md.
