# ARCHITECTURE.md

# Kek Batik Manager — System Architecture

## 1. Architecture Overview

Kek Batik Manager is designed as a native Android application using an offline-first, single-device architecture.

### Accepted technology direction

- Kotlin
- Jetpack Compose
- Material 3
- Room Database
- Android local storage
- Repository-based data access

The actual dependency versions, package structure, and implementation details must be verified from the repository.

Do not assume this document proves that every architectural component has already been implemented.

## 2. High-Level Architecture

The intended application flow is:

```text
User
  |
  v
Jetpack Compose UI
  |
  v
ViewModel / UI State
  |
  v
Repository Layer
  |
  v
DAO Layer
  |
  v
Room Database
  |
  v
SQLite
```

### Layer responsibilities

| Layer | Responsibility |
|---|---|
| UI | Screens, forms, navigation, and user interaction |
| ViewModel | UI state and coordination of user actions |
| Repository | Application data access and business-operation coordination |
| DAO | Room database queries and persistence operations |
| Entity | Database table representation |
| Room | Local database management and transactions |

The exact implementation must follow the existing source code.

## 3. Offline-First Design

The application must remain usable without an internet connection.

Core business data is stored locally.

Do not introduce mandatory:

- Firebase
- Cloud database
- Remote authentication
- Cloud API
- Internet-based business logic

Any future synchronization or cloud feature requires explicit owner approval.

## 4. Database Architecture

Room is the accepted local persistence technology.

Historical project reporting stated:

| Database item | Reported value |
|---|---:|
| Room database version | 4 |
| Entities | 18 |
| DAOs | 9 |
| Partial unique indexes | 6 |
| SQLite triggers | 33 |

These figures are historical reported values and have not been independently verified during this handover.

Inspect the actual Room database definition, entity classes, DAO interfaces, migrations, exported schemas, indexes, and triggers before relying on these numbers.

### Database integrity

- Use foreign keys where appropriate.
- Preserve required unique constraints.
- Preserve indexes and triggers.
- Use database transactions for multi-record operations.
- Avoid destructive migrations.
- Preserve historical records.

## 5. Core Data Domains

The accepted Phase 2 business modules are:

1. Product and Product Variant
2. Customer Management
3. Supplier Management
4. Raw Material Inventory
5. Production Management and Variant Recipe Versioning

Module 6 has not been defined.

### 5.1 Product and Product Variant

Product represents the main product identity.

ProductVariant represents a sellable or producible variation of that product.

Recipes belong to ProductVariant, not merely to the parent Product.

Important constraints:

- Variant name is unique within its product after trimming and case-insensitive comparison.
- SKU is optional.
- Supplied SKU must be globally unique.
- Price must be greater than RM0.
- Archiving a product archives its active variants.
- Restoring a product does not automatically restore its variants.

### 5.2 Customer Management

Customer records are stored locally.

New phone numbers use E.164 format with `+60` as the default country code.

Legacy NULL or unparseable phone numbers must be preserved.

Duplicate detection warns the user but does not automatically merge records.

WhatsApp integration uses `ACTION_VIEW` with prefilled content. It must not automatically send messages.

### 5.3 Supplier Management

Supplier records are stored locally.

New phone numbers use E.164 format with `+60` as the default country code.

Supplier-to-material relationship is represented by:

`raw_materials.default_supplier_id`

This relationship does not establish a procurement or purchase-order system.

Do not introduce a junction table without owner approval.

### 5.4 Raw Material Inventory

Raw material inventory is ledger-derived.

The physical stock balance must be derived from recorded stock movements rather than treated as an independently editable source of truth.

Important rules:

- Supplier returns use `SUPPLIER_RETURN_OUT`.
- For generic source reference `SUPPLIER_PURCHASE`, `sourceId` represents Supplier ID, not purchase order ID.
- PACK or TIN cannot be converted into mass or volume without explicit per-material conversion metadata.
- Manual outbound adjustments and supplier returns have atomic nonnegative stock guards.
- Do not claim every stock-out path is protected unless the implementation proves it.

### 5.5 Production Management

Production management connects:

- ProductVariant
- Recipe versions
- Raw material inventory
- Production batches
- Actual material usage
- Finished goods movements

Production planning checks availability but does not deduct or reserve physical stock.

Production completion validates live stock and records actual material usage and finished goods output atomically.

Completion must be idempotent.

## 6. Recipe Version Architecture

A recipe belongs to a ProductVariant.

Recipe versioning follows the accepted draft and production-reference policy:

- A recipe version that has not been used by any production batch may be edited in place.
- Once a recipe version is referenced by a production batch, it becomes immutable.
- Any subsequent change to a production-referenced recipe must create a new recipe version.
- Existing production batches must retain the exact recipe version used during production.

This preserves the historical recipe used for production while allowing unused drafts to be refined without creating unnecessary versions.

### 6.1 Recipe Version Immutability

Recipe version immutability must be enforced at both application and database levels.

