# TESTING.md

# Kek Batik Manager — Testing Strategy

## 1. Purpose

This document defines the testing approach for Kek Batik Manager.

The objective is to protect:

- Business-rule correctness
- Financial accuracy
- Inventory integrity
- Production integrity
- Database consistency
- Data preservation
- Offline operation

Tests must verify actual behavior, not merely confirm that code compiles.

## 2. Testing Principles

1. Test the smallest relevant unit first.
2. Test business rules and edge cases.
3. Test database constraints and transactions.
4. Test migrations where database structure changes.
5. Run broader tests after focused tests.
6. Run the relevant build task.
7. Inspect actual command output.
8. Report failures, skipped tests, and unverified areas honestly.

Do not claim a test passed unless it was actually executed.

## 3. Historical Test Baseline — Unverified

An earlier project report stated:

| Item | Reported result |
|---|---:|
| Unit tests passed | 88 |
| Failed | 0 |
| Skipped | 0 |
| Test suites | 20 |
| Build result | BUILD SUCCESSFUL |

These are historical reported results only.

They have not been independently verified during this handover. The owner has reported that build and tests have not yet been run on the owner's PC.

Do not present these figures as current verified results.

## 4. Test Environment

The project is a native Android application using:

- Kotlin
- Jetpack Compose
- Material 3
- Room Database
- Gradle

Use the project's existing Gradle wrapper and configured dependency versions.

Before testing, inspect:

- Java/JDK version
- Android Gradle Plugin configuration
- Kotlin plugin configuration
- Gradle wrapper version
- Android SDK availability
- Local SDK configuration
- Test dependencies
- Build variants

Do not change toolchain versions merely to make a test run without owner approval.

## 5. Initial Repository Checks

Before running tests:

```bash
git status
git branch --show-current
git log -5 --oneline
```

Confirm:

- Current branch
- Uncommitted changes
- Untracked files
- Recent commits
- Whether the working tree contains owner changes

Do not discard or overwrite unrelated changes.

## 6. Recommended Test Commands

Run commands using the repository's Gradle wrapper.

### Focused unit tests

Run the relevant test class or test task for the changed functionality.

### Full unit test suite

```bash
./gradlew testDebugUnitTest --console=plain
```

### Debug build

```bash
./gradlew assembleDebug --console=plain
```

### Full clean verification

```bash
./gradlew clean testDebugUnitTest assembleDebug --no-build-cache --console=plain
```

These are recommended commands. Verify that the actual project exposes the relevant tasks and has the required local Android SDK and build environment.

Do not claim a command was executed if it was not run.

## 7. Financial Tests

Verify that financial values use integer `Long` sen.

Suggested cases:

| Input | Expected stored value |
|---|---:|
| RM10.00 | 1000 |
| RM25.50 | 2550 |
| RM100.00 | 10000 |
| RM0.01 | 1 |

Verify:

- No `Double` source of truth for stored financial values.
- Correct calculations in sen.
- Correct formatting for display.
- No accidental rounding or precision loss.
- Payment and refund records remain sourced from `PaymentEntity`.
- No duplicate payment source-of-truth fields are introduced on `OrderEntity`.

## 8. Product and Variant Tests

Verify:

- Variant name uniqueness within the same product.
- Name comparison is case-insensitive.
- Surrounding whitespace is trimmed for comparison.
- Same variant name is allowed under different products.
- SKU is optional.
- Supplied SKU is globally unique.
- Price must be greater than RM0.
- Archiving a product archives its active variants.
- Restoring a product does not automatically restore variants.

Test both valid and invalid cases.

## 9. Customer and Supplier Tests

Verify:

- New phone numbers use E.164 format.
- Default country code is `+60`.
- Legacy NULL phone numbers remain preserved.
- Legacy unparseable phone numbers remain preserved.
- Duplicate detection warns without automatic merging.
- No fake placeholder phone numbers are created.

For WhatsApp behavior, verify:

- Initial WhatsApp number copies the primary number.
- Manual WhatsApp number editing makes it independent.
- Android `ACTION_VIEW` is used.
- Message content is prefilled.
- The application does not automatically send messages.

For supplier relationships, verify:

- `raw_materials.default_supplier_id` represents the accepted supplier relationship.
- No unapproved supplier-material junction table is introduced.
- Supplier management does not create procurement or purchase-order functionality.

## 10. Raw Material Inventory Tests

Verify:

- Stock is ledger-derived.
- Stock movements affect calculated balances correctly.
- Supplier return uses `SUPPLIER_RETURN_OUT`.
- `SUPPLIER_PURCHASE` source reference uses Supplier ID as `sourceId`.
- PACK and TIN are not automatically converted to mass or volume without explicit conversion metadata.
- Manual outbound adjustment has an atomic nonnegative stock guard.
- Supplier return has an atomic nonnegative stock guard.

Do not assume every stock-out path has a guard. Inspect and test each applicable path.

### Important edge cases

- Exact available stock is issued.
- Requested stock exceeds available stock.
- Two operations attempt to issue stock.
- A transaction fails partway through.
- Repeated submission must not duplicate movements where idempotency is required.

## 11. Finished Goods Inventory Tests

Verify:

