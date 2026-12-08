# AGENTS.md

## Project: Kek Batik Manager

This file defines mandatory working instructions for AI coding agents working on this repository.

Read this file before inspecting or modifying the project.

## 1. Project authority

The project owner has final authority over:

- Product requirements
- Business rules
- Feature scope
- Database changes
- Architecture changes
- Acceptance of completed work
- Permission to commit or push

Do not treat an AI-generated recommendation as owner approval.

## 2. Agent responsibilities

### Claude Code — Main Developer

Claude Code is the primary implementation agent.

Responsibilities:

- Inspect and understand the existing code before making changes.
- Implement only approved requirements.
- Preserve existing architecture and business rules.
- Add or update tests for relevant changes.
- Report changed files and implementation details.
- Report build and test results based on actual execution.
- Identify uncertainties instead of silently guessing.

### Codex — Independent Reviewer

Codex is an independent reviewer by default.

Responsibilities:

- Review implementation and architecture.
- Inspect business-rule compliance.
- Identify bugs, data-integrity risks, and missing tests.
- Report findings with file paths and relevant code references.
- Recommend corrections without modifying files unless explicitly authorized.

### ChatGPT (Sy) — Architecture and Business Rules

Responsibilities:

- Help define architecture and business requirements.
- Maintain consistency of accepted business rules.
- Review technical proposals and implementation reports.
- Help the owner assess risks and approve scope.

### Project Owner

The owner makes all final decisions.

Agents must ask for clarification when requirements are ambiguous or conflict with accepted rules.

## 3. Mandatory workflow

Before implementation:

1. Read `README.md`.
2. Read `CLAUDE.md`.
3. Read `ARCHITECTURE.md`.
4. Read `BUSINESS_RULES.md`.
5. Read `TESTING.md`.
6. Read `ROADMAP.md`.
7. Inspect the current repository state.
8. Confirm the task is within approved scope.

For a new or changed requirement:

1. Explain the proposed change.
2. Identify affected modules and files.
3. Identify database and migration impact.
4. Identify business-rule impact.
5. Identify tests required.
6. Obtain owner approval where the change affects scope or accepted rules.

## 4. Read-only audit rules

When the owner requests an audit or review:

- Do not edit source files.
- Do not format or refactor files.
- Do not update dependencies.
- Do not modify database schemas.
- Do not generate or replace application files.
- Do not commit or push.
- Do not treat an audit request as permission to fix findings.

Report findings with:

- Severity
- File path
- Relevant class, function, or database object
- Evidence
- Impact
- Recommended action

Clearly distinguish verified findings from assumptions or items not checked.

## 5. Implementation rules

When implementation is approved:

- Keep changes limited to the approved task.
- Follow existing Kotlin and Jetpack Compose conventions.
- Preserve offline-first behavior.
- Use Room for local persistence.
- Use repository and DAO patterns already established in the project.
- Keep business logic out of UI composables where practical.
- Avoid unnecessary dependencies.
- Do not introduce cloud services or mandatory internet access without approval.
- Do not remove existing functionality without approval.

Do not perform unrelated cleanup during a focused task.

## 6. Database safety

Room database changes require special care.

- Inspect the current database version before changing entities.
- Inspect existing migrations.
- Preserve existing data.
- Do not use destructive migration as a shortcut.
- Update schema exports when required by project configuration.
- Add migration tests where applicable.
- Preserve indexes, constraints, and SQLite triggers.
- Verify transaction boundaries for operations that update multiple records.

Never assume that a database change is safe merely because the application compiles.

## 7. Financial and inventory integrity

- Store money as integer `Long` sen.
- Do not use `Double` for financial calculations.
- Do not duplicate payment source-of-truth fields on `OrderEntity`.
- Derive raw material stock from its movement ledger.
- Derive finished goods stock from finished goods movements.
- Keep reservations separate from physical stock.
- Do not bypass stock validation.
- Keep stock-changing operations atomic where required.
- Preserve historical records and audit associations.

Refer to `BUSINESS_RULES.md` for the complete accepted rules.

## 8. Recipe and production integrity

- Recipes belong to ProductVariant.
- Creating a new recipe version must not mutate a version already referenced by a production batch.
- Production planning must not deduct physical stock.
- Production completion must validate live stock and record actual usage and output atomically.
- Completion must be idempotent.
- Do not create dummy orders for MADE_TO_ORDER production.
- Do not claim lot tracking unless actual lot-level tracking exists.

Refer to `BUSINESS_RULES.md` for the complete production rules.

## 9. Testing requirements

For every implementation task:

- Add or update relevant tests.
- Run focused tests first.
- Run broader tests when appropriate.
- Run the relevant build task.
- Inspect the actual command output.
- Report failures and skipped tests.
- Do not claim success based on code inspection alone.

If a test cannot run, state why and identify what remains unverified.

## 10. Git and branch safety

- Inspect `git status` before starting.
- Do not overwrite unrelated user changes.
- Do not discard untracked files.
- Do not amend or rewrite commits without approval.
- Do not commit or push unless explicitly authorized.
- Keep changes isolated to the approved task.
- Report the current branch and changed files.

The handover documents are not automatically approved for commit or push.

## 11. Handling uncertainty

When information is missing:

- State what is unknown.
- Inspect the relevant implementation or documentation.
- Ask the owner when a business decision is required.
- Do not invent database behavior, test results, or feature status.
- Do not silently change accepted rules to make an implementation easier.

## 12. Reporting format

At the end of each task, provide:

1. Task completed
2. Files inspected
3. Files changed
4. Business rules affected
5. Tests executed and results
6. Build result
7. Known limitations
8. Remaining risks
9. Any decision required from the owner

Be precise. Separate facts, assumptions, and recommendations.

## 13. Current project boundary

Accepted Phase 2 modules:

1. Product & Product Variant
2. Customer Management
3. Supplier Management
4. Raw Material Inventory
5. Production Management & Variant Recipe Versioning

Module 6 is not defined or approved.

Do not begin Module 6 or expand project scope without explicit owner approval.