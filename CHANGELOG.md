# JARVIS 0.6.0

## Conversation productivity
- Added in-chat search to find words and phrases across the locally saved conversation.
- Added conversation export through Android's native share sheet as plain text.
- Export includes speaker labels and available source links; the export is capped to a safe text size.
- Search can be opened and dismissed without changing or deleting saved history.

## Release metadata
- Android versionName: 0.6.0
- Android versionCode: 18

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
