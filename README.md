# JARVIS

A standalone Android voice assistant with a minimal, mature interface. The app is independent of ORACLE; a versioned integration can be added later without modifying the ORACLE repository.

## Current milestone (v0.10.0)

The v0.10.0 release adds a persistent Daily Briefings control: users can turn the optional 8 AM study briefing and 8 PM recall reminder on or off from Settings. Turning it off cancels both scheduled jobs; notification permission denial is reflected as OFF. Android may defer delivery according to battery and background-work policies. The v0.9.0 release adds a Classic JARVIS Voice setting, enabled by default: English speech prefers an installed British English Android voice with a measured pace and slightly lower pitch, while Hindi speech remains Hindi. The same profile is used in foreground and background voice replies. The exact film actor's voice is not cloned or bundled; the result depends on the TTS voices installed on the device. The v0.8.0 release adds offline spaced repetition to Quick Quiz. After revealing a card, say `got it` or `review again`: remembered cards are scheduled at increasing intervals (1, 3, 7, 14, 30 and 60 days), while cards needing practice return after 10 minutes. Review timing is stored in the local SQLite database, including migration of existing v0.7.0 databases. The v0.7.0 release adds an offline Quick Quiz/flashcard mode: say or type `quiz me`, optionally `quiz me on Biology`, then `show answer`, `got it`, `review again`, `next question`, or `end quiz`. It draws review cards from material already learned into the local knowledge database, and the same commands work in the explicitly enabled background voice service. Offline retrieval now ranks exact indexed terms and phrase matches more carefully and supports short scientific tokens such as pH and formula tokens containing digits. Research source links are now retained inside encrypted conversation history and remain available after restarting the app. The v0.6.1 release adds tap-to-interrupt speech from the voice reactor or STOP control, resumes background recognition after interruption, keeps automatic spoken replies to at most two sentences or 260 characters while preserving the full answer in chat, and uses short language-aware fallback replies when a request is not understood. The cloud and local model prompts explicitly require one brief clarification question for unclear or garbled requests, rather than a generic capability paragraph. The SAY control still reads the complete answer on demand. The v0.6.0 release adds searchable chat history and one-tap conversation export through Android's share sheet. The v0.5.0 release consolidates the Android assistant experience: native Compose chat UI, tap-to-speak recognition, optional user-started background speech through a visible microphone foreground-service notification, interruptible Android text-to-speech, encrypted local conversation and notes, offline knowledge indexing, study tools, and an authenticated HTTPS chat-backend adapter. The offline command set now adds square, cube, square root, arbitrary powers, absolute value, reciprocal, even/odd checks, multiplication tables, and factor listing, alongside the existing calculator, conversions, date, text, percentage, finance, and number-theory tools. Background voice adds help, battery status, repeat/recall, identity, language switching, and Quick Notes commands. The RESEARCH shortcut now researches the text entered in the composer, or uses a default AI developments topic when the composer is empty. Language preferences include AUTO, HINDI, ENGLISH, and HINGLISH; conversation styles include NORMAL, FRIENDLY, PRO, TUTOR, and RESEARCH. The backend receives these preferences and is instructed to match the user's language and style. Version 0.3.8 also fixes automatic Hindi-script selection for spoken replies. The chat screen supports multi-line messages, local conversation history, optional web search, automatic voice replies, and locally remembered preferences. BACKEND settings accept a trusted HTTPS server URL and access token; the token is encrypted with Android Keystore.

**A live AI backend is not deployed yet.** A Node.js backend foundation is included under `server/`, with `/health`, authenticated `/health/auth`, and authenticated `/chat` endpoints, input validation, bounded request sizes, basic per-process rate limiting, cloud-first AI provider routing, optional Ollama local fallback, and cloud Responses API web search. Configure provider credentials as server-side secrets only. See [server setup](server/README.md). The app requires HTTPS for its backend connection.

**Wake-word detection is not implemented.** Background listening is an optional, manually started foreground service that repeatedly invokes Android's installed speech-recognition provider and can be stopped from its persistent notification. It is not a local wake-word engine; recognition may require network access depending on the provider and downloaded language packs. The app does not secretly record or save raw audio.

## Stack

- Kotlin, Jetpack Compose, Material 3
- min SDK 26; compile/target SDK 35
- JDK 17; Gradle 8.9
- GitHub Actions debug build

## Backend contract

Configure the backend in the app using BACKEND at the bottom of the home screen. Use **Test connection** to verify the HTTPS endpoint, access token, and server-side AI-provider configuration before saving. The base URL must use HTTPS and the access token must match `JARVIS_CLIENT_TOKEN` on the server. The older Gradle property remains available as a default URL:

```bash
gradle -PJARVIS_API_BASE_URL=https://your-trusted-server.example :app:assembleDebug
```

The app sends an authenticated JSON POST to `{serverBaseUrl}/chat` with `Authorization: Bearer <client-token>`:

```json
{"message":"Hello JARVIS","messages":[{"role":"user","content":"Hello JARVIS"}],"webSearch":false}
```

When Web Search is enabled, the app adds `"webSearch": true` to the request. The backend must explicitly implement web retrieval and return a grounded answer with source links; the switch alone does not perform searches. When disabled, the field is `false`.

