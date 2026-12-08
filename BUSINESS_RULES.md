# BUSINESS_RULES.md

# Kek Batik Manager — Accepted Business Rules

## 1. Purpose

This document records the accepted business rules for Kek Batik Manager.

These rules define expected business behavior and data integrity requirements.

They must not be changed without explicit approval from the project owner.

When implementation differs from these rules, investigate and report the discrepancy. Do not silently change either the implementation or the accepted rules.

## 2. Financial Rules

### 2.1 Money representation

All financial values must be stored as integer `Long` sen.

Examples:

| Amount | Stored value |
|---|---:|
| RM10.00 | 1000 |
| RM25.50 | 2550 |
| RM100.00 | 10000 |

Do not use `Double` as the source of truth for stored financial amounts.

### 2.2 Payment source of truth

Payment and refund records are sourced from `PaymentEntity`.

Do not duplicate payment source-of-truth fields such as `paidAmount` or `paymentStatus` on `OrderEntity`.

Payment-related totals and status must be derived consistently from the payment records and applicable business logic.

## 3. Product Rules

### 3.1 Product and Product Variant

Product represents the main product identity.

ProductVariant represents a specific variation of a product.

Recipes belong to ProductVariant.

### 3.2 Variant name uniqueness

Variant names must be unique within the same product.

Comparison must be:

- Case-insensitive
- Trimmed of surrounding whitespace

Two variants under different products may have the same name.

### 3.3 SKU

- SKU is optional.
- If supplied, SKU must be globally unique.

### 3.4 Selling price

Product variant price must be greater than RM0.

### 3.5 Archiving

When a product is archived:

- Its active variants are archived.

When a product is restored:

- Its variants are not automatically restored.

The owner must explicitly restore individual variants where appropriate.

## 4. Customer Rules

### 4.1 Phone number format

New customer phone numbers use E.164 format.

Default country code is `+60`.

### 4.2 Legacy data

Existing customer records with NULL or unparseable phone numbers must be preserved.

Do not invent placeholder numbers to satisfy validation.

### 4.3 Duplicate detection

Duplicate customer detection warns the user.

It must not automatically merge customer records.

### 4.4 WhatsApp behavior

WhatsApp initially copies the customer's primary phone number.

After manual editing, the WhatsApp number becomes independent from the primary phone number.

WhatsApp integration uses Android `ACTION_VIEW` with prefilled content.

The application must not automatically send WhatsApp messages.

## 5. Supplier Rules

### 5.1 Phone number format

New supplier phone numbers use E.164 format.

Default country code is `+60`.

### 5.2 Legacy data

Existing supplier records with NULL or unparseable phone numbers must be preserved.

Do not create fake placeholder numbers.

### 5.3 Duplicate detection

Duplicate supplier detection warns the user.

It must not automatically merge supplier records.

### 5.4 Supplier-to-material relationship

Supplier-to-material relationship is represented by:

`raw_materials.default_supplier_id`

The relationship is read-only from the supplier-management perspective.

Do not introduce a supplier-material junction table without owner approval.

### 5.5 Scope boundary

The accepted scope does not include:

- Procurement management
- Purchase orders
- Supplier invoices
- Supplier payments

Do not introduce these modules without explicit owner approval.

## 6. Raw Material Inventory Rules

### 6.1 Stock source of truth

Raw material stock is ledger-derived.

The stock balance must be derived from raw material movement records rather than treated as an independently editable source of truth.

### 6.2 Supplier returns

Supplier return movement type:

`SUPPLIER_RETURN_OUT`

For the generic source reference:

`SUPPLIER_PURCHASE`

The associated `sourceId` represents the Supplier ID, not a purchase order ID.

Do not reinterpret this field as a purchase order reference.

### 6.3 Unit conversion

PACK and TIN units cannot automatically convert to mass or volume.

Conversion requires explicit per-material conversion metadata.

Do not assume that every PACK or TIN contains the same quantity.

### 6.4 Nonnegative stock guards

Manual outbound adjustments and supplier returns have atomic nonnegative stock guards.

Do not claim all stock-out paths are protected unless the implementation has been inspected and verified.

### 6.5 Ledger integrity

Stock movements must be recorded accurately.

Do not simulate a stock movement by directly changing a calculated stock balance.

Operations that require stock validation and movement recording must be atomic where applicable.

## 7. Finished Goods Inventory Rules

Finished goods stock is derived from:

`FinishedGoodsMovements`

Do not treat reservations as physical stock.

Physical finished goods stock and reserved quantities are separate concepts.

Finished goods wastage must validate available unreserved stock atomically.

## 8. Recipe Rules

### 8.1 Recipe ownership

A recipe belongs to ProductVariant, not merely to the parent Product.

Different variants may have different recipes.

### 8.2 Recipe Versioning Policy

1. A recipe version that has not been used by any production batch may be edited in place.
2. Once a recipe version has been referenced by a production batch, that recipe version becomes immutable.
3. Any subsequent changes to a production-referenced recipe must create a new recipe version.
4. Historical production batches must continue referencing the exact recipe version used during production.
5. Production-referenced recipe versions and their recipe items must not be updated or deleted.

