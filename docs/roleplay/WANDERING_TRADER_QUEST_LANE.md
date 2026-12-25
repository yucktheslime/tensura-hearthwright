# Wandering Trader / Road Merchant Quest Lane

This isolated correction to PR45 uses the actual native MCA Quests 2.0.6 API and the existing typed AtariKafa roleplay integration.

- Native vanilla wandering traders and actual MCA Adventurers can seed a local supply request only when alive, loaded in the same overworld, within range of a safe witness and an eligible nearby MCA adult resident of a real settlement.
- Native Adventurer sightings reconfirm actual Adventurer career, active itinerary, free noncombat eligibility, an already cached native AtariKafa road profile with matching endpoint, and a loaded physical walkable segment. Cold/missing caches, stale itineraries and unverified optional trader-compat mods cannot publish.
- The resident is the native quest giver, not the merchant. No entity replacement, identity mutation, generated trade offers, trade execution, chunk loading or auto reward. The quest represents a resident's general supply fund after the observed traveler, not a claim that the merchant asked for anything.
- All claims use actual merchant UUID and MCA settlement ID, with world cap two, explicit reservation before opening through existing `story.QuestsLink`, stable UUID source key, saved native circumstance ID, 7-day village cooldown, and bounded claim retention. Only an explicit native null releases a reservation; ambiguous failures retain it. Native MCA owns quest acceptance, resource consumption and one-time payout.
- Verified data schema: economy settlement circumstance / delivery quest, 1 emerald consumed, 4 bread + 10 XP + 3 hearts native rewards. Localization shared keys (no shared language file edits): `hearthwright.roleplay.wandering_trader_supply.` + title, notice, offer, accept, decline, progress, ready, complete.

Actual runtime probes are in `verification/roleplay-runtime-probe/.../WanderingTraderProbe.java`: ledger/definition contract, initialized actual vanilla trader -> real native report acceptance and payout, and actual native Adventurer with the real pinned road cache/physical segment and active selected itinerary -> real native report. Expanded optional road test seeds only the same native cached Road fixture used by the already verified road walking harness, never a fake world API. Both payout probes test missing payment, exact consumed emerald, exact bread/XP, duplicate turn-in refused, original entity UUID preserved; vanilla trades unchanged. No claim of runtime success until CI runs.

Pure policy and static schema checks remain separate.
