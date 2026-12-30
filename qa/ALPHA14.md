# Alpha.14 — model selector and compact layout
- User confirmed alpha.13 Windows GUI opens, Piper Irina imports and its actual voice preview speaks. Built-in preview silence was caused by the user's disabled game sounds, not a confirmed mod defect.
- Only the full-width Model selector uses a red-tinted vanilla nine-sliced sprite. The normal sprite's measured median RGB is (111,62,62); hover (117,75,75). The text uses the original widget renderer; mouse/keyboard activation and narration are unchanged.
- Piper: Pitch/Speed, Volume/Variation, Queue/Normalize; Kokoro: Pitch/Speed, Volume/Queue, full-width Normalize. Both retain Enabled/Monitor, Commands/Preview and Done. No hidden control leaves a half-empty row. Built-in settings retain their existing placement and capabilities.
- Compiled the two changed Java classes with Java 25 against Minecraft 26.1.2 and Fabric Loader. ModelButtonCheck validates the normal, highlighted, disabled and alpha tint states. Actual source sprite colors were evaluated. Remaining classes and voice assets were carried forward byte-for-byte from verified alpha.13.
- Full graphical Minecraft rendering was not tested on the cloud display. Ask the tester to inspect the model button color and compact grid with a custom Piper and Kokoro voice.


## English voice integration

- 6 built-in English selections, separate Piper downloads and a shared four-voice Chatterbox pack. Existing Russian packs are unchanged. Chatterbox uses isolated ONNX Runtime 1.27.0; the Russian loader retains 1.20.0.
- Real local Java inference of all four Balanced voices (3 test utterances each): 1.135–2.036 s warmed synthesis. Initial session creation 2.59–3.57 s plus validation/warmup. No Python required on the player's device.
- EnglishPackCheck: 30/30 checks. Exercised the verified installer using exact pinned local assets, audible Fast synthesis, shared installation/deletion, separate Fast deletion, long-message chunking, queue cancellation and the actual SpeechController 960-sample network-frame entry point. Warm long chat first audible frame 2.463 s on this CPU. 339 network frames delivered during the test interval. This is not a universal latency guarantee or a test of transmission to a second Minecraft client.
- VoicePreviewCheck: 47/47 checks using the Minecraft 26.1.2 Vorbis decoder and recorded local SoundManager calls; all eight assets are valid 48 kHz mono Ogg files. Preview does not require the model. The real graphical Minecraft UI and Windows native runtime were not exercised in this cloud run.
- Precomputed conditioning generated offline with the pinned speech encoder from VCTK enhanced recordings, 3.96 MB total in the JAR. Shared downloaded Chatterbox graphs/tokenizer/runtime total about 439 MB; no speech encoder download and no duplicate model.
- User-chosen voices: #1 LJSpeech, #2 Joe, #16 George (p315), #17 Michael (p360), #19 (p229) and #22 (p236). English preview text: "Hello, dear player! Thank you for downloading this mod."

- HUD switch regression: 12 assertions, repeated 20 times with delayed mock engine loads. Latest requested model is shown immediately; rapid switches skip stale queued loads, and leaving the world hides the notice. Native synthesis and GUI rendering remain separate tests.
