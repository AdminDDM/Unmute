# Alpha.4 — voice profiles and pronunciation boundaries

## Changes
- The pack screen names Masha and Dima in both locales. Minecraft 26.1.2's KeyMapping.Category uses the singular translation prefix `key.category`, which is now correct. Fabric metadata credits rolano and links the source repository.
- Masha and Dima each remember speed, volume, pitch, variation, automatic stress and number normalization. New Masha settings are speed .80, pitch +2 st, volume .90 and variation .30. Dima defaults to speed .82, pitch −1 st, volume .90, variation .20, automatic stress off, normalize numbers on. The former active voice receives its existing values on migration. Global monitor remains off by default, as previously specified.
- The previous prefix ending in a consonant could contaminate vowel-starting words. The new anchor ends in a vowel. When a word ends in a consonant, the model synthesizes continuation but only the target and its punctuation/pause are selected using the duration tensor. Short chains receive comma-like prosodic separation and standalone monosyllable stress marks when automatic stress is on. The audio uses raised-cosine fades and 300 ms/250 ms guards.
- Neither the model weights nor the public v1 ZIP changes. No download is needed for existing users.

## Reproducible tests
Actual production synthesis in Java 25 with the pinned installed model, on 50 inputs for each voice, including the user examples, repeated syllables and ordinary short/medium messages. Compared alpha.3 vs alpha.4 using the same profile settings: Masha .80 speed, +2 pitch, .30 variation, .90 volume; Dima 1.0 speed, 0 pitch, .667 variation, .90 volume. Both use neutral style, auto stress and number normalization.

| Local Vosk Small Russian 0.22 | Alpha.3 | Alpha.4 |
|---|---:|---:|
| Unrestricted exact utterance | 45/100 | 75/100 |
| Constrained test vocabulary | 72/100 | 89/100 |

Both voices transcribed “ну бо”, “дурак”, “ты дурак”, “оля привет” correctly in the unrestricted recognizer in the observed alpha.4 run. The whole eight-syllable chain and “ми мя му” were recognized exactly by the constrained vocabulary; unrestricted recognition still has difficulty with these unusual utterances. “бубух” is not in the ASR model vocabulary; the constrained result was “бу бух” for both voices, but human listening is necessary. For “оля” alone, Masha was transcribed as “валяй” in unrestricted recognition and “оля” in constrained recognition; “привет оля” was still transcribed as “привет воля”. These are remaining limitations, not a claim of perfect speech.

A second Dima profile (.90 speed, .30 variation) produced 35/50 unrestricted and 45/50 constrained, versus 38/50 and 43/50 with the original neutral profile. Neither is clearly superior. The user then supplied a preferred Dima profile (.82 speed, −1 pitch, .20 variation, stress off); its own 50-input run produced 27/50 unrestricted and 40/50 constrained. This subjective preference is the default, with the original options still available independently. “дурак” and “ты дурак” remained correct, but standalone syllables and vowel-initial names were less reliable with stress off. Audio naturally varies slightly across model runs. [User profile raw results](results/alpha4-dima-user-default.json).

The shared RUAccent text pipeline produced explicit stress marks for common difficult words (e.g. звон+ит, т+орты, катал+ог, догов+ор) and contextual homographs. This checks text preparation, not acoustic stress. Dima may still ignore the mark; fixing all stress errors would require a better model or training. Users can optionally type an explicit + before the stressed vowel (e.g. звон+ит) to bypass automatic word stress selection. [Pronunciation raw output](results/alpha4-asr.json), [Dima tuning](results/alpha4-dima-tuning.json), [Stress text probe](results/alpha4-stress.txt).

All 100 PCM utterances had exact 300/250 ms silent guards and zero-valued waveform boundaries, with no silent output. Settings tests covered independent switching, restart persistence, legacy migration and global monitor default. No actual user speech or messages were uploaded to ASR services.

## Game checks

- Three real Minecraft/SVC clients (only sender installed Unmute) passed proximity, group isolation, microphone mute/unmute, default command silence, disabled voice silence, server moderation, allow-listed command and interruption checks. Both receiving clients decoded the speech, and sender-local OpenAL completed 949 frame-equivalents. 186 packets canceled by moderation. This run used the same class files and language resources as the delivered JAR; only the Fabric author/contact metadata and Settings default profile values were subsequently updated.
- Exact final JAR then launched in the real Minecraft client. Fabric metadata readback: rolano and GitHub source link; language package screen printed exactly “Russian voices · Masha, Dima”; registered key category resolved to “Unmute”; real keybind screen opened; actual voice button switched Masha and Dima with independent pitch/speed. OpenAL played the production preview (185 frame-equivalents).
- Final artifact 80,137 bytes, SHA-256 `f42696d0833a6f5bedb13be194d605bda1df11ba1b86074dfadb025535c212d2`. Both archives were compared: the only differences from the network-tested build are `fabric.mod.json` and `Settings.class` (Dima default profile); all synthesis/PCM/network classes are byte-identical. Final CRC passes. Test-only harness excluded.
- Offline Linux test accounts, null physical audio device. Actual Windows speaker quality and acoustic stress accuracy require listening; the tests do not guarantee that the model pronounces all possible text accurately.
