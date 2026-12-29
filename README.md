# Unmute

![Unmute icon](src/main/resources/assets/unmute/icon.png)

Unmute turns your outgoing Minecraft chat messages into speech through Simple Voice Chat. Built for players who communicate by typing rather than speaking. The Russian voice packs run locally with no account, cloud API, or subscription.

**Development target:** Minecraft Java 26.1.2, Fabric Loader 0.20.1, Fabric API 0.155.5+26.1.2, Simple Voice Chat 2.6.28, Java 25. Mod Menu is optional. The alpha has passed real Linux Minecraft integration tests. See [QA and limitations](qa/ALPHA11.md).

## Installation

1. Install Fabric for Minecraft 26.1.2 and Fabric API.
2. Put the matching Unmute JAR in the client’s `mods` folder, alongside Simple Voice Chat if you want multiplayer speech (and optionally Mod Menu).
3. Launch Minecraft, choose the speech language and install a model when prompted, finish normal Simple Voice Chat setup, and mute your microphone in its settings.

The compact base JAR contains no model or inference library. Choose a speech language, then a voice model in Unmute's settings; only the selected pack needs to be downloaded. There are two built-in Russian female voices:

| Model | Intended tradeoff | Download / runtime |
| --- | --- | --- |
| Fast (Dialogs-RU) | Lowest speech quality; minimal delay | 275.6 MiB, plus shared ONNX Runtime (88.7 MiB) |
| Balanced (Vosk TTS 0.9) | Good speech quality; short delay | 746.5 MiB, plus shared ONNX Runtime if needed |

Actual delay depends on hardware and whether the model is already loaded. The optional Preload setting (off by default) initializes the selected installed model in the background when entering a world or changing models in-game, before the first message; it does not generate any speech and may temporarily increase startup CPU and memory usage. Vosk levels the active speech volume between short and long utterances while preserving pauses and the volume setting. Vosk defaults are pitch +0.5 semitone, speed 1.15, volume 0.60, and variation 0.20. The installer reports each package's exact download size and verifies its SHA-256 and internal files. The models are independent; one inference engine is retained at a time. Installed files stay in the game instance; no chat text or recordings are sent to download hosts. Once installed, subsequent launches and voice synthesis work offline. For low-memory systems, only use one model at a time; model activation can take several seconds.

