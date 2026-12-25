# Verified combined PR11/PR12 provenance repair

Exact prior source: Claude PR #12 `c78b59baef48b33001257f493813d117b348e267`, itself atop PR #11 `63a2b41` and the 76-case Stage 2 weapon branch. This repair modifies only the assigned weapon provenance/eligibility source and item tags; Claude's optional MCA naming entity tag and VFX remain intact.

Immutable candidate SHA-256: `08109547860f8e87d0920a4d62d77c77c9bc0af3ed64bd7985f24709d8aeafe7`. Java 21 / NeoForge 21.1.211 compile, actual official MC 1.21.1 NeoForge 21.1.268 GameTestServer: **93/93 main + 2/2 separate fresh-world Chaos/Gale + 1/1 minimal optional-absence = 96/96 required cases**, no observed RuntimeDistCleaner. See COMBINED_FINAL_MAIN_RESULT.txt; supplemental summary follows.

## Reproduction
Install Java 21 and Gradle 8.12.1 into tools/jdk21 and tools/gradle-8.12.1 or use those versions from your environment. Stage exact 19 pinned mods in optional_jars/ (see staged_mods.json); protected third-party JARs are not bundled. From this directory run the launch scripts with an absolute verified candidate JAR:

```sh
./launch_tiered_runtime.sh runGameTestServer -PprobeNeoVersion=21.1.268 -PprobeExtraStack=true -PprobeExpectAwaken=true -PprobeDragonFixes=true -PprobeExpectEdgeSettlement=true -PprobeLegendExpansion=true -PprobeLegendTiered=true -PprobeRunDir=game-test-run-repair -PhearthwrightProbeJar=/absolute/path/to/candidate.jar
./launch_secondary_runtime.sh runGameTestServer -PprobeNeoVersion=21.1.268 -PprobeExtraStack=true -PprobeRunDir=game-test-run-secondary -PhearthwrightProbeJar=/absolute/path/to/candidate.jar
./launch_optional_absence.sh runGameTestServer -PprobeNeoVersion=21.1.268 -PprobeExtraStack=false -PprobeRunDir=game-test-run-absence -PhearthwrightProbeJar=/absolute/path/to/candidate.jar
```

Separate fresh-world tests: a real Gale retaliating at high target acquired from 24.166 blocks, closest 0.701, rose 13.477 blocks, 34 consecutive airborne ticks >2 above start, gravity enabled, target HP 9920.129 (not unlimited cruise). Chaos: three real qualifying boss deaths globally unlocked, ordinary death did not count, two players independent imprinted eggs, actual hatch ticks; accelerated elapsed-age boundary (not multi-day endurance); adult same UUID/name/owner, HP30k, scale1.75; second hatchling remains baby while adult seat occupied. Minimal test: Tensura, Iron & IAF absent, native bridge empty, actual legendary awakening and real melee kill succeed. All three server runs completed BUILD SUCCESSFUL.

No GUI, graphical VFX/FPS or full 238-mod pack claim. Old JAR remains rollback; tested candidate only for disposable playtest until live client verification. Unsupported modded sources that cannot prove exact weapon identity must fail closed, not borrow progress from held items. No redistribution of third-party art/binaries.
