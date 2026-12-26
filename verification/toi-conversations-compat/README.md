# Three-Way Compatibility Add-on: MCA: Conversations × A Trade of Immersion × Tensura Hearthwright

Isolated, fail-closed, reviewable compatibility layer separating UI/voice, flavor rewriting, and authoritative quest/state mechanics. **Zero edits** to `main`, public `yucktheslime/a-trade-of-immersion`, `yucktheslime/toi-kagrenac-server`, shared CI, or `en_us.json`.

## Three-Way Ownership Boundaries

| Layer | Owner | Authority & Opt-Out Contract |
|---|---|---|
| Single dialogue/choice UI & overhead speech bubble | **MCA: Conversations** | Owns the single screen and bubble (`SpokenLines.offerExternal`, `forget`, `clear`). Early text-arrival bubbles are suppressed **only** for managed three-way lines; unmanaged NPCs stay completely unchanged. |
| NPC entity & single voice authority | **MCA Reborn** | Remains authoritative NPC + single TTS voice. |
| Personality/history flavor rewriting | **A Trade of Immersion (TOI)** | Text-only rewrite of **already-authorized** native lines (`greeting`, `joke`, `gift`, `request`, `helper`, `quest`). Uses the verified private seam `rodwave/toi-compat-private-ci` (`7e173334`). Never invokes `playerSpeaks` or executes actions. |
| Quest/outcome, follower AI & relationship state | **Tensura Hearthwright** | Authoritative single resolution of mechanical outcomes (`interactionId` + `generation`) and server-thread delivered-history acknowledgement. |

## All 5 PR #56 Fixes Included
1. **Actual playback-onset hook (`SpeechManagerOnsetAdapter` + `AudioOnsetBubbleGate`):** Bubble displays strictly when audible TTS playback begins (never on text arrival or download start), matching `(speakerUuid, entityId, generation)`.
2. **Managed-only early bubble suppression:** `shouldSuppressEarlyTextBubble(UUID)` returns `true` **only** for managed three-way lines; unmanaged NPCs return `false` and remain completely unchanged.
3. **Replay idempotence:** Duplicate `onLineReceived` with the same `(speakerUuid, entityId, generation)` after `PENDING_AUDIO`, `SHOWING`, `SUPPRESSED_CONFIG`, or completion does **not** re-arm the bubble; distinct identical-text turns (new `generation`) **do** play and display normally.
4. **Server-thread delivered-history acknowledgement with bounded maps:** `prepareAndDeliver` never logs delivered history before UI display or on async completion. `acknowledgeDeliveredOnServerThread(...)` records once strictly on the server thread. All tracking maps are bounded (`512` pairs/speakers, `2048` interactions/completed turns) with FIFO eviction plus entity-unload and world-change cleanup.
5. **Bound to verified private TOI seam `7e173334`:** `ReflectiveThreeWayBridge` matches exact parameter types for `NativeMcaCompatibility.active()` and `NativeLineRewriter.rewriteResolvedLine(ServerPlayer, VillagerEntityMCA, String, String)` / `recordDelivered(ServerPlayer, VillagerEntityMCA, UUID, String, String)` / `reset()`. Public TOI (`f0bd6ae`) untouched.

## Verified API Evidence & Explicit Blockers
- **Private TOI seam `rodwave/toi-compat-private-ci` @ `7e173334076ee7e926e6f93e8472d6ab1340c3f2` (VERIFIED via full patch):**
  - `NativeMcaCompatibility`: `active(): boolean`, `customCompanions(): boolean`, `customVoice(): boolean`, `customDialogue(): boolean`
  - `NativeLineRewriter`: `rewriteResolvedLine(ServerPlayer, VillagerEntityMCA, String, String): CompletableFuture<String>`, `recordDelivered(ServerPlayer, VillagerEntityMCA, UUID, String, String): boolean`, `reset(): void`
- **MCA: Conversations (`otectus/MCAConversations` @ `e5bdafe8d2426fc9b4a23fa6b1628eddd473fbd4`, `mod_version=2.1.2`):**
  - Verified `McaConversationsApi.isAvailable()`, `McaConversationsConfig.spokenLineBubbles()`, `SpokenLines.offerExternal(UUID, Component, int, long, int)`, `forget(UUID)`, `clear()`, `ClientPresentation.spokenLine(UtteranceTag.Id, Component)`.
  - **Blocker:** Pack runs `2.1.3+1.21.1` (CF `10561989`, SHA-1 `6096dbe5a07ee982cf7c6e9120888cf8cfc83e26`), one patch ahead of public GitHub `2.1.2`. Bytecode cannot be decompiled in this VM; verify on Astra's runner.
- **MCA Reborn `7.7.36-beta.3` (SHA-1 `837241e4da732733c307b7385e14d9ec8e93182f`):**
  - **Blocker:** Pinned JAR bytecode is not readable in this VM. Only `net.conczin.mca.client.tts.SpeechManager.INSTANCE` / `onChatMessage(Component, UUID)` is confirmed via `McaBinding` (dispatch-time, not guaranteed audio onset). `SpeechManagerOnsetAdapter` fails closed cleanly with zero invented internal method names so Astra binds the verified onset callback directly.

## Verification Status
- **Ran locally (this VM):** `python3 -I tools/adapters/check_three_way_compat.py` (Python 3.11.2 static + behavioral simulation).
- **Queued for Astra's runner (OpenJDK 17 only here; no `javac`/Gradle/NeoForge runtime):**
  - Compile & run `ThreeWayCompatHarnessTest.java` on Java 21.
  - Verify `mcaconversations` `2.1.3` bytecode & wire `SpeechManagerOnsetAdapter.onRealAudioPlaybackStarted(...)` to the verified `SpeechManager` `7.7.36-beta.3` audio-playback-start hook.
  - Live client/server smoke tests (Gift, tagged quest chat, replay vs. identical-text turn, TTS fallback, bubbles off, unmanaged NPC unchanged).