The original voice pack is published as the [Dialogs-RU v1 GitHub release](https://github.com/AdminDDM/Unmute/releases/tag/dialogs-ru-v1). Vosk TTS downloads the identical [GitHub Releases mirror](https://github.com/AdminDDM/Unmute/releases/tag/vosk-tts-ru-0.9-v1) first, with the original Alpha Cephei archive as fallback. For manual offline installation, put the verified archive at `unmute/voicepacks/dialogs-ru-v1.zip` in the game instance and let the normal in-game installer verify and unpack it. For Vosk, the same manual installation works with `unmute/voicepacks/vosk-model-tts-ru-0.9-multi.zip`. Interrupted downloads are retained as `.part` files and resumed if the server supports HTTP Range; a completed archive must still match its pinned SHA-256. The runtime can be prepositioned at `unmute/voicepacks/runtime/onnxruntime-1.20.0.jar` if needed. SHA-256 values are pinned in `ModelPack.java`.

Alpha.10 removes the experimental Mat-TTS model due to its high disk usage and latency. Older installations automatically clean up its managed packages in the background on launch; the two remaining packs and saved voice settings are preserved. If Mat was selected, Vosk is preferred; an already installed Dialogs pack is reused if Vosk is not installed. If neither remains installed, the usual language and model chooser opens.

## Behavior

- Mute your microphone in Simple Voice Chat and send normal chat. Audio follows the same proximity or group rules as ordinary speech. Unmuting your microphone immediately cancels ongoing and pending speech. Voice-chat disable and ordinary server moderation are respected.
- No command is spoken by default. Allow-list individual commands and configure how many words after the command to skip. For example, `msg` with `1` skips the recipient name. Beware: allowed commands are spoken to everyone in your current voice channel, not only the command's recipient. Authentication commands are excluded.
- Unmute is client-only. Other players do not need Unmute, only the compatible voice chat. In singleplayer or on a server without a connected voice chat, "Hear yourself" enables local playback; otherwise no speech is generated. Local monitoring is on by default for new configurations; existing choices remain unchanged.
- Choose a Russian voice model under Settings → Model. Each model retains its own speed, pitch (−6 to +6 semitones), volume, variation, stress and numeric normalization settings. Existing Dialogs-RU defaults and user settings are unchanged; Vosk uses its recommended defaults. Vosk's own pronunciation dictionary is always retained, so unfamiliar words and contextual homographs can still be imperfect. Queue, enable/disable, local monitoring and commands remain shared. Two optional, unbound key mappings toggle Unmute and open settings. Mod Menu opens the same settings.
- First launch offers a speech language chooser followed by the available models (Russian for now). Postpone installation or download another model later in settings. Use Delete next to an installed or incomplete model to remove its extracted files, archive and incomplete download; the shared ONNX runtime is removed only when no other installed or partially downloaded Dialogs/Vosk pack needs it. Existing voice preferences are kept for future downloads. Download and speech processing occur off the game thread. Existing verified packs are reused. Switching models invalidates old queued speech and releases the previous engine.

- A loading indicator appears above the hotbar while a voice model is initializing, including cold loads on the first message. It disappears when initialization completes or fails, or when leaving the world.
- Optional compatibility with Video Clips 1.2: synthesized local audio and the outgoing Simple Voice Chat stream can be captured through the recorder's microphone channel. Enable microphone audio in Video Clips; server recording permissions are respected, and local monitoring does not duplicate network speech.

## Build and test

Requires Java 25 and Gradle 9.8.2 (Fabric Loom 1.19.7). Run `./gradlew build` to build the compact base JAR; no voice pack is required to compile. Use `tools/prepare_voicepack.sh` only when producing a new voice pack on a Linux build host. Python is never needed by end users. The cloud QA also uses a direct non-remapped Java 25 compilation because Loom's build-time Unix socket probe is not available in its sandbox; Minecraft 26.1.2 already uses official class names. See `tools/compile-local.sh` and `tools/package_local.py`.

The Dialogs-RU upstream checkpoint is pinned. Its export replaces complex iSTFT with an equivalent real-valued overlap-add operator and verifies numerical parity, and dynamic text lengths. Local synthesis uses ONNX Runtime with two intra-op threads outside the game thread, with native arena allocation and shape-memory caching disabled to reduce retained memory. For short messages and strings of tiny syllables the model derives a temporary alignment output from the unchanged, verified v1 graph, uses a vowel-ending context anchor and preserves the target’s punctuation and post-word pause. Messages without sentence-ending punctuation receive a final period for synthesis only; explicit questions and exclamations are preserved. Tiny consecutive syllables receive individual prosodic boundaries to make them more distinct. The local monitor plays the complete PCM instead of restarting on individual network frames; cosine boundary fades, 200 ms leading and 250 ms trailing silence protect the speech. The voice model may still mispronounce uncommon words, isolated sounds and stresses. No generated speech is written to disk by the mod. ONNX telemetry is disabled. Normal Minecraft chat length is supported; exceptionally long command text is capped at 256 Unicode characters to bound the work.

## In-game settings

See [Alpha.11 QA](qa/ALPHA11.md) for the model selector and game checks.

## Third-party model and notices

Speech model: [Dialogs-RU VITS2](https://huggingface.co/frappuccino/dialogs-ru-vits2) by Ilya Shigabeev and Ilya Latyshev (Langswap). Model and [training dataset](https://huggingface.co/datasets/langswap/dialogs-ru-emotional-conversations) use OpenRAIL. The package includes the license and upstream notices. Usage restrictions in that license apply to use of the derivative model and outputs. The exported graph is a technical conversion, not a new voice model. Russian accent dictionaries and models: [RUAccent](https://github.com/Den4ikAI/ruaccent), MIT. [ONNX Runtime](https://github.com/microsoft/onnxruntime), Apache-2.0. Simple Voice Chat is an optional dependency and is not redistributed in Unmute.

Additional model: [Vosk TTS 0.9](https://github.com/alphacep/vosk-tts), Apache-2.0; the Java backend adapts the upstream pronunciation code (see licenses/Vosk-TTS-Apache-2.0.txt).