- Repository/application logic must prevent modification or deletion of recipe versions referenced by production batches.
- Database-level protection must prevent direct DAO or database operations from modifying or deleting production-referenced recipe versions and their associated recipe items.
- Unreferenced draft recipe versions may be updated in place.
- When a referenced recipe requires changes, create a new version.
- Existing production batches must retain their original recipe version reference.

The implementation and database protections must be verified through source inspection and tests. Documentation alone does not prove that these protections are implemented.


## 7. Production Data Flow

### Production planning

```text
Select ProductVariant
       |
       v
Select eligible recipe
       |
       v
Calculate required materials
       |
       v
Check material availability
       |
       v
Show planning result
```

Planning does not deduct or reserve physical stock.

### Production completion

```text
Production Batch
       |
       v
Validate batch state
       |
       v
Validate live raw material stock
       |
       v
Record actual material usage
       |
       v
Record finished goods output
       |
       v
Commit atomically
```

The operation must prevent partial stock updates.

Repeated completion requests must not duplicate material deductions or finished goods output.

## 8. Production Types

### READY_STOCK

READY_STOCK requires:

- Active product
- Active variant
- Eligible recipe

Archived products or variants must be rejected.

### MADE_TO_ORDER

MADE_TO_ORDER requires a valid existing order.

Do not create dummy orders.

Valid historical MADE_TO_ORDER batches may still be fulfilled under accepted historical rules.

Recipe-less historical MADE_TO_ORDER may use Manual Material Inputs through `ProductionMaterialUsageEntity`.

Actual quantities are required. Missing required inputs block completion except for explicitly supported and tested zero-material products.

## 9. Wastage Architecture

### Raw material wastage

Raw material wastage is allowed for IN_PROGRESS or COMPLETED batches.

### Finished goods wastage

Finished goods wastage is allowed only after a batch is COMPLETED.

The operation must validate available unreserved finished goods stock atomically.

### Total production loss

If total loss results in zero sellable output, do not falsely mark the batch COMPLETED when `actualUnitsProduced > 0` is required.

Record raw wastage, cancel the batch, and do not create false finished goods output.

## 10. Inventory and Production Audit References

`production_batch_id` is an audit association.

It must not be described as lot tracking unless the implementation contains actual lot-level tracking and stock allocation.

Reservations and physical stock must remain separate concepts.

## 11. Financial Data Architecture

Financial values use integer `Long` sen.

Examples:

| Amount | Stored value |
|---|---:|
| RM10.00 | 1000 |
| RM25.50 | 2550 |
| RM100.00 | 10000 |

Do not use `Double` as the source of truth for financial values.

Payment and refund records are sourced from `PaymentEntity`.

Do not duplicate `paidAmount` or `paymentStatus` as source-of-truth fields on `OrderEntity`.

## 12. Database Transactions

Operations that modify multiple related records must use appropriate database transactions.

Examples include:

- Production completion
- Raw material stock movements
- Finished goods movements
- Finished goods wastage
- Supplier returns
- Other operations that require atomic stock validation and recording

The implementation must ensure that a failed operation does not leave partial records or inconsistent balances.

## 13. Backup and Restore

Backup architecture has been discussed, but the owner reported that backup has no UI.

This is an open implementation and usability concern.

Inspect:

- Backup service
- Restore service
- File handling
- Database consistency
- Schema compatibility
- User interface
- Error handling

Do not claim backup and restore are fully usable unless the complete workflow has been verified.

Cloud backup requires owner approval.

## 14. Android Build and Signing

The debug keystore was reported as absent from the repository.

Inspect:

- Gradle signing configuration
- Debug signing defaults
- Local Android SDK setup
- Build variants
- APK output configuration

Do not assume that the missing keystore blocks a debug build. Verify the actual build configuration.

## 15. Schema Export and Migration

The Room schema export file `4.json` was reported as not committed.

Verify:

- Actual schema export directory
- Room configuration
- Current database version
- Available exported schema files
- Migration history
- Repository tracking status

Do not fabricate a schema export or claim migration safety without evidence.

## 16. Testing Architecture

Testing must cover relevant layers and business operations.

Priority areas include:

- Entity and database constraints
- DAO queries
- Repository operations
- Database transactions
- Inventory ledger calculations
- Nonnegative stock guards
- Recipe version immutability
- Production completion
- Idempotency
- Wastage handling
- Migration behavior

Historical reported test results are not proof of the current repository's status.

Refer to `TESTING.md` for the test procedure.

## 17. Architecture Change Control

Before changing architecture:

1. Explain the reason.
2. Identify affected layers.
3. Identify database impact.
4. Identify data migration impact.
5. Identify business-rule impact.
6. Identify testing requirements.
7. Obtain owner approval.

Do not replace existing architecture simply because another pattern is preferred.

## 18. Verification Status

This document records the accepted architectural direction and known audit concerns.

It is not a substitute for source-code inspection.

Every implementation claim must be verified against the actual repository, build output, or test output.