# Esau's MCA ecosystem — actual pinned add-on audit and integration roadmap
Target: Minecraft 1.21.1 / NeoForge, MCA Reborn 7.7.36-beta.3.
Source of installed versions: 239-ref Gaia-free pack manifest. Five actual pinned add-on JARs inspected locally using `javap` and ZIP resource listing; no third-party binaries/assets copied into Hearthwright.

| Add-on | Actual pinned version | Existing system it should own | Hearthwright use |
|---|---|---|---|
| Conversations | 2.1.3 | Cinematic/native UI, social dialogue, emotion, memory, invitations, correspondence | Custom event-specific NPC lines, topics and context; existing personality and relationship state; optional LLM only rephrases |
| Quests | 2.0.6 | Objectives, quests, turn-ins, rewards, graphs, situation/opportunity director, notices | Publish real Tensura/Hearthwright events and expand quest data using native typed objectives; no duplicate payout |
| Kingdoms | 0.6.2 | Persistent settlement/kingdom identities, diplomacy, warfare, offices | Read real settlement/residence/kingdom; route dragon threats, raids, alliances, politics into public API |
| Capitals | 1.3.5 | Monarchs, houses, succession, court, titles, diplomacy | Use actual crown/house roles, not new royal hierarchy; boss-only titles remain distinct. Kingdoms already contains a Capitals compatibility layer |
| Crime | 1.0.6 | Witnessed legal cases, warrants, heat, custody, ransom, restitution | Read public wanted status and correct scoped legal state; real kidnapping/rescue/bounty, optional registered law events only; do not fabricate reports |
| Social Expansion | 1.0.2 | Relationship pacing, social channels, gifts | Keep social progress and communication native; named goblins and dragon humans inherit normal social availability |
| Expressions | 0.6 | Relationship-aware visual interactions | Preserve native gesture selection and animations, suppress passive interaction for hostile bosses through eligibility gate |
| Outlaws | 0.3.1 | Native illager visual overlay, surrender/redemption | Native hostile raiders, surrender and lawful quest choices; redemption may convert entities, so confirm with Esau before enabling any identity replacement paths |
| Polygamy | 1.0.0 | Spouse list, shared family and marriage state | Family events use native relationships; do not write duplicate spouse records |
| Colony Integration | 0.1.0-beta | MineColonies hiring/conversion bridge | Features-only project and construction quests; avoid its entity-conversion actions under Esau's MCA-only/zero replacement rule. Do not disable user mod without permission |

## Verified public API contracts (exact files)
- `mcaconversations-neoforge-2.1.3-1.21.1.jar` SHA256 cba4b9ccf9851eab10681a2322f662dad017f054f8903a5ad4e4f5dfed9611ba: `McaConversationsApi.extensions()`, `SocialExtensionRegistry.registerTopicProvider/registerCustomDialogueAction/registerContextProvider/registerCinematicGuiExtension`; read-only identity, emotion, relationships, memories; external events and memories. No new screen needed. Native `social_dialogues` data schema exists.
- `mcaquests-2.0.6.jar` SHA256 9a615b4e4816feb1ca75380a8d9dff2e0f9420486e029610f49ed60086067ac5: `McaQuestsApi.openCommissionMenu/registerObjective/registerCondition/registerReward`; `QuestDialogueHooks.addResolver`; `NarrativeApi.registerEventType/publishEvent/openCircumstance`; quest choice and completion events; consumer receipts for idempotent effects. Bundled native `quest.schema.json`, `quest_graph.schema.json`, `story_archetype.schema.json` support branching outcomes and opportunities.
- `mcakingdoms-0.6.2.jar` SHA256 e2b9858a065917f121caf364fe1d422e6e0ba2809418bcc7aaaec82cd710adef: `McaKingdomsApi.get(server)` returns public `KingdomsService` with residence, nearby settlement, context, civic identity; native `KingdomsPoliticsApi`. Verified real mod ID is **mcakingdoms**, not mca_kingdoms; retain older alias for compatibility.
- `mcacapitals-1.3.5.jar` SHA256 10ad0456d86d99fce36005cc504d395d893e295f4f164efb85cc455edd160e3c: no separate stable public API facade found in inspected class listing; Kingdoms has its own Capitals integration. Do not hook internal managers when existing cross-mod provider suffices.
- `mcacrime-1.0.6.jar` SHA256 b8ff8da14a4f8fb10d82baf7a1c3fd40cb898dcf0b501b4b9e3556b00e0e2511: `McaCrimeApi.serviceRefusal`, scoped standing, custody, criminal cases and combat exemptions. Native records remain authoritative.
- The other five add-ons' public behavior was identified from published descriptions; their exact implementation hooks must still be checked before code changes.

## First vertical slice
Native route is selected when Quests is installed; fallback standalone MCA engine disabled when either Quests or Conversations is installed. Base MCA's custom button only when Conversations absent. Explicit world event binding publishes a native narrative event with actual NPC/settlement IDs; native story archetype and quest are schema-validated. Crime's scoped legal state remains authoritative; its actual ServiceKind enum does not include QUEST, so do not turn a trade refusal into a quest ban. A public wanted-status read hook is available for future appropriate context; no fabricated crimes or duplicate payouts. No runtime injection into the add-on binaries. Source-only draft; full compile still blocked by Gradle network, not released.

## Further exact-JAR observations
All remaining pinned five downloaded successfully and manifest mod IDs verified:
- MCA Colony Integration SHA256 ebc602a4247966985afd897ee753fec3928c1aeb317f15e351bde5e925dfeebc, mod ID `mca_colony_compat`. Small JAR exposes conversion packet, conversion screen and fresh/restored villager creation; no independent config/class for features-only jobs found. It cannot by itself satisfy the no-citizen requirement. Never invoke its conversion route; a dedicated job bridge is needed.
- Expressions SHA256 96db2ba24ee826b76c70c9f048a89d55c2ea02b166a61e53882510ea0d671114, ID `mcaexpressions`; preserve native client presentation.
- Outlaws SHA256 2908b3f91e366ece1beeaaf9e3c159886b5943ff4a9ec446552766239f7402fb, ID `mcaoutlaws`; config supports unarmed spawn chance, disarm chance, angry duration, redemption item, captain last stand. No explicit redemption enable flag found. Treat native conversion as separate from Hearthwright's no-replacement overlays.
- Polygamy SHA256 ca73a5c99223f944ac7550660234d32a397109b361c2a74c8c0d9832bd3781f0, ID `mcapolygamy`; contains its own SpouseRegistry and family tree/relationship item/ring mixins. Do not create a second marriage ledger.
- Social Expansion SHA256 8a5045609fa702f407dd5608d884257198063ba56379788b939844d553acd37f, real ID `mcasocial` (missing from old Hearthwright detection). Existing social-deference flags now recognize it. Native social config includes important memories, reciprocal gifts and keepsakes.
