# Isolated native three-way review add-on (not yet release)
Requires exact MCA/Conversations and private TOI 0.6.4-hwcompat.1, Hearthwright 0.6.7. Replaces the marker JAR; do not install both. Native game actions and quest logic untouched.

- Existing Conversations tagged GUI lines delivered through McaHandles retain native voice and text, server stages the exact line once and accepts only display acknowledgement of its own key/session from that player.
- Existing untagged native GUI side replies are intercepted only with client's native TTS unavailable (online disabled and no preview voice pack); same GUI session checked after bounded TOI rewrite, no duplicate command or action. Native speech remains untouched in any TTS-capable configuration. For exact managed tagged native GUI voice-pack lines, scope the native synchronous speech call, capture its actual SoundInstance and show the exact bubble only after NeoForge's post-Channel.play event. Online/realtime/cached async routes remain native and unsupported; no guessed audio correlation.
- Receipts are independent of overhead bubble configuration; server records only its staged text/action, not client text. Stale sessions, absence, replay and wrong player fail closed.
- This is not proof of graphical playback. Dedicated server regression scheduled; actual GUI interaction and audio fixture still required before shipping.
