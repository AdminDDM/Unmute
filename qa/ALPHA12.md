# Alpha.12 — prerecorded preview and model storage guidance

## Changes
- Model chooser: Fast and Balanced have independent Preview buttons, including with neither pack installed. Clicking a preview neither changes the selected model nor initiates downloads, synthesis, or SVC transmission. Both use Minecraft's UI sound category and stop the previous preview before replay/switch. Closing/navigating out of either preview screen stops playback.
- UI descriptions have the same quality · latency structure in both English and Russian. Selector displays installation state and approximate installed size. Installer shows measured-size rounded guidance separately from temporary free space required for the initial download and extraction, including the shared runtime.
- No changes to the runtime synthesis, speech settings, network path, model archives or checksums.

## Source and audio
Exact supplied text: «Привет, дорогой игрок! Спасибо тебе за скачивание этого мода».
Generated using the alpha.11 production Java engines at commit d30d3c8, pinned verified model archives and ONNX Runtime 1.20.0. Default Fast profile speed .8, volume .9, variation .3, pitch +2; Balanced speed 1.15, volume .60, variation .2, pitch +.5. Both use default normalization and stress settings. No alternative TTS. The original PCM was 48 kHz mono signed 16-bit, no clipped samples; converted to Ogg Vorbis q6 with no resampling. Durations 4.827 s and 5.095 s; both preview clips total 105,784 bytes.
- Dialogs-RU OGG SHA-256: e5899696a5c7c164093420ba4cfa355f458b639120e21d4981ce997a4c095591
- Vosk OGG SHA-256: ab028ba5c22c1f14896c3410ff414a83ee49d33454abeb4367f8fbdac88ce840
- Measured extracted model sizes: Dialogs-RU 455,178,566 B; Vosk 936,891,091 B. Shared runtime 92,987,839 B. First installation retains compressed archive concurrently with extraction (289,035,079 B / 782,787,154 B), so the estimated peak is approximately 837 MB / 1.813 GB excluding small file-system overhead. Rounded temporary guidance: 900 MB / 1.9 GB. Installed estimates: 500 MB / 1 GB per model, shared runtime once.

## Verification
- Compiled all Java production classes with Java 25 against the real Minecraft 26.1.2 client, Fabric API, Fabric Loader, Simple Voice Chat 2.6.28, Mod Menu, and ONNX Runtime using the repo's local build.
- The standalone Java QA (VoicePreviewCheck) uses actual Minecraft 26.1.2 sound registration serializer, event identifier/resource resolution, Vorbis decoder, and SimpleSoundInstance. A recording test double at the SoundManager boundary confirms local UI playback routing, no model dependency, correct asset per choice, no concurrent previews, and stop on departure. 17/17 assertions.
- The cloud X11 server was unable to establish listening sockets; full graphical menu rendering and hardware playback on Windows were not verified in this run. The two samples were synthesized and their OGGs decoded successfully through the real game decoder, so no arbitrary substitute audio is present.
- Existing LoadingMonitorCheck passed 11/11 assertions unchanged. Final JAR CRC, locale-key parity (63 keys), audio count, version and absence of embedded model/runtime all passed.
- Final JAR: 241,351 bytes, SHA-256 `210b59eef703756326459ff48dc6a6a722c1550d7bc4ebdf7dcfcc56a71ccb75`.
