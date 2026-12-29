# Unmute

![Unmute icon](src/main/resources/assets/unmute/icon.png)

Unmute turns your outgoing Minecraft chat messages into speech through Simple Voice Chat. Built for players who communicate by typing rather than speaking. The Russian voice pack runs locally with no account, cloud API, or subscription.

**Development target:** Minecraft Java 26.1.2, Fabric Loader 0.20.1, Fabric API 0.155.5+26.1.2, Simple Voice Chat 2.6.28, Java 25. Mod Menu is optional. The first alpha has passed real Linux Minecraft integration tests. See [QA and limitations](qa/README.md).

## Installation

1. Install Fabric for Minecraft 26.1.2 and Fabric API.
2. Put the matching Unmute JAR in the client’s `mods` folder, alongside Simple Voice Chat if you want multiplayer speech (and optionally Mod Menu).
3. Launch Minecraft, install the Russian voice pack when prompted, finish normal Simple Voice Chat setup, and mute your microphone in its settings.

## Behavior

- Mute your microphone in Simple Voice Chat and send normal chat. Audio follows the same proximity or group rules as ordinary speech. Unmuting your microphone immediately cancels ongoing and pending speech. Voice-chat disable and ordinary server moderation are respected.
- No command is spoken by default. Allow-list individual commands and configure how many words after the command to skip. For example, `msg` with `1` skips the recipient name. Beware: allowed commands are spoken to everyone in your current voice channel, not only the command's recipient. Authentication commands are excluded.
- Unmute is client-only. Other players do not need Unmute, only the compatible voice chat. In singleplayer or on a server without a connected voice chat, "Hear yourself" enables local playback; otherwise no speech is generated.
- Choose from Masha, Sveta and Dima with 13 expressive styles. Adjust speed, volume, synthesis variation, queue size, automatic Russian stress and numeric normalization. Two optional, unbound key mappings toggle Unmute and open its settings. Mod Menu opens the same settings.
- First launch installs the packaged Russian model once. The initial QA build bundles the offline model so no separate network download is needed. The installed model is verified and stored in the game directory; audio is held temporarily in memory. A future separately downloadable voice pack can use the same validated format.

## Build and test

Requires Java 25 and Gradle 9.8.2 (Fabric Loom 1.19.7). Prepare the local model pack on a Linux build host with `tools/prepare_voicepack.sh` (Python is for building the pack only, never for end users), then run `./gradlew build`. The cloud QA also uses a direct non-remapped Java 25 compilation because Loom's build-time Unix socket probe is not available in its sandbox; Minecraft 26.1.2 already uses official class names. See `tools/compile-local.sh` and `tools/package_local.py`.

The upstream checkpoint is pinned. The export replaces complex iSTFT with an equivalent real-valued overlap-add operator and verifies all voices/styles, numerical parity, and dynamic text lengths. Local synthesis uses ONNX Runtime with two intra-op threads outside the game thread. No generated speech is written to disk by the mod. ONNX telemetry is disabled. Normal Minecraft chat length is supported; exceptionally long command text is capped at 256 Unicode characters to bound the work.

## In-game settings

![Russian settings in Minecraft 26.1.2](docs/screenshots/settings-ru.png)

## Third-party voices and notices

Speech model: [Dialogs-RU VITS2](https://huggingface.co/frappuccino/dialogs-ru-vits2) by Ilya Shigabeev and Ilya Latyshev (Langswap). Model and [training dataset](https://huggingface.co/datasets/langswap/dialogs-ru-emotional-conversations) use OpenRAIL. The package includes the license and upstream notices. Usage restrictions in that license apply to use of the derivative model and outputs. The exported graph is a technical conversion, not a new voice model. Russian accent dictionaries and models: [RUAccent](https://github.com/Den4ikAI/ruaccent), MIT. [ONNX Runtime](https://github.com/microsoft/onnxruntime), Apache-2.0. Simple Voice Chat is an optional dependency and is not redistributed in Unmute.
