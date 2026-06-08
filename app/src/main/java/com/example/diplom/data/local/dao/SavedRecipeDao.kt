package com.example.diplom.data.local.dao

import androidx.lifecycle.LiveData
import androidx.room.*
import com.example.diplom.data.local.entity.SavedRecipeEntity

@Dao
interface SavedRecipeDao {
    
    @Query("SELECT * FROM saved_recipes ORDER BY isPinned DESC, savedAt DESC")
    fun getAllSavedRecipes(): LiveData<List<SavedRecipeEntity>>
    
    @Query("SELECT * FROM saved_recipes WHERE recipeId = :recipeId LIMIT 1")
    suspend fun getRecipeById(recipeId: String): SavedRecipeEntity?
    
    @Query("SELECT EXISTS(SELECT 1 FROM saved_recipes WHERE recipeId = :recipeId)")
    suspend fun isRecipeSaved(recipeId: String): Boolean
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipe(recipe: SavedRecipeEntity)
    
    @Delete
    suspend fun deleteRecipe(recipe: SavedRecipeEntity)
    
    @Query("DELETE FROM saved_recipes WHERE recipeId = :recipeId")
    suspend fun deleteRecipeById(recipeId: String)
    
    @Query("UPDATE saved_recipes SET isPinned = :isPinned WHERE recipeId = :recipeId")
    suspend fun updatePinStatus(recipeId: String, isPinned: Boolean)
}
