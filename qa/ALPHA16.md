# Alpha.16 — optional Plasmo Voice and exclusive transport

Test target: Minecraft Java 26.1.2, Fabric Loader 0.20.1. All model weights remain
unchanged. Builds contain no Plasmo Voice or SVC code/weights; the APIs are
compile-only.

## Compatibility matrix

All twelve stable Plasmo Voice Fabric artifacts labeled 26.1.x were downloaded
from Modrinth and checked against the release SHA-512. Capability checks
passed for all twelve. Actual Fabric Knot loading and real capture fixture
tests passed for ten: 2.1.9, 2.1.10, 2.1.13, 2.1.14, 2.1.15, 2.1.16,
2.1.17, 2.2.0, 2.2.1 and 2.2.2. Upstream manifests for 2.1.11/2.1.12 exclude
26.1.2; Fabric rejects them before Unmute initializes. No dependency metadata
was overridden. Unknown future hook shapes fail closed.

## Functional results

- PvCompatibilityCheck: 33/33. Transport selection, exclusive explicit
  preferences, 20 ms frames at four sample rates, mono/stereo and hook validation.
- Actual Plasmo capture matrix: 61 assertions × 10 releases = 610/610 after
  fixing a stale-job cancellation race. Real transformed capture, activation and
  encoded classes construct native Plasmo packet objects through fixture UDP/TCP
  endpoints. Each built-in and custom model identity flows through the shared
  SpeechController queue. Proximity/group separation, stream end, absent
  microphone, server mute, global disable and missing private target tested.
- TransportSwitchCheck: 100 rapid changes, no stale-frame leak or dropped new job.
- PvCaptureCheck with exact installed model assets: 71/71 on Plasmo 2.2.2,
  actual Dialogs-RU, Vosk, both Fast Piper, four Chatterbox Balanced and imported
  Piper Irina / Kokoro synthesis. Real generated PCM traversed the capture
  pipeline, with appropriate activation packets and stream ends. No weights
  changed. Cold Vosk first audible frame was 11.62s; cold English Balanced
  roughly 5–6s, so preloading remains important.
- Additional captured physical-microphone sentinel check (2.1.9, raw PCM)
  and real Plasmo Java Opus stereo encode/decode check (2.2.2), 61/61 each.
  Synthetic data replaces the entire raw microphone frame; no sentinel content
  sent in the raw test. Global voice disable and server mute still block audio.
- DualMixinLoadCheck: Plasmo 2.2.2 and SVC 2.6.28 loaded together under actual
  Fabric Knot. Both capture hooks and ChatScreen hook applied.
- These are headless tests using the real Fabric-transformed Minecraft/Plasmo
  classes and model engines, simulated server endpoints, not a second connected
  human Minecraft client or graphical Windows client. Verify real proximity,
  private group, audio devices and Video Clips on the user's actual server
  before publishing a final release.
