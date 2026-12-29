# Changelog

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
