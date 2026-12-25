# Wandering Trader / Road Merchant Quest Lane

Isolated review branch: `gemini/wandering-trader-quest-lane` (based on `rodwave/hearthwright-native-rc` @ `95584f20`).

## Scope & Safety Guarantees

- **Zero forced spawns, zero chunk loads, zero entity replacements, zero trade mutations.**
- **Zero edits** to `main`, `en_us.json`, shared CI, `McaAddonRoleplayBridge.java`, Outlaw lane files, Bandits lane files, or Grim recon.
- **Native MCA: Quests 2.0.6 JSON schemas** modeled directly on tested definitions from `4142683972d950e98050ce542cdb9f43e650d0e5` (`default_scope: "settlement"`, numeric `default_severity`/`default_urgency`, structured `participant_roles` + `opportunities`, registered `mcaquests:item_delivery` objective, and `mcaquests:*` reward array).
- **Verified public APIs only:** `QuestsLink.ready()`, `QuestsLink.open(...)`, `QuestDefinitions.resolve(...)`, `RoadAdventurers.isAdventurer(...)`, `RoadAdventurers.currentDestination(...)`, and `McaBridge.isMcaVillager(...)`.
- **Fail-closed optional compat:** No public CurseForge/Modrinth JAR or API documentation was verified for `"MCA Wandering Trader Compat"`. `WanderingTraderCompatProbe` therefore makes zero guessed reflection calls and stays disabled (`return false`) until an exact JAR is provided and bound.

## Live Observation Sources

1. Vanilla `net.minecraft.world.entity.npc.WanderingTrader` near active players (read-only).
2. Existing native MCA `RoadAdventurers` currently on a verified `RoadAdventurers.currentDestination(...)` trip (read-only).

## Probe & Test Paths

- Runtime probe (exact requested path): `verification/roleplay-runtime-probe/src/main/java/local/hearthwright/probe/WanderingTraderProbe.java`
- Pure-Java policy test: `verification/wandering-trader/WanderingTraderPolicyTest.java`
- Static & schema checker: `tools/adapters/check_wandering_trader_lane.py`

## Localization Keys for Astra (`en_us.json` — intentionally not modified on this branch)

```json
{
  "hearthwright.roleplay.wandering_trader_supply.title": "Roadside Supply Request",
  "hearthwright.roleplay.wandering_trader_supply.notice": "A traveling merchant passed near the settlement and left word of a small supply request.",
  "hearthwright.roleplay.wandering_trader_supply.offer": "A traveler came through asking for an emerald to settle a roadside barter. Can you bring one to me?",
  "hearthwright.roleplay.wandering_trader_supply.accept": "Thank you. I will set it aside for the next caravan.",
  "hearthwright.roleplay.wandering_trader_supply.decline": "Understood. I will ask again if another traveler stops by.",
  "hearthwright.roleplay.wandering_trader_supply.progress": "Still waiting on that emerald for the roadside barter.",
  "hearthwright.roleplay.wandering_trader_supply.ready": "That looks like the emerald we needed. Ready to close the tally?",
  "hearthwright.roleplay.wandering_trader_supply.complete": "All settled. Here is a little bread for the trouble."
}
```
