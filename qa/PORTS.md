# Fabric release-candidate compatibility ports

Baseline: RC.2 (26.1.2) with the Plasmo input-device correction; see [RELEASE-QA.md](RELEASE-QA.md). Ports compile the production sources against each official Mojang client and the Fabric/API/voice-chat builds advertised for the target. A matching game/Fabric startup is not by itself proof of audio delivery.

| Minecraft | Fabric API | Simple Voice Chat | Plasmo Voice | Four actual client configurations | Functional checks | Live dual server |
|---|---|---|---|---|---|---|
| 26.1.2 | 0.155.5+26.1.2 | 2.6.15–2.6.28 | 2.1.9–2.2.2 (see QA exclusions) | 28 | 532 SVC / 650 PV; all 10 actual models | PASS (2.6.22 / 2.2.2) |
| 26.1.1 | 0.155.5+26.1.2 | 2.6.22 | 2.2.2 | 28 PASS | 38 SVC / 65 PV fixture checks PASS; 38 SVC / 75 PV with all 10 actual models | PASS (two graphical clients, exclusive decoded PCM) |
| 26.1 | 0.155.5+26.1.2 | 2.6.22 | 2.2.2 | 28 PASS | 38 SVC / 65 PV fixture checks PASS; 38 SVC / 75 PV with all 10 actual models | PASS (two graphical clients, exclusive decoded PCM) |
| 26.2 | 0.161.2+26.2 | 2.6.22 | 2.2.2 | 28 PASS | 38 SVC / 65 PV fixture checks PASS; 38 SVC / 75 PV with all 10 actual models | PASS (two graphical clients, exclusive decoded PCM) |
| 26.3 | 0.170.0+26.3 | 2.6.28 | 2.2.2 | 28 PASS | 38 SVC / 65 PV fixture checks PASS; 38 SVC / 75 PV with all 10 actual models | PASS (two graphical clients, exclusive decoded PCM) |
| 26.4 | 0.170.1+26.4.1 | 2.6.28 | 2.2.2 | 28 PASS | 38 SVC / 65 PV fixture checks PASS; 38 SVC / 75 PV with all 10 actual models | PASS with QA-only upstream chat-thread workaround |

Release test environment: Linux, Java 25. Physical microphones and Windows/macOS have not been tested; SVC group isolation was validated on 26.1.2, Plasmo group endpoint checked in fixtures. Each version must have its own evidence recorded. The 26.1.1 client was compiled from source and all production class files are byte-for-byte identical to RC.2 on 26.1.2 (only the exact game version in fabric.mod.json differs).

### 26.1.1 release files

- SHA256 d5dd025249237fea3991c54795b5f61813589165a1db818d0adc5411f005e391
- [Modrinth private draft](https://modrinth.com/mod/unmute/version/1iX2RzlT), **not submitted for review**
- [CurseForge beta](https://authors.curseforge.com/#/projects/1925672/files/10787321), uploaded awaiting processing/review
- Actual all-model checks on both capture routes passed (10 models each); test fixture used freshly imported custom voices. Live two-client test confirmed both routes and no cross-transport duplication.

### 26.1 release files

- SHA256 61d70d7d0a5d16fc0a88efbab14395d196473305fd961074e6d451496b80da96
- [Modrinth private draft](https://modrinth.com/mod/unmute/version/IVbCdqNd) — no review submission.
- [CurseForge beta](https://authors.curseforge.com/#/projects/1925672/files/10787363), upload confirmed.
- All ten actual models passed both client capture checks. Actual Minecraft server and two graphical clients passed SVC → PV → disabled → SVC with exclusive decoded PCM.

### 26.1.2 UI check

Actual graphical Minecraft client opened the Unmute settings, language/model selection, transport and prefix screens at 1000×700 (GUI scale 2). All five screens rendered; the three useful screenshots were inspected and added to the draft Modrinth gallery. No simulated mockup.

### 26.2 port

- SHA256 972f038782f702600a5467fedd65c08cad5c29b77b24d03ca5690bf7a1b4f194
- Minecraft 26.2 split screen handling from Minecraft into Gui, and overlay messages into Gui.hud. The port script detects the new API against the actual game jar and recompiles the source and network harness.
- All ten actual models passed both capture routes. Live real server plus two graphical clients passed SVC → PV → disabled → SVC with exclusive PCM and the private prefix never in server chat. All five in-game screens opened and screenshots rendered.
- [Modrinth private draft](https://modrinth.com/mod/unmute/version/dc9v7MoG), no review submission.
- [CurseForge beta](https://authors.curseforge.com/#/projects/1925672/files/10787532), processing/review pending.

### 26.3 port

- SHA256 b7fd657de07762d124e0342685aed7d922e9ad2d81405aea61313ef6e38d416a
- SDL replaces GLFW/TinyFileDialogs: changed key mapping constructor and implemented asynchronous SDL custom-model picker. Actual key mappings, seven game screens, custom file-drop fields, UTF-8 native callback selection/cancel/error fixtures passed. Actual OS-native picker selection remains unverified (headless QA); typed/drag-drop import and real custom-model inference passed.
- Initial graphical test failed on the QA dummy Xorg display (GLX visual missing); SDL EGL software rendering resolved it. Two actual graphical clients then passed live SVC 2.6.28 / PV 2.2.2 switching with exclusive PCM and the private prefix never in server chat. All ten actual models passed both client capture checks.
- [Modrinth private draft](https://modrinth.com/mod/unmute/version/i7FG9eIk), no review submission.
- [CurseForge beta](https://authors.curseforge.com/#/projects/1925672/files/10787630), upload confirmed.

### 26.4 port

- SHA256 149d6e75f9200dd7e798a218a422e085c45c15ea4707d4ceddd4146f8b5bd6db
- Updated GUI extraction, widget tint pipeline, HUD callback, and local preview SoundEvent holder API. All seven screens, both key registrations, local preview (active sound), custom path drop, and all ten real models passed.
- Important upstream limitation: on a Linux receiver without a physical microphone, standalone Simple Voice Chat 2.6.28+26.4.1 crashes while rendering its own microphone error on a worker thread. For the repeat network QA, a **test-only** mixin schedules only that warning on the Minecraft thread. The production Unmute JAR contains no QA code and the mixin does not touch voice capture, packets, decode, permissions or playback. The repeat with real graphical clients and dedicated server passed both routes, exclusivity, disabled and prefix privacy. Actual Windows/macOS or OS file-picker selection remains unverified.
- [Modrinth private draft](https://modrinth.com/mod/unmute/version/hEp96hPu), no review submission.
- [CurseForge beta](https://authors.curseforge.com/#/projects/1925672/files/10787757), upload confirmed.
