# Changelog

## 0.1.0-alpha.16

- Add optional Plasmo Voice transport, automatic detection, explicit transport selection and exclusive server-advertised activation/channel selection. Preserve mute, permission, codec/encryption and voice-only chat behavior.
- Support missing physical audio devices with a paced silent clock; feed generated PCM through the original capture pipeline. Fail closed if future Plasmo versions change the safety-critical hooks.
- Avoid stale speech jobs clearing a newer queue during rapid voice/transport switching.

## 0.1.0-alpha.15

- Add a configurable voice-only prefix (default %). Intercept before the vanilla recent-chat history and packet send; synthesize the text locally and send only normal voice audio. Matching text never falls back to public chat if voice is unavailable. Blank prefix disables this feature.
- Display the selected voice language code in the settings Model button and clarify English Balanced delay and shared package size.

## 0.1.0-alpha.14.1

- Fix a Windows native ONNX Runtime version mismatch by running English Balanced in a persistent independent Java worker. No new model download is needed.
- Keep the loading HUD on the newest model when switching rapidly.
- Place English before Russian and Custom Models; use Male 1 / Male 2 labels and clarify the mod description.

## 0.1.0-alpha.14

- Add English built-in voices: independently downloadable Fast Female (Piper LJSpeech) and Fast Male (Piper Joe), plus one shared quantized Chatterbox Balanced package with two female and two male voices.
- Include all six English prerecorded local UI previews, using the translated Russian sample. Paginate longer model lists and clearly indicate shared Balanced deletion.
- Run all English synthesis offline after installation. Preload Balanced by default when selected, and prepare short text chunks ahead of playback to reduce first-audio latency on long messages.

- Tint the primary Model selector using the vanilla button sprites in a muted red palette; keep text, interaction and narration unchanged.
- Compact the custom Piper and Kokoro settings grids without rows containing empty control slots. Built-in layouts remain unchanged.

## 0.1.0-alpha.13

- Add local Piper and sherpa-onnx Kokoro model import in the existing language selector, grouped by language.
- Download verified optional native engines on demand, validate imports through actual speech synthesis, preserve independent voice settings and remove unused engines on deletion.
- Keep Fast and Balanced models and their prerecorded previews.
- Replace the mod icon with the supplied new icon.

## 0.1.0-alpha.12

- Preview both Russian voice choices directly in the model chooser without installing any model. The same prerecorded examples are accessible from settings; examples use local Minecraft UI audio, not the microphone or speech engine.
- Show consistent quality and latency summaries, approximate installed sizes (~500 MB Fast, ~1 GB Balanced), and larger temporary disk space required during installation.

## 0.1.0-alpha.11

- Add a voice model initialization indicator above the hotbar.
- Rename Russian model choices Fast and Balanced, no gold highlighting.
- Enable local monitoring by default for new configurations; preserve existing preferences.
- Record Unmute speech in Video Clips through its microphone channel, obeying server permissions and avoiding duplicate capture with local monitoring.

## 0.1.0-alpha.10

- Removed experimental Mat-TTS v3 and its portable runtime/download option.
- Existing Mat installations are cleaned up in the background; the old selected model migrates to Vosk (or installed Dialogs if Vosk is absent) with its saved profile or recommended defaults. Dialogs and Vosk packages remain untouched.

## 0.1.0-alpha.9

- Choose the speech language before selecting a model. Russian is currently available.
- Delete installed and partially downloaded voice packs from the model chooser, with confirmation. Shared inference runtime is retained only while another voice pack needs it.
- Optional model preloading when entering a world or choosing an installed model in-game; loading runs off the render thread, speech synthesis still starts only after chat. Off by default.
- Level Vosk speech by active voiced RMS instead of the highest transient peak, preserving punctuation pauses and the volume slider. Short phrases are less disproportionately loud.
- Clarify quality/latency tradeoffs for Dialogs-RU, Vosk and Mat-TTS; highlight Vosk in gold as the recommended balance. Set Vosk defaults to pitch +0.5 st, speed 1.15, volume 0.60 and variation 0.20; existing user settings are preserved.

## 0.1.0-alpha.8

- Prefer a verified GitHub Releases mirror for Vosk TTS, with the original Alpha Cephei archive as fallback. The model contents are unchanged.
- Keep partial downloads across connection errors and game restarts. Resume via HTTP Range where supported; verify size and pinned SHA-256 before installation.

## 0.1.0-alpha.7

- Add optional Vosk TTS 0.9 (fast) and Mat-TTS v3 (higher quality, slower) Russian voice models alongside Dialogs-RU.
- Choose models in settings or on first launch, see the speed/quality tradeoff, and install only the model you choose; no large model is bundled in the mod JAR.
- Save independent voice settings and restore them when switching. Cancel pending speech on model switch and release the old engine.
- Vosk runs using the shared native ONNX runtime; Mat uses a self-contained offline CPU runtime on Windows/Linux x64.

## 0.1.0-alpha.6

- Add a final period to speech text lacking sentence-ending punctuation; preserve existing full stops, questions and exclamations. Original Minecraft chat is unchanged.
- Shorten the startup audio guard from 300 ms to 200 ms; retain the complete-utterance buffer, boundary fades and 250 ms trailing guard.
- Disable native ONNX allocation arenas and shape-memory caching to reduce retained memory during repeated synthesis.

## 0.1.0-alpha.5

- One Russian voice with no named presets or selector; simplified the settings and installation screens.
- Existing settings and installed model are migrated automatically without a new download.
- Preserved pitch, speed, volume, variation, optional automatic stress and the same speech pipeline.

## 0.1.0-alpha.4

- Fixed the language pack label and the Minecraft keybinding category translation; Mod Menu lists rolano and the GitHub project links.
- Store independent voice settings and migrate the previously active voice’s settings without resetting them.
- Reworked short-phrase context and included the final punctuation/pause instead of truncating the last consonant; added separation between consecutive tiny syllables.
- Added raised-cosine audio boundary fades and a 250 ms trailing guard.
- Existing voice pack stays compatible. Some words and unusual syllables can still be imperfect because of the underlying model.

## 0.1.0-alpha.3

- Improved one- and two-word pronunciation by preserving the target token interval using the pinned model’s duration alignment.
- Added 300 ms leading and 180 ms trailing silence and a higher-quality band-limited sample-rate conversion.
- Local monitor now plays complete utterances from a single prefilled buffer, independent of outgoing network frame timing.
- Replaced emotion selection with a pitch slider (−6 to +6 semitones); neutral style is used for speech. Pitch preserves the chosen speaking speed and affects other voice-chat clients too.
- Existing Dialogs-RU v1 installation is reused; no new model download is needed.

## 0.1.0-alpha.2 (downloadable packages)

- Base JAR now contains only mod code and small UI resources.
- One-time in-game download of the independently pinned model and ONNX Runtime, with progress and SHA-256 verification.
- No separate installation of Python, no cloud speech or chat uploads.
- Reuse previously installed voice models; voice generation works offline after setup.
- The pinned Russian voice package is available from the public GitHub release; a clean in-game installation verifies the package before use.

## 0.1.0-alpha.1 (tested alpha)

- Client-side Russian Dialogs-RU speech for Minecraft 26.1.2.
- Offline model and speech style selection.
- Simple Voice Chat integration, mute-gated playback, command allow-list and bounded queue.
- Russian / English UI and optional key mappings, local preview and monitoring.
- Verified native Java synthesis, a real three-client SVC server and singleplayer without SVC. See the QA report for remaining platform/hardware checks.
