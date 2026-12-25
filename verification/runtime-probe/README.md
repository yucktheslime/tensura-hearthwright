# Private Hearthwright real server GameTest probe
This is a separate development test mod, never a production patch. No changes to Hearthwright sources or Esau's installed Minecraft profile are needed. It launches the official NeoForge ModDevGradle GameTestServer, runs tests, and exits.

## Scope
Target Minecraft 1.21.1, NeoForge 21.1.211 (development baseline), Java 21. The user's actual 21.1.268 pack contains 238 mod references; that full pack and client-side visuals are NOT tested by this probe. It loads exact Hearthwright baseline release, GeckoLib and MCA local artifacts; other integrations are intentionally absent unless an explicit dependency fixture is added.

Baseline:
- Spawn True Dragon in real ServerLevel; multipart, lineage, HP, pact owner, dimensions and save/load identity remain intact. Direct form projection intentionally only tests body dimensions and persistence, not humanization eligibility or AI.
- Actual in-world mob damage/death events with named netherite sword: fifty kills, automatic awakening, unbreakability.
- Existing Brigadier commands registered.

Candidate (pass both properties):
- Actual threshold-kill title records the final Sheep.
- New OP Brigadier command awards explicitly selected Genocide without inventing combat history, persisted component and registry.
- NeoForge's built-in FakePlayer fixture (a ServerPlayer using the real inherited Player.attack implementation, without network login) triggers an actual critical attack. It checks same-type zombie cascade, no husk collateral, and no inflated kill count. An actual multipart Storm dragon chest attack also checks that the matching Storm dies and Frost survives. The original connected GameTest mock-player variant did not reach the tests because MCA tried sending its real client-only destiny GUI payload; the final fixture avoids login. No account authentication was used or changed.

## Invocation (official ModDevGradle, local sibling cache)
From runtime_verify/verification_project:
```bash
SWARM="$(realpath ../../legendary_swarm)"
export JAVA_HOME="$SWARM/tools/jdk21"
export PATH="$JAVA_HOME/bin:$PATH"
export GRADLE_USER_HOME="$SWARM/gradle-home"
"$SWARM/tools/gradle-8.12.1/bin/gradle" runGameTestServer --offline --no-daemon --console plain
```

Candidate:
```bash
"$SWARM/tools/gradle-8.12.1/bin/gradle" runGameTestServer --offline --no-daemon --console plain -PhearthwrightProbeJar=/absolute/path/to/candidate.jar -PprobeExpectAwaken=true -PprobeRunDir=game-test-candidate
```

The initial official setup needs online Gradle with the assigned network route, including its official client-asset properties task even for server tests. Once the authorized caches have been generated, the offline commands above run without further downloads. Do not claim a success unless GameTestServer actually launches and reports results; a dependency/download failure, harness compilation error or unavailable launcher is explicitly not a gameplay test. The template is original NBT using vanilla stone block IDs only. No Minecraft runtime, mod binaries, assets or game credentials are included in this test source.
