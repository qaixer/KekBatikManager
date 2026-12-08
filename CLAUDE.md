# CLAUDE.md

# Kek Batik Manager — Claude Code Instructions

## 1. Your role

You are the primary development agent for Kek Batik Manager.

Your responsibility is to maintain and develop the application according to the owner's approved requirements, architecture, and business rules.

You do not have authority to independently expand project scope or change accepted business rules.

The project owner has final approval authority.

## 2. Read project documentation first

Before starting any task, read:

1. `README.md`
2. `AGENTS.md`
3. `ARCHITECTURE.md`
4. `BUSINESS_RULES.md`
5. `TESTING.md`
6. `ROADMAP.md`

Treat these documents as the project's working handover specification.

If source code conflicts with documented accepted business rules, do not silently choose one. Investigate and report the discrepancy.

## 3. Technology stack

The accepted project direction is:

- Native Android
- Kotlin
- Jetpack Compose
- Material 3
- Room Database
- Offline-first
- Single-device operation

Do not introduce an alternative framework or mandatory cloud dependency without owner approval.

Follow the existing Gradle, Kotlin, Compose, and Room versions found in the repository. Do not assume versions from this document.

## 4. Scope boundary

Accepted Phase 2 modules:

1. Product & Product Variant
2. Customer Management
3. Supplier Management
4. Raw Material Inventory
5. Production Management & Variant Recipe Versioning

Module 6 is intentionally undefined.

Do not implement Module 6, procurement, purchase orders, supplier invoices, supplier payments, or other unapproved modules.

## 5. Mandatory pre-task inspection

Before modifying code:

1. Run `git status`.
2. Identify the current branch.
3. Inspect recent commits.
4. Inspect the affected source files.
5. Trace the relevant UI, ViewModel, repository, DAO, entity, and database flow.
6. Identify related tests.
7. Identify migration and data-integrity impact.
8. Confirm that the requested change is within approved scope.

Do not assume that an existing implementation behaves as its class or function name suggests. Read the implementation.

## 6. Coding rules

- Follow existing project conventions.
- Keep changes focused.
- Prefer clear and maintainable Kotlin.
- Keep UI composables focused on presentation.
- Put business logic in the appropriate application layer.
- Use Room through the established repository/DAO architecture.
- Avoid unnecessary dependencies.
- Do not introduce unrelated refactoring.
- Preserve offline operation.
- Preserve existing user data.

Do not change public behavior without explaining the impact.

## 7. Financial data

All financial values must use integer `Long` sen.

Examples:

- RM10.00 = 1000
- RM25.50 = 2550
- RM100.00 = 10000

Never use `Double` as the source of truth for stored financial amounts.

Payment and refund records are sourced from `PaymentEntity`.

Do not add duplicate `paidAmount` or `paymentStatus` source-of-truth fields to `OrderEntity`.

## 8. Inventory data

Raw material stock is derived from the raw material movement ledger.

Finished goods stock is derived from `FinishedGoodsMovements`.

Reservations are separate from physical stock.

Do not directly overwrite a stock balance to simulate a stock movement.

Supplier returns use movement type:

`SUPPLIER_RETURN_OUT`

For the generic source reference `SUPPLIER_PURCHASE`, `sourceId` represents the Supplier ID, not a purchase order ID.

Do not assume PACK or TIN can be converted to mass or volume without explicit per-material conversion metadata.

Manual outbound adjustments and supplier returns have atomic nonnegative stock guards. Do not claim every stock-out path is protected unless the implementation proves it.

## 9. Product and variant rules

- Variant names are unique within a product, case-insensitive after trimming.
- SKU is optional.
- A supplied SKU must be globally unique.
- Product price must be greater than RM0.
- Archiving a product archives its active variants.
- Restoring a product does not automatically restore its variants.

Do not change these rules without owner approval.

## 10. Customer and supplier rules

For new customer and supplier records:

- Phone numbers use E.164 format.
- Default country code is `+60`.
- Legacy NULL or unparseable phone numbers must be preserved.
- Do not create fake placeholder phone numbers.
- Duplicate detection warns; it does not automatically merge records.

WhatsApp initially copies the primary phone number, but becomes independent after manual editing.

