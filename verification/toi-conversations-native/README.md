# Isolated native three-way review add-on (not yet release)
Requires exact MCA/Conversations and private TOI 0.6.4-hwcompat.1, Hearthwright 0.6.7. Replaces the marker JAR; do not install both. Native game actions and quest logic untouched.

- Existing Conversations tagged GUI lines delivered through McaHandles retain native voice and text, server stages the exact line once and accepts only display acknowledgement of its own key/session from that player.
- Existing untagged native GUI side replies are intercepted only with client's native TTS unavailable (online disabled and no preview voice pack); same GUI session checked after bounded TOI rewrite, no duplicate command or action. Native speech remains untouched in any TTS-capable configuration. No audio sync change for unsupported audio paths.
- Receipts are independent of overhead bubble configuration; server records only its staged text/action, not client text. Stale sessions, absence, replay and wrong player fail closed.
- This is not proof of graphical playback. Native client/server tests still required before shipping.
