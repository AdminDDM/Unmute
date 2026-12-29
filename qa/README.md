# QA (not included in production JAR)

- `tools/export_dialogs.py`: actual upstream PyTorch checkpoint; 39 speaker/style combinations, nine waveform parity cases, ten short/long duration checks via Java tests. Exported graph: 142,492,902 bytes. Real iSTFT relative difference below 3.1e-7 in nine original cases; original-vs-ONNX relative L2 below 0.01 in nine cases.
- `qa/jet/EngineCheck.java`: actual ONNX Java runtime, real RUAccent models, 39 combinations, five extra short/long inputs and command/queue checks passed. Cold first phrase about 1.4s; warm test phrases around 0.15–0.25s on the QA cloud CPU (not Minecraft FPS measurement). No Python at inference time.
- Fabric loader 0.20.1 / Minecraft 26.1.2 / SVC 2.6.28 / Mod Menu 18.1.0-beta.2. Real client initial install screen, extracted checksum-verified model, 13 settings widgets, command settings screen and clean client exit passed. Separate native Linux dummy display and offline test world; online services and actual audio hardware not used.
- `qa/harness`: dedicated test-only client and server hooks to drive real game chat and observe SVC audio. Never ship this harness with Unmute.

The first multiplayer run found a Mixin package classloading bug when no capture device existed. The fallback class was moved outside the Mixin package before rerunning. A complete multiplayer result must be recorded before declaring the project ready.
