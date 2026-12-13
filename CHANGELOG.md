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
