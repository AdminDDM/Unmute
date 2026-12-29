# Unmute

![Unmute icon](src/main/resources/assets/unmute/icon.png)

Unmute turns your outgoing Minecraft chat messages into speech through Simple Voice Chat. Built for players who communicate by typing rather than speaking. The Russian voice pack runs locally with no account, cloud API, or subscription.

**Development target:** Minecraft Java 26.1.2, Fabric Loader 0.20.1, Fabric API 0.155.5+26.1.2, Simple Voice Chat 2.6.28, Java 25. Mod Menu is optional. The alpha has passed real Linux Minecraft integration tests. See [QA and limitations](qa/ALPHA5.md).

## Installation

1. Install Fabric for Minecraft 26.1.2 and Fabric API.
2. Put the matching Unmute JAR in the client’s `mods` folder, alongside Simple Voice Chat if you want multiplayer speech (and optionally Mod Menu).
3. Launch Minecraft, install the Russian voice when prompted, finish normal Simple Voice Chat setup, and mute your microphone in its settings.

The tiny base JAR contains no model or inference library. The explicit one-time install downloads the pinned ONNX Runtime 1.20.0 (88.7 MiB) from Maven Central and the Russian voice pack (275.6 MiB). The screen reports progress and verifies size and SHA-256 before use. Installed files stay in the individual game instance; no chat text or recordings are sent to the download hosts. Once installed, subsequent launches and voice synthesis do not require the Internet.

The voice pack is published as the [Dialogs-RU v1 GitHub release](https://github.com/AdminDDM/Unmute/releases/tag/dialogs-ru-v1). For manual offline installation, put the verified archive at `unmute/voicepacks/dialogs-ru-v1.zip` in the game instance and let the normal in-game installer verify and unpack it. The runtime can be prepositioned at `unmute/voicepacks/runtime/onnxruntime-1.20.0.jar` if needed. SHA-256 values are pinned in `ModelPack.java`.

## Behavior

- Mute your microphone in Simple Voice Chat and send normal chat. Audio follows the same proximity or group rules as ordinary speech. Unmuting your microphone immediately cancels ongoing and pending speech. Voice-chat disable and ordinary server moderation are respected.
- No command is spoken by default. Allow-list individual commands and configure how many words after the command to skip. For example, `msg` with `1` skips the recipient name. Beware: allowed commands are spoken to everyone in your current voice channel, not only the command's recipient. Authentication commands are excluded.
- Unmute is client-only. Other players do not need Unmute, only the compatible voice chat. In singleplayer or on a server without a connected voice chat, "Hear yourself" enables local playback; otherwise no speech is generated.
- A single neutral Russian voice. Adjust speech speed, pitch (−6 to +6 semitones, independent of speed), volume, synthesis variation, automatic Russian stress and numeric normalization. Defaults: speed 0.80, pitch +2, variation 0.30 and volume 0.90. Queue size, enable/disable, local monitoring and allowed commands remain available. Two optional, unbound key mappings toggle Unmute and open its settings. Mod Menu opens the same settings.
- First launch offers the Russian voice pack. You can postpone installation, and install later in settings. The model and runtime download on the installer thread, not the game thread. Existing verified model and runtime installations are reused, with no redownload needed. Older settings are automatically migrated to the single voice.

## Build and test

Requires Java 25 and Gradle 9.8.2 (Fabric Loom 1.19.7). Run `./gradlew build` to build the compact base JAR; no voice pack is required to compile. Use `tools/prepare_voicepack.sh` only when producing a new voice pack on a Linux build host. Python is never needed by end users. The cloud QA also uses a direct non-remapped Java 25 compilation because Loom's build-time Unix socket probe is not available in its sandbox; Minecraft 26.1.2 already uses official class names. See `tools/compile-local.sh` and `tools/package_local.py`.

The upstream checkpoint is pinned. The export replaces complex iSTFT with an equivalent real-valued overlap-add operator and verifies numerical parity, and dynamic text lengths. Local synthesis uses ONNX Runtime with two intra-op threads outside the game thread, with native arena allocation and shape-memory caching disabled to reduce retained memory. For short messages and strings of tiny syllables the model derives a temporary alignment output from the unchanged, verified v1 graph, uses a vowel-ending context anchor and preserves the target’s punctuation and post-word pause. Messages without sentence-ending punctuation receive a final period for synthesis only; explicit questions and exclamations are preserved. Tiny consecutive syllables receive individual prosodic boundaries to make them more distinct. The local monitor plays the complete PCM instead of restarting on individual network frames; cosine boundary fades, 200 ms leading and 250 ms trailing silence protect the speech. The voice model may still mispronounce uncommon words, isolated sounds and stresses. No generated speech is written to disk by the mod. ONNX telemetry is disabled. Normal Minecraft chat length is supported; exceptionally long command text is capped at 256 Unicode characters to bound the work.

## In-game settings

![Russian settings in Minecraft 26.1.2](docs/screenshots/settings-ru-alpha5.jpg)

## Third-party model and notices

Speech model: [Dialogs-RU VITS2](https://huggingface.co/frappuccino/dialogs-ru-vits2) by Ilya Shigabeev and Ilya Latyshev (Langswap). Model and [training dataset](https://huggingface.co/datasets/langswap/dialogs-ru-emotional-conversations) use OpenRAIL. The package includes the license and upstream notices. Usage restrictions in that license apply to use of the derivative model and outputs. The exported graph is a technical conversion, not a new voice model. Russian accent dictionaries and models: [RUAccent](https://github.com/Den4ikAI/ruaccent), MIT. [ONNX Runtime](https://github.com/microsoft/onnxruntime), Apache-2.0. Simple Voice Chat is an optional dependency and is not redistributed in Unmute.
