# JARVIS — portable AI developer instructions

Read this file, `DEVELOPMENT-WORKFLOW.md`, `TASKS.md`, and `HANDOFF.md` before changing code.

## Project identity
- This repository is the standalone Android JARVIS app and its companion backend/browser preview.
- Keep JARVIS independent from ORACLE/ULTRON. Integration requires a separately scoped, versioned change.
- Preserve the established mature, subtle visual direction and existing working behavior.

## Autonomous task execution
- Work autonomously on the next highest-priority, well-defined task in `TASKS.md`.
- Inspect the current branch, working tree, source, tests and CI before editing.
- Create one focused branch per task: `agent/<task-id>-<short-name>`.
- Write a short plan and acceptance criteria before implementation.
- Keep changes small, reversible and limited to the task.
- Run the relevant tests/builds, inspect the final diff, and record exact evidence.
- Update `TASKS.md`, `HANDOFF.md`, and `CHANGELOG.md` when appropriate.
- Commit and push completed work to its task branch, then open a PR. Do not commit directly to `main`.

## Approval boundaries
Proceed without asking for routine coding, tests, documentation, local refactors, or non-destructive CI fixes.
Stop and ask the owner before:
- merging or deploying;
- deleting or migrating user data;
- changing authentication, encryption, permissions, microphone/background behavior, or privacy defaults;
- adding paid services, subscriptions, paid APIs, or purchases;
- introducing new secrets, changing repository security settings, or exposing a local service publicly;
- making an irreversible or destructive change.

Never auto-merge a PR, even when CI passes.

## Zero-cost and API-independent development
- Do not require paid AI APIs, API keys, subscriptions, or usage credits for this development workflow.
- AI coding assistants are optional contributors, not runtime dependencies.
- A free web chat can help with review or bounded edits, but it does not provide a guaranteed unattended agent, shared context, or automatic failover. Record handoffs in the repository.
- Do not add a paid model provider to the JARVIS app as part of development tooling.
- Existing optional app-backend provider support is a separate product feature; never claim open-ended AI works without a configured model.

## Engineering rules
- Preserve Kotlin/Jetpack Compose, Gradle, Node.js ES modules and the existing project structure unless a measured requirement justifies a change.
- Do not duplicate existing GitHub Actions workflows. Extend the current Android/backend and browser-preview workflows only when needed.
- Never commit credentials, tokens, local environment files, signing keys, personal data, or generated build output.
- Validate all external input; keep network calls HTTPS and secrets server-side.
- Keep consequential device actions behind explicit user confirmation. Do not claim always-on listening or background behavior unless implemented and verified.
- Add behavior-focused regression tests for bug fixes and features.
- Do not claim a build, test, APK, deployment, or device behavior succeeded unless its actual result was observed.

## Definition of done
A task is done only when acceptance criteria pass, relevant tests/builds are run, the diff is reviewed, documentation is updated, and the work is committed to its task branch. Merge and deployment remain owner-approved actions.
