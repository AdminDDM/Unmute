# Unmute 0.1.0 release candidate audit — 2027-01-01

Minecraft 26.1.2, Java 25.0.5.1+2, Fabric Loader 0.20.1, Fabric API
0.155.5+26.1.2, Linux x64. This is a staged release candidate, not a
claim of complete Windows/macOS or live-server validation.

## Repeated alpha.16 audit

- Exact user-distributed JAR SHA-256:
  55a28b5769a89fd5d5d2e089f8dd8d6a6bc1f052e7c6568b1c921fd1185cdc21.
- Actual Fabric Knot loading: neither backend (4 checks), SVC only (6),
  Plasmo only (8), both (10), including actual ChatScreen private-prefix
  injection and cancellation with no available controller.
- Plasmo capture: 61 assertions × 10 actual upstream versions = 610 passed.
  Versions 2.1.9, 2.1.10, 2.1.13, 2.1.14, 2.1.15, 2.1.16, 2.1.17,
  2.2.0, 2.2.1, 2.2.2. Releases 2.1.11/2.1.12 exclude 26.1.2 in
  their upstream metadata; no override.
- All eight built-in packs installed and validated against pinned model
  and runtime hashes. Real Russian Fast and Balanced, six English
  voices and imported Piper Irina / Kokoro all produced audible PCM
  through real Fabric-transformed Plasmo capture with fixture endpoints.
  71 assertions passed. Real capture packets/activations/stream ends,
  private group selection, missing channel, global disable and server
  mute were covered. No weights changed.

## RC.1 change and validation

The SVC no-microphone fallback was previously limited to 2.6.28. RC.1
uses a bytecode capability check for the original microphone factory
and exception handler and does not change ordinary SVC routing.

RC artifact SHA-256:
ad81b2f1debea0f5456510cb0e72cb87023a9e6e9160d4ff89ccc52ec946ab9e

- 14 actual Simple Voice Chat builds passed Fabric loading and client
  microphone-hook checks (2.6.15 through 2.6.28 inclusive; 2.6.15 is
  labeled 26.1.1 upstream but also lists 26.1.2).
- 38 checks × 14 builds = 532 passed using each actual SVC merge-event
  implementation with fixture client APIs; all ten model identities,
  ordinary frame length, muted/unmuted, disconnected, disabled,
  group transition and cancellation. Synthetic fixture PCM is not a
  real model inference or a second connected Minecraft client.
- 10 repeated regression sets passed: VoiceOnlyCheck (30), TransportSwitchCheck
  (100), PvCompatibilityCheck (33), DownloadResumeCheck, PreloadCheck,
  LoudnessCheck, LoadingMonitorCheck (11), VoicePreviewCheck (47),
  ModelButtonCheck and HudSwitchCheck (12).
- The first three-client private SVC network test launched a real
  dedicated server and graphical clients, but they did not join within
  the time limit. The second run (complete non-music assets, explicit
  client connection) passed actual end-to-end playback using 2.6.22 on
  a dedicated Fabric server and three graphical clients. Only the sender
  installed Unmute. Both proximity recipients decoded speech; the isolated
  group receiver decoded speech and the outsider received none. Unmuted,
  disabled, default-denied command, server moderation, allowlisted command
  and cancellation all passed. Server canceled 171 microphone packets.
  Local monitor recorded 951 frames; first audible PCM ~1 second (log clock).
- RC exact JAR with real Russian/English/Piper/Kokoro produced audible PCM
  through SVC 2.6.22 merge events (38/38; fixture client API).
- Real local OpenAL playback with no voice connection: 71 frames, monitor
  disabled rejected speech, globally disabled mod rejected speech.
- Actual dual-backend private server and two graphical clients: automatic
  selection of SVC and switching back to SVC produced decoded PCM. Prefix
  text did not reach server chat. Plasmo selected successfully but no
  received audio on this initial live test. Investigating before release.

## Distribution status

Modrinth project `unmute` is a private draft (version dhlfGtAB, beta RC.2).
Description, icon, license, required Fabric API and optional SVC/Plasmo,
tags and honest content disclosures saved. **Do not submit for review.**
CurseForge project 1925672 is created and its description, icon,
All Rights Reserved, GitHub source and default relations are saved.
RC.2 file 10787255 uploaded, Beta (26.1.2/Fabric/Client/Java 25); processing/moderation pending.

## Remaining

Optional recorder integration; actual Plasmo group add-on (group routing checked in fixtures); Windows/macOS physical-device test if available. Report headless fixtures
separately. Ports must not be listed until independently built and tested
against the appropriate Minecraft, Fabric and both voice-chat versions.

## RC.2 — real-server Plasmo microphone-state correction

Artifact SHA-256:
8a377525707d86cede3e23c0a45203554477270de8e92381eb427417e246836d

RC.1 real server received network packets but rejected them before PlayerSpeak
because Plasmo enforces the client's ordinary microphone mute on the server.
This is intentional upstream behavior, not a permission to bypass server
moderation. RC.2 requires the distinct **Disable input device** flag and
ordinary microphone mute off. The silent virtual device is used only while
these conditions permit speech. Actual client mute and server mute still block
speech. No server state is spoofed and no physical mic audio is sent by Unmute.
The settings screen documents this distinction.

- 65 checks × 10 actual Plasmo releases = 650 passed with the correction,
  including no synthetic speech when hardware input is enabled or ordinary
  microphone mute is on.
- Actual dedicated Fabric server (SVC 2.6.22 and PV 2.2.2 simultaneously)
  and two graphical Minecraft clients: SVC auto-selection, PV manual selection
  and real server UDP forwarding with audible decoded samples at the receiver.
  Only sender has Unmute. Private prefix text was not logged in chat.
  Disabled transport produced no PCM; returning to SVC produced only SVC PCM. All exclusive-network assertions passed.
- All eight built-in and two imported offline models: 75/75 actual-model Plasmo capture assertions. Actual RC.2 Fabric loads passed with neither, SVC only, PV only and both.
