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
| 26.4.1 | 0.170.1+26.4.1 | 2.6.28 | 2.2.2 | 28 PASS | 38 SVC / 65 PV fixture checks PASS; 38 SVC / 75 PV with all 10 actual models | PASS with QA-only upstream chat-thread workaround |
| 1.21.11 | 0.141.7+1.21.11 | 2.6.22 | 2.2.2 | 28 PASS | 38 SVC / 65 PV fixture checks PASS; 38 SVC / 75 PV with all 10 actual models | PASS (two graphical clients, exclusive decoded PCM) |
| 1.21.4 | 0.119.4+1.21.4 | 2.6.22 | 2.2.2 | 28 PASS | 38 SVC / 65 PV fixture checks PASS; 38 SVC / 75 PV with all 10 actual models | PASS (two graphical clients, exclusive decoded PCM) |

Release test environment: Linux, Java 25 (26.x) and Java 21 (1.21.11 and 1.21.4). Physical microphones and Windows/macOS have not been tested; SVC group isolation was validated on 26.1.2, Plasmo group endpoint checked in fixtures. Each version must have its own evidence recorded. The 26.1.1 client was compiled from source and all production class files are byte-for-byte identical to RC.2 on 26.1.2 (only the exact game version in fabric.mod.json differs).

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

### 26.4.1 port

- SHA256 50ab8e38a6b08f0f8ab67a9b9d8de32729a3ccd6497ba906e5f0edcffa0c405e
- Compiled against actual 26.4.1; production class files are byte-for-byte identical to the tested 26.4 port, only fabric.mod.json exact game version differs. Independent 28 startup checks, 38 + 65 fixture checks, 38 + 75 actual-model capture checks and actual two-client network QA passed; QA-only display-thread workaround is isolated from production.
- Seven UI screens, two key registrations, local preview active sound and file-drop passed on actual graphical Minecraft 26.4.1.
- [Modrinth private draft](https://modrinth.com/mod/unmute/version/j1C5z8S7), no review submission.
- [CurseForge beta](https://authors.curseforge.com/#/projects/1925672/files/10787803), upload confirmed.

All seven 26.x releases are recorded in both author dashboards. Both descriptions list these versions and the observed SVC/PV compatibility and caveats; both galleries contain three real 26.1.2 screenshots. Modrinth remains private and has never been submitted for review. CurseForge is pending moderator approval.


### 1.21.11 port (Java 21)

- SHA256 ce690495331d6880855796348dcdf76ddbadc675f871b2a1d4a16310ddb671d7
- The official client and dependency classes were remapped against official Mojang and Fabric mappings. Offline compilation against Java 21 was used when Gradle itself could not resolve remote Maven repositories. Port source patch and build tooling: [ports/legacy](../ports/legacy/README.md).
- 92 production classes, class-file major 65 (Java 21); no game, dependency or QA classes in the mod artifact.
- Four actual client configurations, 28 checks. Real Simple Voice Chat 2.6.22 and Plasmo Voice 2.2.2 capture hooks loaded; private-prefix cancellation before history passed.
- 38 SVC / 65 PV fixture checks; 38 SVC / 75 PV actual-model checks, all 8 builtin plus 2 custom models. Vosk's Java 21 dictionary page cache produced audible PCM on both routes (first frame ~14.4/15.6 s in the tested environment).
- Actual dedicated Fabric server and two graphical clients: SVC → PV → disabled → SVC, decoded PCM exclusively on selected route, prefix absent from server chat, PASS without QA workaround. Standalone SVC reported its own no-microphone warning on this input-less test computer; receiver remained connected and received audio.
- Seven actual in-game UI screenshots, two keybindings, preview active sound and custom file-drop PASS. Native OS selection and physical Windows/macOS devices remain unverified.
- [Modrinth private draft](https://modrinth.com/mod/unmute/version/fTkTK8LN), no review submission.
- [CurseForge beta](https://authors.curseforge.com/#/projects/1925672/files/10787957), upload confirmed, processing.
- Both author dashboards now have eight builds and the descriptions list the tested 1.21.11 / Java 21 combination. Modrinth stays private.


### 1.21.4 port (Java 21)

- SHA256 54118325fdacd79b919ffe4df8885305684b1f895ffa672bed95eaa2d12aa3dc
- Source backport and reproducible offline compile/remap workflow in [ports/legacy](../ports/legacy/README.md). Uses 1.21.4 ResourceLocation, RenderType, widget rendering, string keybinding category, and Fabric HUD rendering callback. Same 512 KiB bounded lexicon page cache and unchanged voice models as 1.21.11.
- 92 production classes, class-file major 65 (Java 21); no game, dependency or QA classes.
- Four actual client configurations, 28 checks. Real Simple Voice Chat 2.6.22 and Plasmo Voice 2.2.2 capture hooks loaded; private-prefix cancellation before history passed.
- 38 SVC / 65 PV fixture checks; 38 SVC / 75 PV actual-model checks, all 8 builtin plus 2 custom models. Vosk's first audible frame was ~15.9/13.7 s in the tested environment.
- Actual dedicated Fabric server and two graphical clients: SVC → PV → disabled → SVC, decoded PCM exclusively on selected route, prefix absent from server chat, PASS without QA workaround. Standalone voice mods reported no physical microphone on this test host, but the receiver successfully received both streams.
- Seven actual in-game UI screenshots, two keybindings, preview active sound and custom file-drop PASS. Native OS selection and Windows/macOS physical-device behavior are not tested.
- Additional offline no-voice-backend monitor check on **both 1.21.4 and 1.21.11**: 71 frames each through actual OpenAL, monitor-off request rejected and disabled synthesis rejected.
- [Modrinth private draft](https://modrinth.com/mod/unmute/version/hOinCvkq), no review submission.
- [CurseForge beta](https://authors.curseforge.com/#/projects/1925672/files/10788049), upload confirmed, processing.
- Both author dashboards now contain nine builds and describe exact supported game/Java versions. Modrinth stays private; CurseForge is pending moderator approval.
