# Alpha.15 — client-only spoken chat prefix

- Default `%`; configuration persists with old installations defaulting to `%`.
- Empty disables; 1–8 code points, no slash, whitespace or control characters.
- ChatScreen HEAD injection cancels before vanilla recent-chat history and
  ClientPacketListener.sendChat. The actual MC 26.1.2 handler bytecode confirms
  history insertion and send happen inside the intercepted method. Fabric
  ALLOW_CHAT is a second pre-packet veto for direct sendChat callers.
- VoiceOnlyCheck passed 30 assertions, including the actual Fabric ALLOW_CHAT
  dispatcher, default/custom/disabled persistence, Unicode, normal chat,
  empty messages, unavailable voice, simulated GUI history/server send and
  thrown errors. The test did not launch a graphical Minecraft client or
  observe a live server console. Test in-game with a second client before release.
- The ordinary speech queue, SVC group routing, preview, and commands remain.
  Unmute does not send the text as a packet; the voice audio is still normal SVC
  traffic and other software may record or transcribe it.
- Include previously requested RU/EN language code and English Balanced label
  refinements. Russian Vosk weights and inference settings unchanged.

- MixinLoadCheck loaded the real Minecraft 26.1.2 ChatScreen through Fabric Knot with the packaged alpha.15 JAR and no SVC mod. Exported transformed bytecode shows the cancel/return before addRecentChat and sendChat. Invoking actual handleChatInput on a headless uninitialized screen with voice unavailable returned normally for prefixed text and reached the original vanilla path for ordinary text. No live multiplayer server or graphical UI was launched.
