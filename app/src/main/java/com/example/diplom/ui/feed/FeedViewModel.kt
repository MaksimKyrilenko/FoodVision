package com.example.diplom.ui.feed

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.viewModelScope
import com.example.diplom.data.local.AppDatabase
import com.example.diplom.data.local.entity.SavedRecipeEntity
import kotlinx.coroutines.launch

class FeedViewModel(application: Application) : AndroidViewModel(application) {
    
    private val savedRecipeDao = AppDatabase.getDatabase(application).savedRecipeDao()
    
    val savedRecipes: LiveData<List<SavedRecipeEntity>> = savedRecipeDao.getAllSavedRecipes()
    
    fun saveRecipe(recipe: SavedRecipeEntity) {
        viewModelScope.launch {
            savedRecipeDao.insertRecipe(recipe)
        }
    }
    
    fun unsaveRecipe(recipeId: String) {
        viewModelScope.launch {
            savedRecipeDao.deleteRecipeById(recipeId)
        }
    }
    
    fun togglePin(recipeId: String, isPinned: Boolean) {
        viewModelScope.launch {
            savedRecipeDao.updatePinStatus(recipeId, isPinned)
        }
    }
    
    suspend fun isRecipeSaved(recipeId: String): Boolean {
        return savedRecipeDao.isRecipeSaved(recipeId)
    }
}
