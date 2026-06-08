package com.example.diplom.data.repository

import com.example.diplom.data.gigachat.Recipe
import com.example.diplom.data.local.dao.RecipeDao
import com.example.diplom.data.local.entity.RecipeEntity
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class RecipeRepository(private val recipeDao: RecipeDao) {
    
    private val gson = Gson()
    
    fun getAllRecipes(): Flow<List<RecipeEntity>> {
        return recipeDao.getAllRecipes()
    }
    
    fun getFavoriteRecipes(): Flow<List<RecipeEntity>> {
        return recipeDao.getFavoriteRecipes()
    }
    
    fun getRecipesByMealType(mealType: String): Flow<List<RecipeEntity>> {
        return recipeDao.getRecipesByMealType(mealType)
    }
    
    suspend fun getRecipeById(id: Int): RecipeEntity? = withContext(Dispatchers.IO) {
        recipeDao.getRecipeById(id)
    }
    
    suspend fun saveRecipe(recipe: Recipe): Result<Long> = withContext(Dispatchers.IO) {
        try {
            android.util.Log.d("RecipeRepository", "Saving recipe: ${recipe.title}, imageUrl: ${recipe.imageUrl}")
            val entity = RecipeEntity(
                title = recipe.title,
                description = recipe.description,
                cookTime = recipe.cookTime,
                servings = recipe.servings,
                cuisine = recipe.cuisine,
                mealType = recipe.mealType,
                tags = recipe.tags,
                ingredientsJson = gson.toJson(recipe.ingredients),
                steps = recipe.steps,
                imageUrl = recipe.imageUrl
            )
            val id = recipeDao.insertRecipe(entity)
            android.util.Log.d("RecipeRepository", "Recipe saved with id: $id")
            Result.success(id)
        } catch (e: Exception) {
            android.util.Log.e("RecipeRepository", "Error saving recipe", e)
            Result.failure(e)
        }
    }
    
    suspend fun deleteRecipe(recipe: RecipeEntity): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            recipeDao.deleteRecipe(recipe)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun toggleFavorite(id: Int, isFavorite: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            recipeDao.updateFavoriteStatus(id, isFavorite)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun togglePinned(id: Int, isPinned: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            recipeDao.updatePinnedStatus(id, isPinned)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