- Finished goods stock is derived from `FinishedGoodsMovements`.
- Reservations are separate from physical stock.
- Available unreserved stock is calculated correctly.
- Finished goods wastage cannot exceed available unreserved stock.
- Wastage validation and movement recording are atomic.

## 12. Recipe Versioning Tests

Verify:

- Recipes belong to ProductVariant.
- Editing a recipe creates a new version.
- A recipe version referenced by a production batch remains immutable.
- Historical production continues to reference its original recipe version.
- Draft and published recipe behavior is consistent with the approved rules.

Investigate the previously reported draft-editing concern.

Do not mark the concern resolved without a test or implementation evidence.

## 13. Production Planning Tests

Verify:

- Planning calculates required materials correctly.
- Planning checks material availability.
- Planning does not deduct physical raw material stock.
- Planning does not reserve physical raw material stock.
- Completion revalidates live stock.

A successful planning result must not be treated as a guarantee of stock availability at completion time.

## 14. Production Completion Tests

Verify:

- Batch state validation.
- Live stock validation.
- Actual material usage recording.
- Finished goods output recording.
- Atomic database transaction.
- Idempotent completion.

### Idempotency cases

Submit completion once and then repeat the same operation.

Expected behavior:

- No duplicate raw material deductions.
- No duplicate finished goods output.
- No inconsistent batch state.
- No partial or duplicated movement records.

## 15. READY_STOCK Tests

Verify that READY_STOCK:

- Rejects archived products.
- Rejects archived variants.
- Requires an eligible recipe.

Test both valid and invalid combinations.

## 16. MADE_TO_ORDER Tests

Verify that MADE_TO_ORDER:

- Requires a valid existing order.
- Does not create dummy orders.
- Allows valid historical MADE_TO_ORDER fulfillment under accepted historical rules.

For recipe-less historical MADE_TO_ORDER:

- Manual Material Inputs use `ProductionMaterialUsageEntity`.
- Actual quantities are required.
- Missing required inputs block completion.
- Explicitly supported and tested zero-material products are handled correctly.

Do not silently interpret missing material usage as zero.

## 17. Production Wastage Tests

### Raw material wastage

Verify raw material wastage is allowed for:

- IN_PROGRESS batches
- COMPLETED batches

Verify ledger consistency after wastage.

### Finished goods wastage

Verify:

- Only COMPLETED batches are eligible.
- Available unreserved stock is checked.
- Excess wastage is rejected.
- Validation and movement recording are atomic.

### Total production loss

Verify that total loss and zero sellable output:

- Does not create false finished goods output.
- Records applicable raw material wastage.
- Cancels the batch.
- Does not falsely mark the batch COMPLETED when `actualUnitsProduced > 0` is required.

## 18. Database and Migration Tests

For Room database changes, verify:

- Correct database version.
- Migration from the previous supported version.
- Existing data preservation.
- Foreign key integrity.
- Unique constraints.
- Partial unique indexes.
- SQLite triggers.
- Schema export consistency.

Do not use destructive migration to make tests pass.

The reported Room version was 4 and `4.json` was reported as missing from the repository. Verify the actual schema export configuration and files before writing migration tests.

## 19. Transaction and Failure Tests

For operations involving multiple records, test failure behavior.

Verify that a failed operation does not leave:

- Partial inventory movements.
- Partial finished goods movements.
- Incorrect batch states.
- Duplicate records.
- Inconsistent calculated stock.

Prioritize production completion, supplier returns, outbound adjustments, and finished goods wastage.

## 20. Backup and Restore Tests

Backup UI was reported as unavailable.

Inspect the actual backup and restore implementation before deciding which tests can be run.

Where functionality exists, verify:

- Backup file creation.
- File readability.
- Restore behavior.
- Data integrity after restore.
- Schema compatibility.
- Error handling.
- Failure recovery.

Do not claim the backup workflow is complete merely because a helper or service class exists.

## 21. Test Reporting Format

For each test run, report:

| Item | Required report |
|---|---|
| Command | Exact command executed |
| Environment | JDK, Gradle, Android SDK where relevant |
| Result | Passed, failed, skipped, or not run |
| Test count | Actual count from output |
| Failures | Test names and error details |
| Build | Actual build result |
| Limitations | Anything not verified |

Use actual execution output as evidence.

## 22. Failure Handling

When a test fails:

1. Identify the failing test.
2. Inspect the failure output.
3. Determine whether it is a code issue, environment issue, or test issue.
4. Identify affected business rules.
5. Recommend the smallest safe correction.
6. Obtain approval if the correction changes scope or accepted rules.

Do not delete or weaken a test simply to obtain a green result.

## 23. Final Verification Checklist

Before reporting a task as complete:

- [ ] Relevant tests were added or updated.
- [ ] Focused tests were executed.
- [ ] Relevant broader tests were executed where appropriate.
- [ ] Relevant build task was executed.
- [ ] Actual output was inspected.
- [ ] Failures and skipped tests were reported.
- [ ] Database and migration impact was considered.
- [ ] Business rules remain intact.
- [ ] Unverified areas were clearly identified.

## 24. Final Principle

A successful build does not prove business-rule correctness.

A passing unit test suite does not prove every production workflow is safe.

Report exactly what was tested, what passed, what failed, and what remains unverified.