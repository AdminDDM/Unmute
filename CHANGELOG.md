# Changelog

## 0.1.0-alpha.4

- Fixed the language pack label and the Minecraft keybinding category translation; Mod Menu lists rolano and the GitHub project links.
- Store independent voice profiles for Masha and Dima; migrate the previously active voice’s settings without resetting them. Masha defaults to speed 0.80, pitch +2 semitones, variation 0.30, volume 0.90; Dima defaults to speed 0.82, pitch −1 semitone, variation 0.20, volume 0.90, automatic stress off.
- Reworked short-phrase context and included the final punctuation/pause instead of truncating the last consonant; added separation between consecutive tiny syllables.
- Added raised-cosine audio boundary fades and a 250 ms trailing guard.
- Existing voice pack stays compatible. Some words and unusual syllables can still be imperfect because of the underlying model.

## 0.1.0-alpha.3

- Improved one- and two-word pronunciation by preserving the target token interval using the pinned model’s duration alignment.
- Added 300 ms leading and 180 ms trailing silence and a higher-quality band-limited sample-rate conversion.
- Local monitor now plays complete utterances from a single prefilled buffer, independent of outgoing network frame timing.
- Reduced the selectable voices to Masha and Dima; old Sveta selections migrate to Masha. Replaced emotion selection with a pitch slider (−6 to +6 semitones); neutral style is used for speech. Pitch preserves the chosen speaking speed and affects other voice-chat clients too.
- Existing Dialogs-RU v1 installation is reused; no new model download is needed.

## 0.1.0-alpha.2 (downloadable packages)

- Base JAR now contains only mod code and small UI resources.
- One-time in-game download of the independently pinned model and ONNX Runtime, with progress and SHA-256 verification.
- No separate installation of Python, no cloud speech or chat uploads.
- Reuse previously installed voice models; voice generation works offline after setup.
- The pinned Russian voice package is available from the public GitHub release; a clean in-game installation verifies the package before use.

## 0.1.0-alpha.1 (tested alpha)

- Client-side Russian Dialogs-RU speech for Minecraft 26.1.2.
- Three voices, 13 styles and offline model installation.
- Simple Voice Chat integration, mute-gated playback, command allow-list and bounded queue.
- Russian / English UI and optional key mappings, local preview and monitoring.
- Verified native Java synthesis, a real three-client SVC server and singleplayer without SVC. See the QA report for remaining platform/hardware checks.