The server should return:

```json
{"reply":"Hello. How can I help?"}
```

Use HTTPS. The backend authenticates requests, validates input, applies a basic per-process rate limit, and holds model-provider API keys. The included rate limiter is not a replacement for an edge/shared rate limiter in a multi-instance public deployment. Do not put provider keys in the app, source code, Gradle properties, or APK.

## Build

Open in Android Studio with JDK 17 and Android SDK 35, or run:

```bash
gradle :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Privacy and architecture

The app now exposes a privacy disclosure in the chat screen. Conversation history, Quick Notes, and the backend access token are stored in app-private SharedPreferences as AES-GCM encrypted data. The AES-256 key is generated and held by Android Keystore and is not stored in preferences or source control. Existing plain conversation history and Quick Notes are migrated to encrypted storage on first load. The backend URL is stored locally as non-secret configuration. If encrypted history cannot be opened, JARVIS preserves the stored data rather than silently deleting it. When a backend is configured, the latest user message plus up to 20 recent messages are sent to that HTTPS endpoint. Clearing history deletes the local copy only; it cannot erase data already transmitted to a server. Connect only a backend you trust.

Tap-to-speak voice input starts after the user taps MIC and grants Android microphone permission. Optional background listening is explicitly enabled in Controls and keeps a visible foreground-service notification with a Stop action. Speech output can be user-triggered with SAY or enabled for automatic replies using VOICE ON/OFF. It uses Android's installed text-to-speech engine; the preference is stored locally. Future wake-word operation must use a visible foreground service and respect Android background-start restrictions.

## Roadmap

1. Buildable Android foundation and CI.
2. Voice input/output and conversation state.
3. Hybrid cloud/local AI provider routing is implemented in the backend; deployment and live provider configuration remain user setup steps.
4. On-device wake word and foreground service.
5. Local memory, approved actions, and optional ORACLE bridge.


## JARVIS Core Brain

JARVIS now has a provider-independent Core Brain module in `server/src/brain.mjs`. It classifies incoming requests into conversation, research, explanation, planning, or device-action intent and creates a response/execution plan before a cloud or local model is called. The plan carries context-use rules, honest capability reporting, privacy constraints, and confirmation requirements for consequential device actions. This is JARVIS-owned orchestration logic; it is not a claim that the app contains a human-level model or that device actions are already connected.

The Core Brain is designed to grow through versioned skills and memory services. Cloud models and Ollama are optional language engines behind it. If no provider is configured, the app still needs a connected backend and model to generate open-ended natural-language answers; the intent planner itself is not a substitute for a language model.


## Browser preview

A browser-based JARVIS interface is available in `web/`. GitHub Actions deploys it to GitHub Pages whenever files under `web/` change on `main`. Enable **Settings → Pages → Build and deployment → Source: GitHub Actions** once in the repository to publish it. The expected project URL is `https://roshangond7107-jpg.github.io/JARVIS/`.

The web client requires a separately deployed HTTPS JARVIS backend. It does not contain provider API keys. Enter the backend base URL and JARVIS client token in the Connection dialog; these are kept in the current browser tab only. Browser origins are restricted by `JARVIS_ALLOWED_ORIGINS`, a comma-separated server environment variable. By default the backend permits the JARVIS GitHub Pages origin. Set the variable explicitly if you use a different web host.


## Offline phone features

The Android app includes deterministic on-device commands for time/date, arithmetic and scientific expressions, square/cube/root/power operations, factors and multiplication tables, even/odd checks, supported unit conversions, random numbers/dice/coin tosses, text transforms and checks, UUID generation, date calculations, percentages, interest, discounts and tips. A NEET scientific calculator is integrated into the home screen with DEG/RAD trig, powers, factorial, logarithms, constants, and a Physics/Chemistry/Biology formula reference. These tools do not need the AI backend. Open-ended AI chat still requires a configured backend and model.

The Android CI workflow runs JVM unit tests for offline commands before assembling the debug APK. Background speech recognition availability and behaviour still require testing on a physical device; GitHub Actions cannot verify the phone microphone, recognition provider, or Android OEM background restrictions.



## Offline NEET learning foundation

The Android app now contains a deterministic 20-pass offline content-analysis pipeline in `OfflineLearningEngine.kt` and a persistent SQLite knowledge store in `OfflineKnowledgeStore.kt`. `OfflineLearningCoordinator.kt` connects the two: supplied chapter text is processed locally, stored on-device, and made searchable later without network access. Reprocessing the same source replaces its previous index rather than duplicating it.

The 20 passes normalize and segment text, identify vocabulary and likely headings, extract definition-style statements and formula-like lines, create source-grounded review prompts, build searchable chunks and term indexes, validate chapter metadata, and report basic quality warnings.

**Important scope:** these passes are deterministic information processing, not 20 rounds of neural-network training. They do not independently discover facts, guarantee NCERT accuracy, or create a complete NCERT library. The phone must already contain the chapter text (for example, as app-bundled permitted learning content or content explicitly imported by the user). A full offline NEET library, dedicated NEET interface, and on-device generative language model are separate future milestones. No internet is used by the learning engine or local knowledge store.
