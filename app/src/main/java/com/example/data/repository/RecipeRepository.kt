package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.KekBatikDatabase
import com.example.data.local.dao.InventoryDao
import com.example.data.local.dao.ProductDao
import com.example.data.local.dao.ProductionDao
import com.example.data.local.dao.RecipeDao
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RecipeItemEntity
import com.example.data.local.entity.RecipeVersionEntity
import com.example.data.local.model.RecipeVersionBatchCount
import com.example.data.local.model.RecipeWithVersions
import com.example.domain.model.MeasurementUnit
import com.example.domain.validation.RecipeValidationException
import com.example.domain.validation.RecipeValidationField
import com.example.domain.validation.RecipeValidationResult
import com.example.domain.validation.RecipeValidator
import kotlinx.coroutines.flow.Flow

data class RecipeIngredientDraft(
  val rawMaterialId: Long,
  val quantityRequiredBase: Long,
  val displayUnit: MeasurementUnit,
  val notes: String? = null,
)

data class RecipeRevisionResult(
  val recipeId: Long,
  val versionId: Long,
  val versionNumber: Int,
  val createdNewVersion: Boolean,
)

class RecipeRepository(
  private val database: KekBatikDatabase,
  private val recipeDao: RecipeDao,
  private val inventoryDao: InventoryDao,
  private val productDao: ProductDao = database.productDao(),
  private val productionDao: ProductionDao = database.productionDao(),
) {
  fun observeAllActiveRecipes(): Flow<List<RecipeWithVersions>> =
    recipeDao.observeAllActiveRecipes()

  fun observeAllRecipes(): Flow<List<RecipeWithVersions>> =
    recipeDao.observeAllRecipesWithVersions()

  fun observeRecipesForVariant(variantId: Long): Flow<List<RecipeWithVersions>> =
    recipeDao.observeRecipesForVariant(variantId)

  fun observeRecipesForVariantIncludingArchived(variantId: Long): Flow<List<RecipeWithVersions>> =
    recipeDao.observeRecipesForVariantIncludingArchived(variantId)

  fun observeRecipe(recipeId: Long): Flow<RecipeWithVersions?> =
    recipeDao.observeRecipeWithVersions(recipeId)

  fun observeActiveRecipeCount(): Flow<Int> = recipeDao.observeActiveRecipeCount()

  fun observeBatchCountsForRecipe(recipeId: Long): Flow<List<RecipeVersionBatchCount>> =
    productionDao.observeBatchCountsForRecipeVersions(recipeId)

  suspend fun getRecipeWithVersions(recipeId: Long): RecipeWithVersions? =
    recipeDao.getRecipeWithVersions(recipeId)

  suspend fun countBatchesReferencingVersion(recipeVersionId: Long): Int =
    productionDao.countBatchesReferencingRecipeVersion(recipeVersionId)

  suspend fun createRecipeWithInitialVersion(
    productVariantId: Long,
    name: String,
    description: String?,
    yieldUnits: Int,
    yieldWeightGrams: Int?,
    instructions: String?,
    items: List<RecipeIngredientDraft>,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Long =
    database.withTransaction {
      val validName =
        when (val r = RecipeValidator.validateName(name)) {
          is RecipeValidationResult.Valid -> r.value
          is RecipeValidationResult.Invalid -> throw RecipeValidationException(r.field, r.message)
        }
      if (yieldUnits <= 0) {
        throw RecipeValidationException(
          RecipeValidationField.YIELD_UNITS,
          RecipeValidator.ERROR_YIELD_UNITS_INVALID,
        )
      }
      if (yieldWeightGrams != null && yieldWeightGrams <= 0) {
        throw RecipeValidationException(
          RecipeValidationField.YIELD_WEIGHT,
          RecipeValidator.ERROR_YIELD_WEIGHT_INVALID,
        )
      }

      val variant =
        productDao.getVariantById(productVariantId)
          ?: throw RecipeValidationException(
            RecipeValidationField.VARIANT,
            "Product variant $productVariantId not found",
          )
      val product =
        productDao.getProductById(variant.productId)
          ?: throw RecipeValidationException(
            RecipeValidationField.VARIANT,
            "Product ${variant.productId} not found",
          )
      if (!product.isActive || !variant.isActive) {
        throw RecipeValidationException(
          RecipeValidationField.VARIANT,
          "Cannot create recipe for an archived product or variant",
        )
      }

      val validatedItems = validateIngredientDrafts(items)

      val recipeId =
        recipeDao.insertRecipe(
          RecipeEntity(
            productVariantId = productVariantId,
            name = validName,
            description = RecipeValidator.normalizeOptionalText(description),
            isActive = true,
            createdAt = nowEpochMs,
            updatedAt = nowEpochMs,
          )
        )

      val versionId =
        recipeDao.insertRecipeVersion(
          RecipeVersionEntity(
            recipeId = recipeId,
            versionNumber = 1,
            yieldUnits = yieldUnits,
            yieldWeightGrams = yieldWeightGrams,
            instructions = RecipeValidator.normalizeOptionalText(instructions),
            isCurrent = true,
            createdAt = nowEpochMs,
          )
        )

      recipeDao.insertRecipeItems(
        validatedItems.map { draft ->
          RecipeItemEntity(
            recipeVersionId = versionId,
            rawMaterialId = draft.rawMaterialId,
            quantityRequiredBase = draft.quantityRequiredBase,
            displayUnit = draft.displayUnit,
            notes = RecipeValidator.normalizeOptionalText(draft.notes),
          )
        }
      )
      recipeId
    }

  /**
   * Saves edits to an existing recipe while preserving strict version immutability:
   * - If the current version is referenced by ANY production batch, NEVER mutates that version
   *   or its items; atomically clears `isCurrent` and publishes a new version (`max + 1`).
   * - If the current version has 0 referencing batches and [forceNewVersion] is false, updates
   *   the unreferenced draft version in place.
   * - Never alters `productVariantId`.
   */
  suspend fun saveRecipeRevision(
    recipeId: Long,
    name: String,
    description: String?,
    yieldUnits: Int,
    yieldWeightGrams: Int?,
    instructions: String?,
    items: List<RecipeIngredientDraft>,
    forceNewVersion: Boolean = false,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): RecipeRevisionResult =
    database.withTransaction {
      val existingRecipe =
        recipeDao.getRecipeById(recipeId)
          ?: throw RecipeValidationException(
            RecipeValidationField.GENERAL,
            "Recipe $recipeId not found",
          )
      val currentVersionWithItems =
        recipeDao.getCurrentVersionWithItems(recipeId)
          ?: throw RecipeValidationException(
            RecipeValidationField.GENERAL,
            "Recipe $recipeId has no current version",
          )

      val validName =
        when (val r = RecipeValidator.validateName(name)) {
          is RecipeValidationResult.Valid -> r.value
          is RecipeValidationResult.Invalid -> throw RecipeValidationException(r.field, r.message)
        }
      if (yieldUnits <= 0) {
        throw RecipeValidationException(
          RecipeValidationField.YIELD_UNITS,
          RecipeValidator.ERROR_YIELD_UNITS_INVALID,
        )
      }
      if (yieldWeightGrams != null && yieldWeightGrams <= 0) {
        throw RecipeValidationException(
          RecipeValidationField.YIELD_WEIGHT,
          RecipeValidator.ERROR_YIELD_WEIGHT_INVALID,
        )
      }

      val validatedItems = validateIngredientDrafts(items)

      // Update recipe metadata only (productVariantId remains strictly immutable)
      recipeDao.updateRecipe(
        existingRecipe.copy(
          name = validName,
          description = RecipeValidator.normalizeOptionalText(description),
          updatedAt = nowEpochMs,
        )
      )

      val currentVersion = currentVersionWithItems.version
      val referencingBatches =
        productionDao.countBatchesReferencingRecipeVersion(currentVersion.id)

      if (referencingBatches > 0 || forceNewVersion) {
        // Historical version is locked (or caller requested a new version): publish vN+1 atomically
        recipeDao.clearCurrentVersion(recipeId)
        val nextVersionNumber = recipeDao.getMaxVersionNumber(recipeId) + 1
        val newVersionId =
          recipeDao.insertRecipeVersion(
            RecipeVersionEntity(
              recipeId = recipeId,
              versionNumber = nextVersionNumber,
              yieldUnits = yieldUnits,
              yieldWeightGrams = yieldWeightGrams,
              instructions = RecipeValidator.normalizeOptionalText(instructions),
              isCurrent = true,
              createdAt = nowEpochMs,
            )
          )
        recipeDao.insertRecipeItems(
          validatedItems.map { draft ->
            RecipeItemEntity(
              recipeVersionId = newVersionId,
              rawMaterialId = draft.rawMaterialId,
              quantityRequiredBase = draft.quantityRequiredBase,
              displayUnit = draft.displayUnit,
              notes = RecipeValidator.normalizeOptionalText(draft.notes),
            )
          }
        )
        RecipeRevisionResult(
          recipeId = recipeId,
          versionId = newVersionId,
          versionNumber = nextVersionNumber,
          createdNewVersion = true,
        )
      } else {
        // Unreferenced draft version: safe to update in place inside this transaction
        recipeDao.updateRecipeVersion(
          currentVersion.copy(
            yieldUnits = yieldUnits,
            yieldWeightGrams = yieldWeightGrams,
            instructions = RecipeValidator.normalizeOptionalText(instructions),
          )
        )
        recipeDao.deleteRecipeItemsForVersion(currentVersion.id)
        recipeDao.insertRecipeItems(
          validatedItems.map { draft ->
            RecipeItemEntity(
              recipeVersionId = currentVersion.id,
              rawMaterialId = draft.rawMaterialId,
              quantityRequiredBase = draft.quantityRequiredBase,
              displayUnit = draft.displayUnit,
              notes = RecipeValidator.normalizeOptionalText(draft.notes),
            )
          }
        )
        RecipeRevisionResult(
          recipeId = recipeId,
          versionId = currentVersion.id,
          versionNumber = currentVersion.versionNumber,
          createdNewVersion = false,
        )
      }
    }

  suspend fun archiveRecipe(
    recipeId: Long,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    setRecipeActive(recipeId = recipeId, isActive = false, nowEpochMs = nowEpochMs)
  }

  suspend fun restoreRecipe(
    recipeId: Long,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    setRecipeActive(recipeId = recipeId, isActive = true, nowEpochMs = nowEpochMs)
  }

  suspend fun setRecipeActive(
    recipeId: Long,
    isActive: Boolean,
    nowEpochMs: Long = System.currentTimeMillis(),
  ) {
    val existing =
      recipeDao.getRecipeById(recipeId)
        ?: throw IllegalArgumentException("Recipe $recipeId not found")
    if (existing.isActive == isActive) return
    recipeDao.setRecipeActive(recipeId = recipeId, isActive = isActive, updatedAt = nowEpochMs)
  }

  private suspend fun validateIngredientDrafts(
    items: List<RecipeIngredientDraft>
  ): List<RecipeIngredientDraft> {
    when (val dupCheck = RecipeValidator.validateNoDuplicateMaterials(items.map { it.rawMaterialId })) {
      is RecipeValidationResult.Valid -> Unit
      is RecipeValidationResult.Invalid ->
        throw RecipeValidationException(dupCheck.field, dupCheck.message)
    }
    for (draft in items) {
      if (draft.quantityRequiredBase <= 0L) {
        throw RecipeValidationException(
          RecipeValidationField.INGREDIENTS,
          RecipeValidator.ERROR_INGREDIENT_QTY_INVALID,
        )
      }
      val material =
        inventoryDao.getRawMaterialById(draft.rawMaterialId)
          ?: throw IllegalArgumentException("Raw material ${draft.rawMaterialId} not found")
      if (draft.displayUnit.dimension != material.dimension) {
        throw RecipeValidationException(
          RecipeValidationField.INGREDIENTS,
          "Recipe ingredient unit ${draft.displayUnit.symbol} incompatible with '${material.name}' (${material.dimension})",
        )
      }
    }
    return items
  }
}
