package com.example.diplom.ui.recipe

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.diplom.data.gigachat.GigaChatRepository
import com.example.diplom.data.gigachat.Recipe
import kotlinx.coroutines.launch

class RecipeViewModel : ViewModel() {
    
    private val repository = GigaChatRepository()
    
    private val _state = MutableLiveData<RecipeUiState>(RecipeUiState.Idle)
    val state: LiveData<RecipeUiState> = _state
    
    fun generate(
        ingredients: List<String>,
        mealType: String,
        cuisine: String,
        maxTime: Int,
        servings: Int,
        dietary: List<String>,
        allergens: List<String>
    ) {
        _state.value = RecipeUiState.Loading
        viewModelScope.launch {
            try {
                val recipe = repository.generateRecipe(
                    ingredients, mealType, cuisine,
                    maxTime, servings, dietary, allergens
                )
                _state.value = RecipeUiState.Success(recipe)
            } catch (e: Exception) {
                _state.value = RecipeUiState.Error(
                    e.message ?: "Не удалось сгенерировать рецепт"
                )
            }
        }
    }
}

sealed class RecipeUiState {
    object Idle : RecipeUiState()
    object Loading : RecipeUiState()
    data class Success(val recipe: Recipe) : RecipeUiState()
    data class Error(val message: String) : RecipeUiState()
}
