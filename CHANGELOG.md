# JARVIS 0.10.0

## Daily briefing controls
- Added a persistent Daily Briefings setting in Controls.
- Users can enable or disable the scheduled 8 AM study briefing and 8 PM recall reminder.
- Turning the setting off cancels both scheduled WorkManager jobs; turning it on schedules them again.
- Notification permission denial now turns the setting off instead of leaving a misleading enabled state.
- Briefings remain local and use the bundled rotating facts/prompts; Android may defer delivery due to battery and background-work policies.

## Release metadata
- Android versionName: 0.10.0
- Android versionCode: 23

# JARVIS 0.9.0

## Classic JARVIS voice profile
- Added a selectable Classic JARVIS Voice setting, enabled by default.
- English speech prefers an installed British English Android TTS voice, with a measured pace and slightly lower pitch.
- Hindi speech continues to use Hindi; Hinglish selects the voice locale according to the spoken script.
- The profile is applied in both foreground and explicitly enabled background voice replies.
- Uses the device's installed Android TTS voices. It does not bundle, clone, or reproduce the Iron Man film actor's voice; voice availability and sound quality depend on the device's speech engine.
- Added locale-selection unit tests.

## Release metadata
- Android versionName: 0.9.0
- Android versionCode: 22

# JARVIS 0.8.0

## Offline spaced repetition
- Added persistent review scheduling for locally generated flashcards.
- After revealing an answer, users can say or type `got it` or `review again`.
- Remembered cards use increasing intervals: 1, 3, 7, 14, 30 and 60 days.
- Cards marked for more practice become due again after 10 minutes.
- Review count, correct count, last-reviewed time and due time are stored in SQLite.
- Existing v0.7.0 knowledge databases migrate additively to schema version 2; existing sources and cards are preserved.
- Foreground and explicitly enabled background voice support the feedback commands.

## Tests
- Added unit tests for interval progression, short retry scheduling and defensive handling of invalid review counts.

## Release metadata
- Android versionName: 0.8.0
- Android versionCode: 21

# JARVIS 0.7.0

## Offline study mode
- Added an on-device Quick Quiz/flashcard flow backed by review cards generated from already imported or bundled learning material.
- Commands: `quiz me`, `quiz me on Biology`, `show answer`, `next question`, and `end quiz`.
- Added the same study commands to the explicitly enabled background voice service and its spoken help.
- Added a Tools Hub shortcut for Offline Quick Quiz.

## Knowledge retrieval
- Search now matches exact indexed terms instead of accidental substrings.
- Added phrase and metadata relevance bonuses with deterministic result ordering.
- Preserved short scientific terms such as pH and alphanumeric formula tokens such as H2O.

## Conversation memory
- Encrypted chat history now retains validated HTTPS research citations.
- Existing encrypted and legacy chat records without a sources field continue to load.

## Release metadata
- Android versionName: 0.7.0
- Android versionCode: 20

## Scope note
- Quiz cards are generated from material already present in the local knowledge store. They are source-grounded prompts, not a guarantee of exam-quality questions or a complete NEET question bank.
- The random card selector uses the local SQLite database; no network is required.

## Existing capabilities retained
- Hindi, English and Hinglish modes; foreground and explicitly enabled background voice.
- Touch-to-interrupt speech and concise automatic voice replies.
- Encrypted local conversation history, Quick Notes and backend token storage.
- Offline knowledge ingestion/search, imported-PDF learning foundation and study calculator.
- Offline command tools, optional HTTPS backend, web-search preference, research flow, notifications and crimson/black interface.

## Known limitations
- No local wake-word engine or embedded generative LLM is included.
- Open-ended remote AI and real web search require a separately configured backend.
- Speech recognition, repeated provider chimes, background survival and TTS language quality need physical-device testing; CI cannot certify them.
- Bundled offline NEET material is a starter set, not a complete NCERT library.

# JARVIS 0.6.1

## Voice conversation fixes
- Added immediate tap-to-interrupt from the top voice reactor and the STOP control.
- Interruption stops TTS and resumes the explicitly enabled background recognition session.
- Background voice broadcasts speaking state so the reactor visibly reflects speech and becomes an interrupt control.
- Automatic spoken replies are limited to two sentences and 260 characters; the complete response remains in chat.
- SAY remains an explicit full-answer read-out.
- Unknown requests now receive one short, language-aware clarification instead of a long capability paragraph.
- Cloud and local AI prompts now require one brief clarification question (ideally under 15 words) for unclear or garbled requests.
- AI connection and offline-library misses use concise status messages.
- Added unit tests for concise speech and English, Hindi and Hinglish fallback replies.

## Release metadata
- Android versionName: 0.6.1
- Android versionCode: 19

## Scope note
- Interruption is touch-controlled. The microphone intentionally pauses during TTS to avoid the recognizer hearing JARVIS's own speaker output; hands-free voice barge-in is not claimed.

## Existing capabilities retained
- Hindi, English and Hinglish modes; text and voice chat.
- Encrypted local conversation history, Quick Notes and backend token storage.
- Offline knowledge ingestion/search, imported-PDF learning foundation and study calculator.
- Offline command tools, optional HTTPS backend, web-search preference, research flow, notifications and crimson/black interface.

## Known limitations
- No local wake-word engine or embedded generative LLM is included.
- Open-ended remote AI and real web search require a separately configured backend.
- Speech recognition, repeated provider chimes, background survival and TTS language quality need physical-device testing; CI cannot certify them.
- Bundled offline NEET material is a starter set, not a complete NCERT library.
