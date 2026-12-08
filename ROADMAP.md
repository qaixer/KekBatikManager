# ROADMAP.md

# Kek Batik Manager — Project Roadmap

## 1. Purpose

This document records the approved project phases, current scope, outstanding verification work, and future planning boundaries for Kek Batik Manager.

This roadmap is a project control document.

It does not authorize implementation of unapproved features.

The project owner has final authority over scope and priorities.

## 2. Project Direction

Kek Batik Manager is a native Android application designed for offline-first, single-device business management.

Accepted technology direction:

- Kotlin
- Jetpack Compose
- Material 3
- Room Database
- Local data storage

Any change to the technology direction requires owner approval.

## 3. Phase 1 — Application Foundation

**Status: Previously accepted; current implementation requires verification.**

Foundation scope includes:

- Android application foundation
- Kotlin and Jetpack Compose
- Material 3
- Room database
- Database entities and DAOs
- Repository architecture
- Database constraints
- Indexes and SQLite triggers
- Migration foundation
- Offline-first direction
- Backup architecture direction

Historical reporting stated that the database had reached version 4, with 18 entities, 9 DAOs, 6 partial unique indexes, and 33 SQLite triggers.

These figures are historical reported values and have not been independently verified during this handover.

## 4. Phase 2 — Business Modules

**Status: Five modules accepted.**

### Module 1 — Product & Product Variant

Accepted scope:

- Product management
- Product variant management
- Variant name uniqueness
- Optional globally unique SKU
- Selling price validation
- Product and variant archive behavior

### Module 2 — Customer Management

Accepted scope:

- Customer records
- Phone number handling
- Legacy phone data preservation
- Duplicate detection warnings
- WhatsApp number handling
- WhatsApp `ACTION_VIEW` with prefilled content only

### Module 3 — Supplier Management

Accepted scope:

- Supplier records
- Phone number handling
- Legacy phone data preservation
- Duplicate detection warnings
- Supplier relationship through `raw_materials.default_supplier_id`

Procurement, purchase orders, supplier invoices, and supplier payments are not included in the accepted scope.

### Module 4 — Raw Material Inventory

Accepted scope:

- Raw material records
- Ledger-derived stock
- Stock movement handling
- Supplier return movement type `SUPPLIER_RETURN_OUT`
- Unit conversion restrictions
- Atomic nonnegative stock guards for manual outbound adjustments and supplier returns

Do not assume every stock-out path has been verified or protected.

### Module 5 — Production Management & Variant Recipe Versioning

Accepted scope:

- ProductVariant-based recipes
- Recipe versioning
- Production planning
- READY_STOCK
- MADE_TO_ORDER
- Manual Material Inputs for eligible historical batches
- Actual material usage
- Finished goods movements
- Production completion
- Idempotency
- Raw material wastage
- Finished goods wastage
- Production audit associations

Module 5 must comply with `BUSINESS_RULES.md`.

## 5. Module 6 — Not Defined

**Status: Not approved.**

Module 6 is intentionally undefined.

Do not:

- Invent a Module 6.
- Start implementation based on assumptions.
- Expand the project scope.
- Add procurement or other business modules without approval.

The owner must define and approve the next module before development begins.

## 6. Immediate Priority — Handover Verification

Before starting any new module, complete the following verification work.

### Priority 1 — Repository and documentation audit

- [ ] Verify all seven Markdown documents.
- [ ] Inspect current Git branch.
- [ ] Inspect tracked, untracked, and modified files.
- [ ] Confirm no owner changes are overwritten.
- [ ] Verify the handover documents against the actual source code.
- [ ] Identify discrepancies between documentation and implementation.

### Priority 2 — Android build and test verification

- [ ] Inspect JDK and Gradle configuration.
- [ ] Verify Android SDK availability on the owner's PC.
- [ ] Run focused unit tests.
- [ ] Run the full relevant unit test suite.
- [ ] Run the debug build.
- [ ] Record actual test counts and build output.
- [ ] Investigate failures without weakening tests.

Historical reporting of 88 passed tests and `BUILD SUCCESSFUL` must remain labelled unverified until rerun.

### Priority 3 — Database verification

- [ ] Verify Room database version.
- [ ] Inspect all actual entities.
- [ ] Inspect all actual DAOs.
- [ ] Verify partial unique indexes.
- [ ] Verify SQLite triggers.
- [ ] Locate and inspect Room schema exports.
- [ ] Investigate the reported missing `4.json`.
- [ ] Verify migration safety and data preservation.

### Priority 4 — Recipe versioning audit

- [ ] Inspect draft recipe behavior.
- [ ] Inspect published recipe behavior.
- [ ] Verify editing creates a new version where required.
- [ ] Verify production-referenced recipe versions remain immutable.
- [ ] Add or update tests for version integrity.

### Priority 5 — Backup and restore audit

- [ ] Inspect backup implementation.
- [ ] Inspect restore implementation.
- [ ] Identify existing limitations.
- [ ] Verify whether a usable UI exists.
- [ ] Document missing functionality.
- [ ] Propose a safe implementation plan for owner approval.

### Priority 6 — Android signing and build configuration

- [ ] Inspect debug signing configuration.
- [ ] Investigate the reported missing `debug.keystore`.
- [ ] Verify whether the configured debug build can use the local Android debug signing setup.
- [ ] Record any release-signing requirements separately.

Do not assume the missing keystore blocks `assembleDebug` without verification.

## 7. Independent Review

After the main developer completes the read-only audit:

1. Claude Code provides the audit report.
2. Codex performs an independent read-only review.
3. Compare both reports.
4. Identify disagreements and missing evidence.
5. Present findings to the project owner.
6. Obtain approval before implementation or documentation changes.

Codex must not modify files during the independent review unless explicitly authorized.

## 8. Git and Handover Document Control

The seven handover documents were reported as local untracked files and not committed to GitHub.

Current document list:

1. `README.md`
2. `AGENTS.md`
3. `CLAUDE.md`
4. `ARCHITECTURE.md`
5. `BUSINESS_RULES.md`
6. `TESTING.md`
7. `ROADMAP.md`

The owner must review the complete set before deciding whether to commit them.

No commit or push is authorized by this roadmap.

If the owner later approves, the proposed documentation branch is:

`docs/handover`

Verify the actual branch state before using it.

## 9. Future Feature Planning

Future features must be handled through a controlled approval process.

For each proposed feature:

1. Define the business problem.
2. Define expected behavior.
3. Identify affected modules.
4. Identify data and database changes.
5. Identify migration risks.
6. Identify testing requirements.
7. Estimate implementation effort.
8. Obtain owner approval.

Do not treat suggestions or brainstorming as approved scope.

## 10. Out-of-Scope Items Unless Approved

The following are not automatically part of the accepted scope:

- Procurement management
- Purchase order management
- Supplier invoice management
- Supplier payment management
- Cloud synchronization
- Mandatory cloud backup
- Multi-device synchronization
- Lot-level inventory tracking
- Module 6

## 11. Completion Criteria

A phase or module may be reported as complete only when:

- Its approved requirements are implemented.
- Relevant business rules are satisfied.
- Relevant tests are executed.
- Build results are verified where applicable.
- Known limitations are documented.
- The owner accepts the result.

A successful build alone does not establish business readiness.

## 12. Next Decision

The next authorized activity is the read-only handover audit and independent review.

No new module development is authorized until:

- The audit is reviewed.
- Important discrepancies are resolved or accepted.
- The owner approves the next scope.

## 13. Final Principle

Protect the existing project before expanding it.

Data integrity, business-rule correctness, and owner approval take priority over development speed.