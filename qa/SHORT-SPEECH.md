# Short speech and pitch QA (alpha.3)

The user-facing short phrase fix uses Dialogs-RU v1 unchanged. The model was trained on conversation, so isolated phonemes and single words are difficult. A temporary verified derivative exposes the existing duration tensor; for up to two words we synthesize with context, then cut only the user's target token interval using the duration path. The context itself is not transmitted. The original model and its license are unchanged, and there is no new download. A standalone stress mark and reduced short-phrase variation improve stability.

## Reproduced pronunciation issue

Local Vosk Small Russian 0.22, unrestricted vocabulary, compared the actual alpha.2 Java output with the final alpha.3 synthesis/PCM code on the same 16 neutral utterances for each of the two selectable voices, Masha and Dima (32 total). No chat was uploaded to any service.

| Test | Alpha.2 exact ASR | Alpha.3 exact ASR |
|---|---:|---:|
| 10 meaningful short messages per voice | 9/20 | 20/20 |
| Six stand-alone syllables and vowel sounds per voice | 1/12 | 7/12 |
| Total | 10/32 | 27/32 |

Supplementary constrained-vocabulary recognition yielded 16/32 vs 29/32. ASR is a rough objective comparison, not a human listening score; isolated sounds are especially difficult for a speech recognizer. The model still has naturalness limitations. [Raw test results](results/alpha3-short-asr.json). Single-letter/two-letter phrases are slightly lengthened to improve pronunciation.

## Pitch and sound path

- A zero-semitone shift preserves the input exactly. Sine tests at ±3 and ±6 semitones matched the expected frequency within 3.5%, with identical output sample counts. Six real voice/pitch combinations preserved phrase duration; measured median pitch moved in the expected direction.
- The model outputs 22.05 kHz. A windowed-sinc converter produces 48 kHz mono PCM; sample boundaries have short fades and 300 ms/180 ms silent guards.
- Local monitor now submits the entire phrase from a static OpenAL source, with cancellable Java Sound fallback. It no longer uses independent tiny buffers and network frame arrival. Actual speakers/devices on Windows or macOS still require user verification.
- Existing configurations with an emotion value migrate to the neutral preset and a zero pitch default, unless a pitch value is already saved. A former Sveta selection maps to Masha; voice cycling selects only Masha (0) and Dima (2).

## Reproduction

The test-only sources in `qa/short` are never shipped. The installed voicepack is the pinned Dialogs-RU v1, and ONNX Runtime Java is 1.20.0. ASR tests use Python 3.12, numpy 1.26.4, scipy 1.14.1, onnxruntime 1.20.1, Vosk 0.3.45 and the [official Vosk small Russian model](https://alphacephei.com/vosk/models). The alignment comparison uses ONNX 1.17.0. The earlier alpha.2 JAR may be reproduced from commit 2c49fe6932f6b7a084f932b1036d6e2fb324622a. The empirical raw and restricted transcription scores are not claims of perfect speech.


## Additional syllable test

An additional 24 utterances per active voice (48 in total), including «бо», «ми», «мя», «му», «не», «ня», «да», «до», other isolated syllables and meaningful phrases, generated nonempty audio with verified boundary silence. With a constrained test vocabulary, 7/8 of the specifically requested syllables were recognized on each voice; «ня» was interpreted as «не». Unconstrained recognizers often choose a different real word for isolated sounds, so these checks do not substitute for listening. An experiment using lexical context improved the constrained recognition of «ня», but was not shipped because the unrestricted recognizer still interpreted it as «не» and the generic context method avoids ad hoc substitutions. [Results](results/alpha3-extra-syllables.json).

## Real Minecraft tests (exact final artifact)

- Three actual clients and a dedicated Simple Voice Chat server. The sender started with Masha at +3 semitones, migrated from an old Sveta/emotion configuration, then switched to Dima at −3. Receivers installed only SVC and a test harness. Both receivers decoded «да», «нет» and «как дела» and an independent recognizer identified all three correctly in both receivers' real decoded PCM. Group isolation, mute/disable, server moderation, allow-listed commands and immediate interruption passed. Sender monitor completed 659 20-ms-equivalent frames through the static OpenAL source.
- Offline singleplayer with the exact final JAR and no SVC: the Russian settings screen rendered the pitch slider and no emotion selection. The real voice button cycled Masha → Dima → Masha from a former Sveta configuration. Hear-yourself off did not instantiate the engine; on played the synthesized chat message: 199 frame-equivalents through OpenAL and a clean exit. [Screenshot](../docs/screenshots/settings-ru-alpha3.png).
- Final artifact: **77,832 bytes**, SHA-256 `b05d988c765380dd8a93f4fc20852bbe61d54a896c611fc567c5061d9e4f9a90`. [Logs](results/alpha3-summary.txt). No public Modrinth release yet.

