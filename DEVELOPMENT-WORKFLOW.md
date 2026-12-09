# JARVIS — sustainable development workflow

## Goal
Keep JARVIS maintainable when any one AI coding assistant reaches a usage limit. The repository is the durable source of truth; no assistant owns project memory.

## Verified repository baseline
- Android app: Kotlin, Jetpack Compose, Gradle.
- Backend: Node.js ES modules under `server/`; `npm test --prefix server` is the existing backend test command.
- Browser preview: `web/`; its existing workflow validates files and runs `node web/test.mjs`.
- Existing Android workflow also assembles a debug APK and uploads it as an Actions artifact.
- Existing workflows are `.github/workflows/android.yml` and `.github/workflows/web-preview.yml`. Do not create duplicate CI pipelines.

## Roles
- **Owner:** chooses product direction and approves merges, releases, destructive changes and paid services.
- **Current coding assistant:** implements the next bounded task, runs checks, updates handoff and opens a PR.
- **Alternative assistant:** reviews a task or continues from repository docs on a separate branch. It must first inspect current GitHub state and must not assume the previous assistant's claims are true.
- **GitHub Actions:** repeatable CI for the existing backend, Android and browser-preview checks. CI validates code; it does not independently design or implement features.

## Standard task loop
1. Read `AGENTS.md`, `TASKS.md`, and `HANDOFF.md`.
2. Inspect branch, open PRs, recent commits, working tree and relevant source.
3. Select one task with clear acceptance criteria. If unclear or risky, write a question instead of guessing.
4. Create `agent/<task-id>-<short-name>` from the current `main`.
5. Implement the smallest complete change; avoid unrelated formatting or rewrites.
6. Run relevant checks:
   - Backend: `npm test --prefix server`.
   - Android: `gradle --no-daemon :app:assembleDebug` (JDK 17 and Android SDK 35).
   - Browser preview: `node web/test.mjs`, `node --check web/sw.js`, validate the manifest JSON and inline script syntax when web files change.
   - Run all applicable checks before opening a PR.
7. Review the diff for regressions, privacy, permissions, secrets and accidental generated files.
8. Commit and push the task branch; open a PR with summary, acceptance criteria, tests actually run, risks and rollback notes.
9. Update `TASKS.md` and `HANDOFF.md` with exact state and evidence.
10. Wait for CI. The owner decides whether to merge or deploy.

## Switching when Codex is unavailable
1. Stop starting new work in the exhausted session.
2. Ensure all work is committed and pushed; if not, preserve a patch or clearly state what remains local.
3. Update `HANDOFF.md` with the exact branch, commit, task, files changed, checks run, failures and next command/action.
4. The next assistant reads the repository instructions and independently verifies the branch and commit before continuing.
5. Keep one writer per branch. A reviewer must not edit the same branch simultaneously.
6. If no alternative assistant is available, continue with deterministic local tests, builds, documentation and issue grooming. Do not pretend this is equivalent to an AI coding agent.

## Zero-budget constraints and honest limits
- This workflow does not use paid APIs, API keys, subscriptions, or paid coding-agent services.
- GitHub Actions may have plan-specific quotas and can be delayed or disabled; it is not unlimited compute.
- Free AI chat interfaces may have their own limits and generally do not provide unattended repository access or automatic cross-provider failover.
- Therefore, automatic implementation is possible only while an authorized coding assistant is available. The continuity system (Git, issues, tests, handoff docs) remains usable without it.
- Do not install a large local coding model on the owner's low-resource laptop as a prerequisite. Local builds/tests are the dependable fallback.

## Security and recovery
- Keep provider credentials out of the Android app, source, Gradle properties and Git history.
- Never expose the local backend publicly by default.
- Keep device actions and privacy-sensitive behavior confirmation-gated.
- Prefer additive migrations and backups; never silently delete stored conversation data.
- Use small commits and PRs so a change can be reverted without resetting the whole project.

## Session report
At the end of each task, report:
- task and branch;
- files changed;
- tests/builds actually run and results;
- commit and PR links;
- remaining work and owner decisions.
