package com.example.diplom.ui.post

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.diplom.data.gigachat.Recipe
import com.example.diplom.data.local.AppDatabase
import com.example.diplom.data.repository.RecipeRepository
import com.example.diplom.databinding.ActivitySelectRecipeBinding
import com.example.diplom.ui.feed.RecipeCardAdapter
import com.google.gson.Gson
import kotlinx.coroutines.launch

class SelectRecipeActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivitySelectRecipeBinding
    private lateinit var adapter: RecipeCardAdapter
    private lateinit var recipeRepository: RecipeRepository
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySelectRecipeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        val database = AppDatabase.getDatabase(this)
        recipeRepository = RecipeRepository(database.recipeDao())
        
        setupToolbar()
        setupRecyclerView()
        loadRecipes()
    }
    
    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }
    
    private fun setupRecyclerView() {
        adapter = RecipeCardAdapter(
            onRecipeClick = { recipeEntity ->
                // Конвертируем RecipeEntity в Recipe
                val gson = Gson()
                
                // Парсим ингредиенты из JSON
                val ingredients = try {
                    gson.fromJson(
                        recipeEntity.ingredientsJson,
                        Array<com.example.diplom.data.gigachat.RecipeIngredient>::class.java
                    ).toList()
                } catch (e: Exception) {
                    emptyList()
                }
                
                val recipe = com.example.diplom.data.gigachat.Recipe(
                    title = recipeEntity.title,
                    description = recipeEntity.description,
                    cookTime = recipeEntity.cookTime,
                    servings = recipeEntity.servings,
                    cuisine = recipeEntity.cuisine,
                    mealType = recipeEntity.mealType,
                    tags = recipeEntity.tags,
                    ingredients = ingredients,
                    steps = recipeEntity.steps,
                    imageUrl = recipeEntity.imageUrl
                )
                
                // Возвращаем выбранный рецепт
                val recipeJson = gson.toJson(recipe)
                val resultIntent = Intent().apply {
                    putExtra("recipe_json", recipeJson)
                }
                setResult(Activity.RESULT_OK, resultIntent)
                finish()
            },
            onFavoriteClick = { /* Не используется */ },
            onPinClick = { /* Не используется */ },
            onDeleteClick = { /* Не используется */ },
            isSavedChecker = { false }
        )
        
        binding.rvRecipes.layoutManager = LinearLayoutManager(this)
        binding.rvRecipes.adapter = adapter
    }
    
    private fun loadRecipes() {
        lifecycleScope.launch {
            recipeRepository.getAllRecipes().collect { recipes ->
                if (recipes.isEmpty()) {
                    binding.tvEmptyState.visibility = View.VISIBLE
                    binding.rvRecipes.visibility = View.GONE
                } else {
                    binding.tvEmptyState.visibility = View.GONE
                    binding.rvRecipes.visibility = View.VISIBLE
                    adapter.submitList(recipes)
                }
            }
        }
    }
}
