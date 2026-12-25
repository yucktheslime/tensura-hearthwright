# Tensura: Reincarnated native Charybdis / Orc-family routing probes

Only test sources/resources; no production story, combat, registry, hour gate, title, reward, language or CI changes.

## Pinned actual native API
Official CurseForge Tensura file **9476869**, `tensura-neoforge-2.0.1.5.jar`, 36,224,833 bytes, SHA-256 `e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549`. Verified downloaded exact bytes. ManasCore file 8022425, 4.0.0.2, SHA-256 29c4bbdb2ff97518a655d189cb94fdca1f8807380e93c27d260bd75a188a508d; existing complete pinned dependency stack required.

Native class inspection: Charybdis finalization initializes flying, summon count and scale; its hurt overload halves damage and its ordinary native death lifecycle creates a core. Orc Lord can naturally regenerate/consume and evolve by discarding its old instance, distinct from death. Orc Disaster extends Orc Lord. The fixture therefore commands a standard native spawn (`EntityType.spawn`), never fabricates a death event, assigns HP, directly calls die, swaps an actor, changes the native evolution threshold or disables native resistance. Disposable actor is made persistent/noAI to hold position, then observed alive and registered at the same UUID after 20 real ticks. Lethal damage uses actual `playerAttack(witness)`, bounded retries if the native boss survives; any rejection/self-removal/missing death event fails with named actual HP, type and UUID evidence.

## Separate GameTest worlds
The two namespaces must run against independent fresh gameDirectory worlds. They use identical existing exact floor structure Git blob `2886aea7e586c43ed7d3ad977f325baaf3be4e29`.

- **hearthwright_charybdis_probe (2 tests):** actual registered native mapping/negative selectors and one actual Charybdis defeat -> #30 `megalodon_charybdis`.
- **hearthwright_orc_probe (1 test):** actual Orc Lord defeat -> #32 `orc_lord_famine_march`; second genuine Orc Disaster defeat recorded, exact same binding verified, but authored opportunity properly refused by shared region-independent WORLD cooldown. Optional JVM property `-Dhearthwright.orc_probe.disaster_first=true` reverses these variants in a separate fresh world, if independently verifying both positive variants.

Both actual positive routes require real entity-ticking loaded chunks before spawn, genuine enclosed actual MCA residence, exact actual witness and native death position from production ledger, 220-tick minimum-age window, a wrong witness rejected, night WAIT/day offer, genuinely loaded authored site terrain, real MCA native opportunity exact quest and resident UUID, same victim generic aftermath refused and actual native claim NBT roundtrip. Charybdis scope is REGION, Orc family WORLD, never a fictional settlement cooldown. Contract checks actual registration, pure selector negative flags and correct region/world cooldown keys without synthetic death evidence.

Markers:
- `[TENSURA_BOSS_CONTRACT]` contract selection/scope
- `[TENSURA_NATIVE_HIT]` actual accepted damage/HP/UUID
- `[TENSURA_BOSS_PROBE]` positive real native death to authored quest and duplicate refusal; second actual real Orc defeat and WORLD cooldown refusal

Runtime CI not yet verified. Static source/schema/fixture validation is separate from full compiled runtime. Do not claim completion of entire authored story or naturally encountered boss fight; these probes validate actual witness + native death -> actual MCA opportunity only.
