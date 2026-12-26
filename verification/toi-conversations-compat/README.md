# Three-Way Compatibility Add-on: MCA: Conversations × A Trade of Immersion × Tensura Hearthwright

Isolated, fail-closed, reviewable compatibility layer separating UI/voice, flavor rewriting, and authoritative quest/state mechanics. **Zero edits** to `main`, public `yucktheslime/a-trade-of-immersion`, `yucktheslime/toi-kagrenac-server`, shared CI, or `en_us.json`.

## Three-Way Ownership Boundaries

| Layer | Owner | Authority & Opt-Out Contract |
|---|---|---|
| Single dialogue/choice UI & overhead speech bubble | **MCA: Conversations** | Owns the single screen and bubble (`SpokenLines.offerExternal`, `forget`, `clear`). No duplicate chat/overlays. |
| NPC entity & single voice authority | **MCA Reborn** | Remains authoritative NPC + single TTS voice. |
| Personality/history flavor rewriting | **A Trade of Immersion (TOI)** | Text-only rewrite of **already-authorized** native lines (ordinary buttons: `greeting`, `joke`, `gift`, `request`, `helper`, plus `quest` lines). Never invokes `playerSpeaks` or executes actions. TOI custom companions & separate TTS are **opt-out** when compat marker is active (never globally deleted). |
| Quest/outcome, follower AI & relationship state | **Tensura Hearthwright** | Authoritative single resolution of mechanical outcomes (`interactionId` + `generation`). |

## Verified API Signature Evidence

### 1. MCA: Conversations (`otectus/MCAConversations`, branch `neoforge/1.21.1` @ `c9d122f3ab9673c01ab661e7f19449b0af1f6cf8`)
- Repo `gradle.properties`: `mod_version=2.1.2`, `neoforge_version=21.1.268`, `mca_probe_versions` includes `7.7.36-beta.3+1.21.1`. *(Pack version note: Esau's pack runs `2.1.3+1.21.1`; verify `SpokenLines` and `McaConversationsApi` signatures match 2.1.3 bytecode on Astra's runner.)*
- Public v1 SPI (`dev.otectus.mcaconversations.api.v1.McaConversationsApi`, `API_VERSION = 1`):
  - `isAvailable(): boolean`
  - `queryIdentity(ServerLevel, UUID): Optional<SocialIdentityView>`
  - `queryEmotion(ServerLevel, UUID): Optional<EmotionalStateView>`
  - `queryRelationship(ServerLevel, UUID, UUID): Optional<RelationshipView>`
  - `queryMemories(ServerLevel, UUID, Optional<UUID>, int): List<MemoryView>`
  - `contributeExternalMemory(ServerLevel, MemoryView): boolean`
  - `publishExternalEvent(MinecraftServer, SocialEventView): boolean`
  - `extensions(): SocialExtensionRegistry` (`CustomDialogueActionProvider`, `SocialContextProvider`, `ValidatedConsequenceHandler`, `CinematicGuiExtensionSpi`, etc.)
- Client bubble API (`dev.otectus.mcaconversations.client.attention.SpokenLines`):
  - `offerExternal(UUID speaker, Component text, int entityId, long now, int durationTicks): boolean`
  - `offer(UtteranceTag.Id, Component, int entityId, long now, int durationTicks): boolean`
  - `forget(UUID speaker): void`
  - `clear(): void`
- **Critical Audio-Sync Finding:** `SpokenLines` has **no built-in TTS audio-playback-start callback**. `ChatModeSpeech.onSystemMessage(Component, boolean)` -> `VillagerChatInterceptor.interceptSystemMessage(Component, false)` shows bubbles on **text arrival**, not audio onset. `AudioOnsetBubbleGate` bridges this gap by holding a `PENDING_AUDIO` entry keyed by `(speakerUuid, entityId, generation)` until actual MCA audio playback starts (or bounded text-only fallback triggers on TTS disabled/error/unsupported/timeout).

### 2. A Trade of Immersion (`yucktheslime/a-trade-of-immersion`, `f0bd6ae07ce374e63d374068604a84428cca529a`, `mod_version=0.6.4`)
- Verified public classes (READ-ONLY):
  - `dev.yucktheslime.tradeofimmersion.voice.McaLineVoice.maybeVoiceScripted(Object messenger, String text)`
  - `dev.yucktheslime.tradeofimmersion.voice.ToiVoicePolicy.shouldVoiceScriptedMcaLine(boolean, boolean, boolean): boolean`
  - `dev.yucktheslime.tradeofimmersion.voice.ToiVoicePolicy.shouldSuppressMcaTts(boolean, boolean, boolean): boolean`
  - `dev.yucktheslime.tradeofimmersion.voice.VoiceSync.spoke(Entity, String, String, String, String)` (emits `VoiceImminentPayload(int entityId, UUID speaker)` before MCA `VillagerMessage`)
- **Explicit Mismatch Flag:** Astra's proposed compat seam (`m_FcwoZzDAaaOxbiYe`):
  - `dev.yucktheslime.tradeofimmersion.compat.NativeMcaCompatibility.active(): boolean`
  - `dev.yucktheslime.tradeofimmersion.compat.NativeLineRewriter.rewriteResolvedLine(ServerPlayer, VillagerEntityMCA, String, String): CompletableFuture<String>`
  - `dev.yucktheslime.tradeofimmersion.compat.NativeLineRewriter.recordDelivered(ServerPlayer, VillagerEntityMCA, UUID, String, String): boolean`
  - These classes **do not exist** on public TOI `f0bd6ae` (`compat/` only contains `McaEditorBridge.java`). `ReflectiveThreeWayBridge` binds to them **reflectively and fails closed** (returns `false` / falls back to original native line) whenever absent.

## Files
- `ThreeWayLineCoordinator.java` — Pure-Java single-resolution, flavor-only rewrite, stale-generation guard, and exactly-once delivery ledger.
- `AudioOnsetBubbleGate.java` — Pure-Java `(speakerUuid, entityId, generation)` true-audio-onset bubble state machine with bounded text-only fallback and disconnect/world-change cleanup.
- `ReflectiveThreeWayBridge.java` — Fail-closed NeoForge reflective adapter wiring `McaConversationsApi`, `SpokenLines`, and Astra's proposed TOI compat seam.
- `tools/adapters/check_three_way_compat.py` — Static contract + behavioral invariant checks (run locally with `python3 -I`).

## Verification Status
- **Static & logic simulation (passed locally):** `python3 -I tools/adapters/check_three_way_compat.py`
- **Java 21 compile & live client/server GameTests:** Queued for Astra's runner (this VM has OpenJDK 17 `java` only — no `javac`, Gradle, or NeoForge runtime deps). Verify exact MCA: Conversations `2.1.3` bytecode signatures and actual MCA Reborn `SpeechManager` playback-start hook on the live client.
