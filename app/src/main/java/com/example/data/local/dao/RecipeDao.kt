package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.RecipeEntity
import com.example.data.local.entity.RecipeItemEntity
import com.example.data.local.entity.RecipeVersionEntity
import com.example.data.local.model.RecipeVersionWithItems
import com.example.data.local.model.RecipeWithVersions
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {
  @Transaction
  @Query("SELECT * FROM recipes WHERE product_variant_id = :variantId AND is_active = 1 ORDER BY name ASC")
  fun observeRecipesForVariant(variantId: Long): Flow<List<RecipeWithVersions>>

  @Transaction
  @Query("SELECT * FROM recipes WHERE product_variant_id = :variantId ORDER BY is_active DESC, LOWER(name) ASC, id ASC")
  fun observeRecipesForVariantIncludingArchived(variantId: Long): Flow<List<RecipeWithVersions>>

  @Transaction
  @Query("SELECT * FROM recipes WHERE is_active = 1 ORDER BY name ASC")
  fun observeAllActiveRecipes(): Flow<List<RecipeWithVersions>>

  @Transaction
  @Query("SELECT * FROM recipes ORDER BY is_active DESC, LOWER(name) ASC, id ASC")
  fun observeAllRecipesWithVersions(): Flow<List<RecipeWithVersions>>

  @Transaction
  @Query("SELECT * FROM recipes WHERE id = :recipeId")
  fun observeRecipeWithVersions(recipeId: Long): Flow<RecipeWithVersions?>

  @Transaction
  @Query("SELECT * FROM recipes WHERE id = :recipeId")
  suspend fun getRecipeWithVersions(recipeId: Long): RecipeWithVersions?

  @Query("SELECT COUNT(*) FROM recipes WHERE is_active = 1")
  fun observeActiveRecipeCount(): Flow<Int>

  @Query("SELECT * FROM recipes WHERE id = :recipeId")
  suspend fun getRecipeById(recipeId: Long): RecipeEntity?

  @Query("SELECT COALESCE(MAX(version_number), 0) FROM recipe_versions WHERE recipe_id = :recipeId")
  suspend fun getMaxVersionNumber(recipeId: Long): Int

  @Transaction
  @Query("SELECT * FROM recipe_versions WHERE id = :versionId")
  suspend fun getRecipeVersionWithItems(versionId: Long): RecipeVersionWithItems?

  @Transaction
  @Query("SELECT * FROM recipe_versions WHERE recipe_id = :recipeId AND is_current = 1 LIMIT 1")
  suspend fun getCurrentVersionWithItems(recipeId: Long): RecipeVersionWithItems?

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertRecipe(recipe: RecipeEntity): Long

  @Update
  suspend fun updateRecipe(recipe: RecipeEntity)

  @Update
  suspend fun updateRecipeVersion(version: RecipeVersionEntity)

  @Query("UPDATE recipes SET is_active = :isActive, updated_at = :updatedAt WHERE id = :recipeId")
  suspend fun setRecipeActive(recipeId: Long, isActive: Boolean, updatedAt: Long)

  @Query("UPDATE recipe_versions SET is_current = 0 WHERE recipe_id = :recipeId AND is_current = 1")
  suspend fun clearCurrentVersion(recipeId: Long)

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertRecipeVersion(version: RecipeVersionEntity): Long

  @Insert(onConflict = OnConflictStrategy.ABORT)
  suspend fun insertRecipeItems(items: List<RecipeItemEntity>): List<Long>

  @Query("DELETE FROM recipe_items WHERE recipe_version_id = :versionId")
  suspend fun deleteRecipeItemsForVersion(versionId: Long)
}
