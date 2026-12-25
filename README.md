# Tensura Hearthwright

Private development repository for Minecraft 1.21.1, Java 21, NeoForge.

This tested candidate contains the unified source from Claude's `7ae841e9` plus Rod Wave's verified naming/GUI/rescue, server-safe Iron reflection, and weapon settlement fixes. Exact source archive SHA-256 `c9b6b33bc247c7dab92b5ed5414f74870dfd8e524fd02c83b1a5d3763cd9f175`; JAR SHA-256 `be2cdb7a4b235c18737d92c488f696e1d013ff331d56239625ad76994e594b34`.

20/20 substantive official GameTests passed on Minecraft 1.21.1 NeoForge 21.1.268 with 19 pinned optional mods: nine True Dragon lineages pursue/fly/land; health + persistence, spawn eggs, IAF ascension/person, native naming, Iron spell + native energy, legendary weapon awakening/cascades and elemental settlement. Zero RuntimeDistCleaner in recorded run. See `verification/runtime-268/RESULTS.txt` and original harness. Full pack, graphical client, social menus, FPS, and all natural spawn probabilities not verified. No external game/mod binaries or playtest logs committed.

Keep changes on independent review branches. Gemini review required before merging. Build production with Java 21 and NeoForge 21.1.211; preserve native identity/no replacement and approved visuals.
