# Alpha.13 — local custom voice imports
## Scope
- Minecraft 26.1.2 Fabric, existing settings and SVC PCM route.
- Custom voices are grouped by user-entered normalized language tag; imports use unique IDs, not user filenames. Built-in IDs and old JSON profiles remain compatible.
- Official pinned runtime archives: [Piper 2023.11.14-2](https://github.com/rhasspy/piper/releases/tag/2023.11.14-2), [sherpa-onnx 1.12.20](https://github.com/k2-fsa/sherpa-onnx/releases/tag/v1.12.20). No engine or user model is embedded in the base JAR.
- Piper supports standard compatible ONNX and JSON voice pairs. Kokoro supports sherpa-onnx-compatible exports with voices.bin, tokens.txt, espeak-ng-data and any lexicons. Not arbitrary ONNX. Runtime download is explicit at import, not startup. The Piper import supports legacy configurations with redundant multi-codepoint phoneme aliases by using existing component phoneme IDs in the copied config, without touching the source file.
- Per-utterance native process has timeout and temporary audio file cleanup. User-provided models must be trusted; process isolation is not a security sandbox. Windows/macOS binary formats are configured; actual inference tested on Linux only.
- New icon derived from the exact user-provided 1500×1500 PNG, scaled to 128×128.

## Reproduce the QA
`qa/alpha13/CustomVoiceQA.java` expects a fixture directory with the official Piper Linux archive and sherpa-onnx v1.12.20 Linux archive (named `sherpa-old.tar.bz2`), Piper RU Irina medium and EN Lessac medium ONNX+JSON files from [piper-voices](https://huggingface.co/rhasspy/piper-voices), and extracted [Kokoro int8 en v0.19](https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/kokoro-int8-en-v0_19.tar.bz2). It runs actual imports and synthesis using the code from the packaged mod, verifies profile persistence, queue frames, bad-model rejection and removal. Runtime archives are checked using the same pinned length/SHA-256 as the installer; prepositioned archives avoid a duplicate download in QA.

## Results
- **24/24** custom-voice checks passed through the exact production class path: Piper Russian Irina medium and English Lessac medium, Kokoro English v0.19; PCM generation, normal 960-sample outgoing frames through SpeechController, queue clearing after switching, independent profiles across restart, invalid speaker/ONNX rejection, archive traversal, and deletion without touching built-in models. Linux x64; audio outputs were non-silent.
- **1/1** supplemental Kokoro v1.1 int8 multilingual import and Chinese synthesis passed (see `MultiQA.java`, takes fixture and scratch root arguments). The source package was `kokoro-int8-multi-lang-v1_1.tar.bz2` from the official sherpa-onnx TTS release.
- **28/28** existing LoadingMonitorCheck and VoicePreviewCheck assertions passed, including real Minecraft Vorbis decoding and separate local preview paths.
- All changed source classes compiled with Java 25 against the official Minecraft 26.1.2 game classes and Fabric libraries. The artifact reuses unchanged classes from the exact previous alpha.12 JAR; the full Gradle dependency resolution was not repeated because Modrinth dependency fetching was blocked, not because of a source compile error.
- The Linux Xorg dummy display could not establish listening sockets; no visual click-through of the actual Minecraft menu and no real remote SVC client pair or Windows/macOS inference test was possible this run. Windows and macOS native archive hashes and executable paths were checked. The Linux tests use real native inference binaries, not mocked synthesized audio.
- The core class ABI used by unchanged SVC bridge and mixins is maintained. No change to existing built-in model assets, SVC integration, or previews.

