# Fabric release-candidate compatibility ports

Baseline: RC.2 (26.1.2) with the Plasmo input-device correction; see [RELEASE-QA.md](RELEASE-QA.md). Ports compile the production sources against each official Mojang client and the Fabric/API/voice-chat builds advertised for the target. A matching game/Fabric startup is not by itself proof of audio delivery.

| Minecraft | Fabric API | Simple Voice Chat | Plasmo Voice | Four actual client configurations | Functional checks | Live dual server |
|---|---|---|---|---|---|---|
| 26.1.2 | 0.155.5+26.1.2 | 2.6.15–2.6.28 | 2.1.9–2.2.2 (see QA exclusions) | 28 | 532 SVC / 650 PV; all 10 actual models | PASS (2.6.22 / 2.2.2) |
| 26.1.1 | 0.155.5+26.1.2 | 2.6.22 | 2.2.2 | 28 PASS | 38 SVC / 65 PV fixture checks PASS; 38 SVC / 75 PV with all 10 actual models | PASS (two graphical clients, exclusive decoded PCM) |

Release test environment: Linux, Java 25. Physical microphones and Windows/macOS have not been tested; SVC group isolation was validated on 26.1.2, Plasmo group endpoint checked in fixtures. Each version must have its own evidence recorded. The 26.1.1 client was compiled from source and all production class files are byte-for-byte identical to RC.2 on 26.1.2 (only the exact game version in fabric.mod.json differs).

### 26.1.1 release files

- SHA256 d5dd025249237fea3991c54795b5f61813589165a1db818d0adc5411f005e391
- [Modrinth private draft](https://modrinth.com/mod/unmute/version/1iX2RzlT), **not submitted for review**
- [CurseForge beta](https://authors.curseforge.com/#/projects/1925672/files/10787321), uploaded awaiting processing/review
- Actual all-model checks on both capture routes passed (10 models each); test fixture used freshly imported custom voices. Live two-client test confirmed both routes and no cross-transport duplication.