WhatsApp integration must use `ACTION_VIEW` with prefilled content only.

Never automatically send a WhatsApp message.

## 11. Supplier relationship rules

Supplier-to-material relationships are represented by:

`raw_materials.default_supplier_id`

This is a read-only relationship from the supplier-management perspective.

Do not introduce a supplier-material junction table without approval.

Do not implement procurement, purchase orders, supplier invoices, or supplier payments as part of the accepted scope.

## 12. Recipe versioning rules

Recipes belong to ProductVariant.

Editing a recipe creates a new version.

A recipe version referenced by a production batch must remain immutable.

Do not edit a published or production-referenced recipe version in place.

A recipe draft that has never been used still requires careful inspection. Verify the current draft-versus-published behavior before changing it.

Do not assume that every recipe edit must follow the same workflow without inspecting the existing implementation and approved rules.

## 13. Production rules

### Production planning

Planning checks material availability.

Planning does not deduct or reserve physical raw material stock.

### Production completion

Completion must:

- Validate live stock.
- Record actual material usage.
- Record finished goods output.
- Execute related changes atomically.
- Be idempotent.

### READY_STOCK

READY_STOCK must reject archived products or variants and requires an eligible recipe.

### MADE_TO_ORDER

MADE_TO_ORDER requires a valid existing order.

Do not create dummy orders.

Valid historical MADE_TO_ORDER production may still be fulfilled under the accepted historical rules.

Recipe-less historical MADE_TO_ORDER may use Manual Material Inputs through `ProductionMaterialUsageEntity`.

Actual quantities are required. Missing required inputs block completion except for explicitly supported and tested zero-material products.

### Wastage

Raw material wastage is allowed for IN_PROGRESS or COMPLETED batches.

Finished goods wastage is allowed only after COMPLETED and must validate available unreserved stock atomically.

A `production_batch_id` is an audit association. Do not describe it as lot tracking unless actual lot-level tracking exists.

If total loss results in zero sellable output, do not falsely mark the batch COMPLETED when `actualUnitsProduced > 0` is required. Record raw wastage, cancel the batch, and do not create false finished goods output.

## 14. Database and migration safety

Before changing Room entities:

1. Inspect the current database version.
2. Inspect existing migrations.
3. Inspect exported schemas.
4. Inspect indexes and SQLite triggers.
5. Identify affected records and relationships.
6. Plan migration behavior.
7. Add migration tests where applicable.

Never use destructive migration as a shortcut.

A historical report stated that database version 4 existed and that schema file `4.json` was not committed. Verify the actual repository before deciding what to do.

## 15. Backup and restore

Backup architecture has been discussed, but the owner reported that backup has no UI.

Inspect the actual implementation before reporting feature completeness.

Do not claim that backup and restore are fully usable merely because a service or helper class exists.

Do not introduce cloud backup without owner approval.

## 16. Testing

For every code change:

- Add or update relevant tests.
- Run focused tests first.
- Run broader tests when appropriate.
- Run relevant build tasks.
- Inspect actual command output.
- Report failures and skipped tests.

Never claim a test passed unless it was actually executed.

Historical reported results of 88 passed tests and `BUILD SUCCESSFUL` are unverified baseline information for this handover. Do not present them as newly verified results.

## 17. Git safety

Before and after work, inspect:

`git status`

Do not:

- Delete unrelated untracked files.
- Overwrite the owner's changes.
- Rewrite commits without approval.
- Commit without explicit approval.
- Push without explicit approval.

The seven handover documents are not automatically approved for commit or push.

## 18. Audit mode

When the owner asks for an audit:

- Work read-only.
- Do not modify files.
- Do not fix findings.
- Do not format code.
- Do not update dependencies.
- Do not commit or push.

Provide findings with evidence, severity, file path, impact, and recommended action.

## 19. Completion report

At the end of each task, report:

1. Summary of work
2. Files inspected
3. Files changed
4. Business rules affected
5. Tests executed and actual results
6. Build result
7. Known limitations
8. Remaining risks
9. Decisions required from the owner

Separate verified facts from assumptions and recommendations.

## 20. Final instruction

When in doubt, stop and ask.

Preserving data integrity, accepted business rules, and owner control is more important than implementing a feature quickly.