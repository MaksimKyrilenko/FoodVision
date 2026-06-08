package com.example.diplom.ui.recipe

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.diplom.R
import com.example.diplom.data.local.AppDatabase
import com.example.diplom.databinding.ActivityGenerateRecipeBinding
import com.example.diplom.ui.fridge.FridgeSharedViewModel
import com.google.android.material.snackbar.Snackbar
import com.google.gson.Gson
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class GenerateRecipeActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityGenerateRecipeBinding
    private lateinit var viewModel: RecipeViewModel
    private lateinit var fridgeViewModel: FridgeSharedViewModel
    private lateinit var ingredientAdapter: com.example.diplom.ui.recipes.IngredientSelectionAdapter
    private var servings = 2
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGenerateRecipeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        viewModel = ViewModelProvider(this)[RecipeViewModel::class.java]
        fridgeViewModel = ViewModelProvider(this)[FridgeSharedViewModel::class.java]
        
        setupToolbar()
        setupServingsStepper()
        setupIngredientsList()
        setupGenerateButton()
        setupSwipeRefresh()
        observeViewModel()
        
        Log.d("GenerateRecipe", "=== onCreate called ===")
        // Загружаем ингредиенты при первом открытии
        loadIngredients()
    }
    
    override fun onResume() {
        super.onResume()
        Log.d("GenerateRecipe", "=== onResume called ===")
        // Обновляем список ингредиентов при возвращении на экран
        loadIngredients()
    }
    
    private fun loadIngredients() {
        Log.d("GenerateRecipe", "loadIngredients() called")
        lifecycleScope.launch {
            // Сбрасываем кеш и загружаем свежие данные НАПРЯМУЮ из БД (не через Flow!)
            val items = fridgeViewModel.getItemsOnce()
            Log.d("GenerateRecipe", "✓ Загружено ${items.size} ингредиентов из БД")
            Log.d("GenerateRecipe", "Ингредиенты: ${items.map { it.name }}")

            // Останавливаем анимацию обновления
            binding.swipeRefresh.isRefreshing = false

            if (items.isEmpty()) {
                binding.tvEmptyFridge.visibility = View.VISIBLE
                binding.rvIngredients.visibility = View.GONE
                ingredientAdapter.submitList(emptyList())
            } else {
                binding.tvEmptyFridge.visibility = View.GONE
                binding.rvIngredients.visibility = View.VISIBLE
                // Создаем новый список для гарантированного обновления адаптера
                ingredientAdapter.submitList(items.toList())
                Log.d("GenerateRecipe", "✓ Список обновлён в адаптере")
            }
        }
    }
    
    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }
    
    private fun setupServingsStepper() {
        binding.tvServings.text = servings.toString()
        
        binding.btnDecreaseServings.setOnClickListener {
            if (servings > 1) {
                servings--
                binding.tvServings.text = servings.toString()
            }
        }
        
        binding.btnIncreaseServings.setOnClickListener {
            if (servings < 8) {
                servings++
                binding.tvServings.text = servings.toString()
            }
        }
    }
    
    private fun setupIngredientsList() {
        ingredientAdapter = com.example.diplom.ui.recipes.IngredientSelectionAdapter()
        binding.rvIngredients.apply {
            layoutManager = LinearLayoutManager(this@GenerateRecipeActivity)
            adapter = ingredientAdapter
        }
    }
    
    private fun setupSwipeRefresh() {
        binding.swipeRefresh.setColorSchemeResources(
            R.color.primary_accent,
            R.color.accent_orange
        )
        
        binding.swipeRefresh.setOnRefreshListener {
            Log.d("GenerateRecipe", "SwipeRefresh triggered")
            loadIngredients()
        }
    }
    
    private fun setupGenerateButton() {
        binding.btnGenerate.setOnClickListener {
            val selectedIngredients = ingredientAdapter.getSelectedIngredients()
            
            if (selectedIngredients.isEmpty()) {
                Snackbar.make(
                    binding.root,
                    "Выберите хотя бы один ингредиент",
                    Snackbar.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }
            
            val mealType = when (binding.chipGroupMealType.checkedChipId) {
                R.id.chipBreakfast -> "Завтрак"
                R.id.chipLunch -> "Обед"
                R.id.chipDinner -> "Ужин"
                R.id.chipDessert -> "Десерт"
                R.id.chipSnack -> "Закуска"
                else -> "Обед"
            }
            
            val cuisine = when (binding.chipGroupCuisine.checkedChipId) {
                R.id.chipAny -> "Любая"
                R.id.chipRussian -> "Русская"
                R.id.chipItalian -> "Итальянская"
                R.id.chipAsian -> "Азиатская"
                R.id.chipMediterranean -> "Средиземноморская"
                else -> "Любая"
            }
            
            val maxTime = when (binding.chipGroupTime.checkedChipId) {
                R.id.chipTime15 -> 15
                R.id.chipTime30 -> 30
                R.id.chipTime60 -> 60
                R.id.chipTimeAny -> 120
                else -> 30
            }
            
            viewModel.generate(
                ingredients = selectedIngredients.map { it.name },
                mealType = mealType,
                cuisine = cuisine,
                maxTime = maxTime,
                servings = servings,
                dietary = emptyList(),
                allergens = emptyList()
            )
        }
    }
    
    private fun observeViewModel() {
        viewModel.state.observe(this) { state ->
            when (state) {
                is RecipeUiState.Idle -> {
                    // Начальное состояние
                }
                is RecipeUiState.Loading -> {
                    // Показываем экран загрузки
                    val intent = Intent(this, GeneratingActivity::class.java)
                    startActivity(intent)
                }
                is RecipeUiState.Success -> {
                    // Переходим к результату
                    val intent = Intent(this, RecipeResultActivity::class.java)
                    intent.putExtra("recipe_json", Gson().toJson(state.recipe))
                    startActivity(intent)
                    finish()
                }
                is RecipeUiState.Error -> {
                    Snackbar.make(
                        binding.root,
                        state.message,
                        Snackbar.LENGTH_LONG
                    ).setAction("Попробовать снова") {
                        binding.btnGenerate.performClick()
                    }.show()
                }
            }
        }
    }
}
