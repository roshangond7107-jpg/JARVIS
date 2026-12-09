# JARVIS — workflow and maintenance backlog

This is the durable queue for work across AI assistant sessions. Verify the current code and CI before marking any item complete.

## Workflow foundation
- [x] Add portable AI developer instructions in `AGENTS.md`.
- [x] Document the branch, test, handoff and zero-cost fallback workflow.
- [ ] Confirm the new workflow documentation PR passes repository checks.
- [ ] Add a short workflow link to the README after the owner approves merging this PR.

## Product maintenance — next candidates
- [ ] Audit current Android app architecture and list build/test gaps without changing behavior.
- [ ] Audit backend routes, tests, authentication and rate limiting; document verified guarantees and limitations.
- [ ] Audit browser preview behavior and verify the existing Pages workflow's prerequisites.
- [ ] Add missing behavior tests for critical chat, language selection, encrypted history migration and backend authentication.
- [ ] Review microphone permission, speech recognition, text-to-speech and interruption behavior on a real Android device.
- [ ] Keep wake-word/background listening explicitly unimplemented until the visible foreground-service design and device tests are complete.
- [ ] Produce a reproducible release checklist and owner-operated APK installation/update steps.

## Rules
- One bounded task per branch and PR.
- Never mark work complete based only on an earlier assistant's report.
- No paid APIs, subscriptions or new external services without owner approval.
- Do not merge, deploy, delete data, or change security/privacy defaults automatically.
