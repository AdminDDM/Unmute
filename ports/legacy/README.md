# Minecraft 1.21.11 Fabric backport

The primary 26.x source is unchanged. This port uses a separate patch and an offline build because Gradle Loom could not reach its Maven repository in the QA environment. The build uses official Mojang client mappings and Fabric intermediary mappings with Fabric Tiny Remapper. No Minecraft assets or dependency classes are included in the distributable mod.

- Minecraft 1.21.11, production intermediary namespace, Java 21 class file target.
- Fabric Loader 0.20.1, Fabric API 0.141.7+1.21.11 (Modrinth aBAd8A8F).
- Simple Voice Chat 2.6.22 (CN53keBo), Plasmo Voice 2.2.2 (SpqtU2hJ), Mod Menu 17.0.1 (cLkYaVuL).
- Intermediary: official Maven `net.fabricmc:intermediary:1.21.11:v2`, SHA-1 `016a84fabebbbfaf4950abe072f6d3653090430a`.
- Tiny Remapper: official Maven `net.fabricmc:tiny-remapper:0.15.0:fat`, SHA-1 `062bd5cfe4874458b89b2fb5d7ccd09cce34df6e`.
- Place the Minecraft client JAR, Mojang client mappings, official libraries from the version manifest in `game/client.jar`, `game/client_mappings.txt`, `game/libraries/` within the staging folder. Verify against the version manifest; fetch voice and API dependency JARs into `mods/` and verify their Modrinth SHA-512. The remapper and intermediary JAR are in the staging root.
- Set up the existing repository loader dependencies and ONNX Runtime. Execute `ports/legacy/build-1.21.11.sh <fresh-staging-folder>` using a JDK 25; generated classes use `--release 21`. Execute the game with Java 21. Only the final `unmute-0.1.0-rc.2-mc1.21.11.jar` is distributable.
- The Vosk dictionary uses a bounded 512 KiB page cache with a closeable FileChannel to avoid Java 22+ foreign-memory APIs; no model weights, voice quality settings or inference algorithms were changed.
- The patch uses the 1.21.11 intermediary ChatScreen method name for private voice-only interception, preserving cancellation before chat history.

## Minecraft 1.21.4

Use the same staging procedure with `build-1.21.4.sh` and 1.21.4 Mojang client, mappings and libraries. Minecraft's old GUI API requires ResourceLocation, RenderType, the original widget render method, string keybinding categories and Fabric HudRenderCallback. Runtime classpaths must contain Fabric Loader's ASM version instead of the older game-provided ASM JAR (avoid duplicate class definitions).

- Fabric Loader 0.20.1, Fabric API 0.119.4+1.21.4 (p96k10UR).
- Simple Voice Chat 2.6.22 (8kxVjTds), Plasmo Voice 2.2.2 (eHOjFQpd), Mod Menu 13.0.4 (qEKKsTqd).
- Official intermediary Maven `net.fabricmc:intermediary:1.21.4:v2`, SHA-1 `644745e4e54d7277cb9e89319d4c5a041ba1acf8`.
- The same Tiny Remapper 0.15.0 and Java 21 dictionary cache are used; only the final mod JAR is distributed.
