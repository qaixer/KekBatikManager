package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.KekBatikDatabase
import com.example.data.local.dao.InventoryDao
import com.example.data.local.dao.RecipeDao
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RecipeItemEntity
import com.example.data.local.entity.RecipeVersionEntity
import com.example.data.local.model.RecipeWithVersions
import com.example.domain.model.MeasurementUnit
import kotlinx.coroutines.flow.Flow

data class RecipeIngredientDraft(
  val rawMaterialId: Long,
  val quantityRequiredBase: Long,
  val displayUnit: MeasurementUnit,
  val notes: String? = null,
)

class RecipeRepository(
  private val database: KekBatikDatabase,
  private val recipeDao: RecipeDao,
  private val inventoryDao: InventoryDao,
) {
  fun observeAllActiveRecipes(): Flow<List<RecipeWithVersions>> =
    recipeDao.observeAllActiveRecipes()

  fun observeRecipesForVariant(variantId: Long): Flow<List<RecipeWithVersions>> =
    recipeDao.observeRecipesForVariant(variantId)

  fun observeActiveRecipeCount(): Flow<Int> = recipeDao.observeActiveRecipeCount()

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
      require(name.isNotBlank()) { "Recipe name is required" }
      require(yieldUnits > 0) { "Yield units must be > 0" }
      require(items.isNotEmpty()) { "Recipe must contain at least one ingredient" }

      val recipeId =
        recipeDao.insertRecipe(
          RecipeEntity(
            productVariantId = productVariantId,
            name = name.trim(),
            description = description?.trim()?.takeIf { it.isNotEmpty() },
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
            instructions = instructions?.trim()?.takeIf { it.isNotEmpty() },
            isCurrent = true,
            createdAt = nowEpochMs,
          )
        )

      val entities =
        items.map { draft ->
          require(draft.quantityRequiredBase > 0L) { "Ingredient quantity must be > 0" }
          val material =
            inventoryDao.getRawMaterialById(draft.rawMaterialId)
              ?: throw IllegalArgumentException("Raw material ${draft.rawMaterialId} not found")
          require(draft.displayUnit.dimension == material.dimension) {
            "Recipe ingredient unit ${draft.displayUnit.symbol} incompatible with '${material.name}' (${material.dimension})"
          }
          RecipeItemEntity(
            recipeVersionId = versionId,
            rawMaterialId = draft.rawMaterialId,
            quantityRequiredBase = draft.quantityRequiredBase,
            displayUnit = draft.displayUnit,
            notes = draft.notes,
          )
        }
      recipeDao.insertRecipeItems(entities)
      recipeId
    }
}
