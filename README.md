# Kek Batik Manager

## Project Overview

Kek Batik Manager is a native Android application for managing a homemade Kek Batik business. The agreed direction is offline-first and single-device use by the business owner.

### Core principles

- Native Android application.
- Kotlin and Jetpack Compose.
- Material 3.
- Room local database.
- Offline-first operation.
- No mandatory login, Firebase, or cloud dependency.
- Local image selection through Android Photo Picker.
- Financial values represented as integer `Long` sen, not `Double`.
- Inventory, production, and financial records must remain auditable.

## Project roles

| Role | Responsibility |
|---|---|
| Project owner | Business decisions, scope approval, final acceptance |
| Claude Code | Main developer |
| Codex | Independent reviewer; read-only by default |
| ChatGPT (Sy) | Architecture, planning, business rules, and acceptance review |

Claude Code and Codex must not edit the same working tree concurrently. Use separate branches or worktrees if parallel work is explicitly approved.

## Accepted milestones

### Phase 1 — Foundation

Accepted. Includes the Room database foundation, entities, DAOs, repositories, database integrity rules, indexes, SQLite triggers, migration foundation, and offline image/backup architecture.

### Phase 2 — Business modules

The following modules have been accepted:

1. Product & Product Variant Management
2. Customer Management
3. Supplier Management
4. Raw Material Inventory Management
5. Production Management & Variant Recipe Versioning

Module 6 has not been defined or approved.

## Historical reported baseline — not independently verified

The following figures were reported after Module 5 in an earlier project update:

- Room database version: 4
- Entities: 18
- DAOs: 9
- Partial unique indexes: 6
- SQLite triggers: 33
- Unit tests: 88 passed, 0 failed, 0 skipped, across 20 suites
- Reported build: `BUILD SUCCESSFUL`
- Reported APK path: `app/build/outputs/apk/debug/app-debug.apk`

**Important:** These are historical reported results, not independently verified results in this handover. Build and tests have not yet been run on the project owner's PC as part of the current handover. Verify the actual repository and rerun the checks before relying on these figures.

## Current handover and audit status

The project owner reported the following:

1. All seven handover documents currently exist on the owner's PC as untracked files; none has been committed to GitHub.
2. The uploaded copies of `README.md`, `CLAUDE.md`, `ARCHITECTURE.md`, and `TESTING.md` were truncated. This handover replaces them with complete versions.
3. Build and tests have not yet been run on the owner's PC.
4. The cloud container could not download the Android SDK.
5. A `debug.keystore` file is absent from the repository. Inspect the Gradle signing configuration and local Android build setup before deciding whether this prevents `assembleDebug`.
6. The Room schema export file `4.json` was reported as not committed. Verify the configured schema location and repository status.
7. A recipe draft that has not yet been used was reported to be edited in place rather than creating a new version. Verify the implementation and reconcile it with the accepted recipe-versioning rules.
8. Backup functionality was reported to have no UI. Treat this as an open product gap, not as a completed feature.

These are owner-reported audit findings and must be checked against the current repository. This document does not claim that the source code has been independently inspected or that the findings have been fixed.

## First action for a receiving developer

Perform a read-only repository audit first:

1. Inspect Git status, current branch, recent commits, and untracked files.
2. Read all seven handover documents.
3. Inspect the actual Android project structure and Gradle configuration.
4. Verify Room entities, DAOs, schema exports, migrations, indexes, and triggers.
5. Inspect recipe draft/version behavior.
6. Inspect backup/restore implementation and UI.
7. Inspect debug signing configuration and keystore expectations.
8. Run tests and build on the owner's PC when the owner is ready.
9. Report evidence, discrepancies, risks, and recommended next steps.

Do not start Module 6 or modify application code during the initial audit.

## Development commands

Use the repository's Gradle wrapper. The previously reported full check command is:

```bash
./gradlew clean testDebugUnitTest assembleDebug --no-build-cache --console=plain
```

This is a proposed command to run on the owner's configured PC, not a result claimed by this handover. Confirm the actual Gradle tasks and local Android SDK setup first.

## Change control

- Do not change accepted business rules without explicit owner approval.
- Do not introduce destructive database migrations.
- Do not delete historical ledger or payment records casually.
- Do not introduce mandatory cloud dependencies without approval.
- Do not commit or push handover documents until the owner explicitly approves.
- Do not claim tests or builds passed unless they were actually executed and their output was inspected.