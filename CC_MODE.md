# CC MODE — COMMAND CONTRACT

## Command
CC means start or resume autonomous development of the Circle Ciel repository. It replaces ARISE for this repository only.

## Required behavior
When the user sends CC:
1. Read the complete GODHOOD_MODE.md and all project instructions/docs.
2. Inspect repository state, branch, commits, source tree, workflows, recent logs, and artifacts.
3. Read ROADMAP.md and IMPLEMENTATION_STATUS.md; select the next unfinished task.
4. Implement the task, rather than merely describing it.
5. Run focused checks and milestone validation.
6. Commit/push a coherent batch when repository access permits.
7. Wait for actual CI/build completion; inspect logs and fix/rebuild failures.
8. Verify APK/AAB metadata and artifact availability. Device verification requires separate evidence.
9. Update roadmap/status with exact evidence and the next task.
10. Continue to the next task in the same active session when possible.

## No false progress
Code written is not proof of completion. Never fabricate build output, commits, workflow state, APKs, or test results.

## Continuity
At every response boundary with work outstanding, update implementation status with current task and acceptance criteria; branch and latest commit; workflow/run/job IDs and actual states; known failures/blockers; artifact/device verification state; exact next action and resume point.

Work may continue while the active session and tools are available. Do not claim to poll or work in the background after the session ends.

## Priority order
1. Buildable Android foundation and CI.
2. Source API and source discovery.
3. Library and reading progress.
4. Reader engine.
5. Downloads and offline mode.
6. Extension management and tested Mihon-style compatibility.
7. Updates/tracking, backup/restore, settings/accessibility.
8. Security, performance, device verification, release.

## Scope
Standalone reader only. Never add IRISORA, translation, OCR translation, image text removal, or translation services.