### 8.3 Enforcement and draft behavior

Recipe version immutability must be enforced at both application and database levels.

- Repository/application logic must prevent modification or deletion of recipe versions referenced by production batches.
- Database-level protection must prevent direct DAO or database operations from modifying or deleting production-referenced recipe versions and their associated recipe items.
- Unreferenced draft recipe versions may be updated in place.
- When a referenced recipe requires changes, create a new version.

The implementation must be inspected and tested to verify these protections. Do not claim the issue is fixed without source-code and test evidence.

## 9. Production Planning Rules

Production planning checks material availability.

Planning does not deduct physical raw material stock.

Planning does not reserve physical raw material stock.

A planning result is not proof that the material will still be available at completion time.

Production completion must validate live stock again.

## 10. Production Batch Rules

### 10.1 Production completion

Production completion must:

1. Validate the production batch state.
2. Validate current raw material stock.
3. Record actual material usage.
4. Record finished goods output.
5. Execute related database changes atomically.
6. Prevent duplicate effects when the completion operation is repeated.

Completion must be idempotent.

### 10.2 READY_STOCK

READY_STOCK must reject:

- Archived products
- Archived variants

READY_STOCK requires an eligible recipe.

### 10.3 MADE_TO_ORDER

MADE_TO_ORDER requires a valid existing order.

Do not create dummy orders to bypass validation.

Valid historical MADE_TO_ORDER batches may still be fulfilled under the accepted historical rules.

### 10.4 Recipe-less historical MADE_TO_ORDER

Recipe-less historical MADE_TO_ORDER may use Manual Material Inputs through:

`ProductionMaterialUsageEntity`

Actual material quantities are required.

Missing required inputs block completion except for explicitly supported and tested zero-material products.

Do not silently treat missing material usage as zero.

## 11. Production Wastage Rules

### 11.1 Raw material wastage

Raw material wastage is allowed for batches in:

- IN_PROGRESS
- COMPLETED

The operation must preserve inventory ledger integrity.

### 11.2 Finished goods wastage

Finished goods wastage is allowed only after production is COMPLETED.

It must validate available unreserved finished goods stock atomically.

### 11.3 Total loss and zero sellable output

If production results in total loss and zero sellable output:

- Do not create false finished goods output.
- Record the applicable raw material wastage.
- Cancel the batch.
- Do not falsely mark the batch COMPLETED when `actualUnitsProduced > 0` is required.

The application must not report production output that was never actually produced.

## 12. Production Batch Audit Association

`production_batch_id` is an audit association.

It does not automatically mean the system supports lot tracking.

Do not describe production batches as traceable inventory lots unless actual lot-level tracking and stock allocation are implemented.

## 13. Reservation Rules

Reservations are separate from physical stock.

A reservation must not be treated as a physical stock movement.

Available stock calculations must respect the distinction between:

- Physical stock
- Reserved stock
- Available unreserved stock

Do not deduct physical stock merely because an item is reserved.

## 14. Database and Transaction Rules

Operations involving multiple related records must preserve atomicity.

Examples:

- Production completion
- Raw material movement recording
- Finished goods movement recording
- Supplier returns
- Finished goods wastage

A failed operation must not leave partial stock changes or inconsistent records.

Preserve:

- Foreign key constraints
- Unique indexes
- Database indexes
- SQLite triggers
- Historical ledger records

Do not use destructive migration as a shortcut.

## 15. Data Preservation Rules

- Do not delete historical payment records casually.
- Do not delete historical inventory movements casually.
- Preserve legacy customer and supplier phone values.
- Do not automatically merge duplicate records.
- Do not overwrite historical recipe versions referenced by production.
- Do not fabricate missing business data.
- Do not create fake placeholder records to satisfy validation.

## 16. Scope Boundary

Accepted Phase 2 modules:

1. Product & Product Variant Management
2. Customer Management
3. Supplier Management
4. Raw Material Inventory Management
5. Production Management & Variant Recipe Versioning

Module 6 has not been defined or approved.

The following are not automatically included in the accepted scope:

- Procurement
- Purchase order management
- Supplier invoice management
- Supplier payment management
- Cloud synchronization
- Mandatory cloud backup
- Multi-device synchronization
- Lot-level inventory tracking

Any expansion requires explicit owner approval.

## 17. Rule Change Procedure

When a requested feature appears to conflict with an accepted rule:

1. Identify the conflicting rule.
2. Explain the conflict.
3. Identify affected entities, DAOs, repositories, and screens.
4. Explain data integrity and migration risks.
5. Propose the smallest safe change.
6. Obtain owner approval before implementation.

Do not silently reinterpret accepted business behavior.

## 18. Verification Notice

This document records accepted business rules and known implementation concerns.

It does not prove that the current source code complies with every rule.

Implementation compliance must be verified through source inspection and appropriate tests.