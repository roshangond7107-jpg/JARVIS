# JARVIS — current developer handoff

Last initialized: 2026-12-09

## Repository baseline observed
- Repository: `roshangond7107-jpg/JARVIS`
- Default branch: `main`
- Project stack: Kotlin / Jetpack Compose Android app, Node.js ES-module backend in `server/`, browser preview in `web/`.
- Root README describes milestone v0.4.0. Treat that as repository documentation, not independent proof that every feature works on a physical device.
- Existing CI:
  - `.github/workflows/android.yml`: Node backend tests, JDK 17, Gradle 8.9, Android SDK 35, debug APK build and artifact upload.
  - `.github/workflows/web-preview.yml`: browser preview validation and packaging. README documents a one-time GitHub Pages setup prerequisite.
- Existing test commands observed in repository files:
  - `npm test --prefix server`
  - `node web/test.mjs`
  - `gradle --no-daemon :app:assembleDebug`

## Workflow bootstrap
- Added portable developer instructions, sustainable workflow, task queue and this handoff on branch `automation/portable-ai-workflow`.
- These documentation changes have not yet been validated by a GitHub Actions run or merged to `main`.
- Do not treat this branch as the production baseline until CI passes and the owner approves merge.

## Next actions
1. Check the PR and wait for the existing Android/backend workflow to pass.
2. Review the documentation diff for accuracy.
3. Ask the owner to merge; do not merge automatically.
4. After merge, start with the first unchecked product-maintenance audit in `TASKS.md`.
5. Update this handoff at the end of every task with the exact branch, commit, checks, results and next action.

## Constraints
- No paid APIs, subscriptions or coding-agent purchases.
- JARVIS remains separate from ORACLE/ULTRON.
- No secrets in source control.
- Do not claim device-level behavior based on CI alone.
- Keep releases, destructive changes and security/privacy changes owner-approved.
