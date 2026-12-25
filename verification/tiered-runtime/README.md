# Tiered legendary actual Minecraft verification

This standalone GameTest project exercises the candidate built with Java 21 / NeoForge 21.1.211, on actual NeoForge 21.1.268. Exact candidate SHA-256: `520511287350b2687e9b85ae279ee238b6f3d692c88d6409185f2b43f9b43cec`. See RESULTS.txt. This is not a graphical client or full 238-mod modpack test.

The pinned mod manifest lists exact versions/hashes. Install Java 21 and Gradle 8.12.1 in `tools/jdk21` and `tools/gradle-8.12.1` or use your own Java/Gradle command in `tiered_verification_project`. Stage the listed dependency JARs in `optional_jars/` separately; this repository does not distribute them. Set the candidate JAR path to the immutable compiled build. Run from this folder:

```sh
./launch_tiered_runtime.sh runGameTestServer -PprobeNeoVersion=21.1.268 -PprobeExtraStack=true -PprobeExpectAwaken=true -PprobeDragonFixes=true -PprobeExpectEdgeSettlement=true -PprobeLegendExpansion=true -PprobeLegendTiered=true -PprobeRunDir=game-test-run-tiered -PhearthwrightProbeJar=/absolute/path/to/candidate.jar
```

The first 75/76 run was corrected only in its test fixture to control independently observed native passive magicule regeneration. The identical candidate passed all 76 required tests. The full original run logs and source are preserved separately in the provided evidence ZIP. No third-party JARs, game assets, private user logs or world data are included here. Main must remain unmerged pending client/full-pack checks and independent audit.
