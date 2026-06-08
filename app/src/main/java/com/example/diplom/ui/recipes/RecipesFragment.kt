package com.example.diplom.ui.recipes

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.diplom.data.gigachat.GigaChatRepository
import com.example.diplom.data.local.AppDatabase
import com.example.diplom.data.repository.FridgeRepository
import com.example.diplom.databinding.FragmentRecipesBinding
import com.example.diplom.ui.recipe.RecipeResultActivity
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RecipesFragment : Fragment() {
    
    private var _binding: FragmentRecipesBinding? = null
    private val binding get() = _binding!!
    
    private lateinit var fridgeRepository: FridgeRepository
    private lateinit var gigaChatRepository: GigaChatRepository
    private lateinit var ingredientAdapter: IngredientSelectionAdapter
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRecipesBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Инициализация репозиториев
        val database = AppDatabase.getDatabase(requireContext())
        fridgeRepository = FridgeRepository(database.fridgeDao())
        gigaChatRepository = GigaChatRepository()

        setupIngredientsList()
        setupUI()

        // Всегда загружаем свежие данные при создании фрагмента
        loadFridgeItemsFresh()
    }
    
    private fun setupIngredientsList() {
        ingredientAdapter = IngredientSelectionAdapter()
        binding.rvIngredients.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = ingredientAdapter
        }
    }
    
    private fun setupUI() {
        // Слайдер времени приготовления
        binding.sliderCookTime.addOnChangeListener { _, value, _ ->
            binding.tvCookTime.text = "${value.toInt()} минут"
        }
        
        // Слайдер порций
        binding.sliderServings.addOnChangeListener { _, value, _ ->
            val servings = value.toInt()
            binding.tvServings.text = "$servings ${getServingsWord(servings)}"
        }
        
        // Кнопка генерации
        binding.btnGenerate.setOnClickListener {
            generateRecipe()
        }
    }
    
    // Публичный метод для принудительного обновления данных
    fun refreshData() {
        loadFridgeItemsFresh()
    }
    
    private fun generateRecipe() {
        lifecycleScope.launch {
            try {
                // Получаем только выбранные продукты
                val selectedIngredients = ingredientAdapter.getSelectedIngredients()
                
                if (selectedIngredients.isEmpty()) {
                    showError("Выберите хотя бы один продукт")
                    return@launch
                }
                
                showLoading(true)
                
                // Получаем параметры
                val ingredients = selectedIngredients.map { it.name }
                val mealType = getSelectedMealType()
                val cuisine = getSelectedCuisine()
                val cookTime = binding.sliderCookTime.value.toInt()
                val servings = binding.sliderServings.value.toInt()
                
                // Генерируем рецепт через GigaChat только с выбранными продуктами
                val recipe = withContext(Dispatchers.IO) {
                    gigaChatRepository.generateRecipe(
                        ingredients = ingredients,
                        mealType = mealType,
                        cuisine = cuisine,
                        maxTimeMinutes = cookTime,
                        servings = servings,
                        dietary = emptyList(),
                        allergens = emptyList()
                    )
                }
                
                showLoading(false)
                
                // Открываем экран с результатом
                val recipeJson = com.google.gson.Gson().toJson(recipe)
                val intent = Intent(requireContext(), RecipeResultActivity::class.java).apply {
                    putExtra("recipe_json", recipeJson)
                }
                startActivity(intent)
                
            } catch (e: Exception) {
                showLoading(false)
                showError("Ошибка генерации: ${e.message}")
                e.printStackTrace()
            }
        }
    }
    
    private fun getSelectedMealType(): String {
        return when (binding.chipGroupMealType.checkedChipId) {
            binding.chipBreakfast.id -> "Завтрак"
            binding.chipLunch.id -> "Обед"
            binding.chipDinner.id -> "Ужин"
            binding.chipSnack.id -> "Перекус"
            else -> "Ужин"
        }
    }
    
    private fun getSelectedCuisine(): String {
        return when (binding.chipGroupCuisine.checkedChipId) {
            binding.chipRussian.id -> "Русская"
            binding.chipItalian.id -> "Итальянская"
            binding.chipAsian.id -> "Азиатская"
            else -> "Любая"
        }
    }
    
    private fun getServingsWord(count: Int): String {
        return when {
            count % 10 == 1 && count % 100 != 11 -> "порция"
            count % 10 in 2..4 && count % 100 !in 12..14 -> "порции"
            else -> "порций"
        }
    }
    
    private fun getProductWord(count: Int): String {
        return when {
            count % 10 == 1 && count % 100 != 11 -> "продукт"
            count % 10 in 2..4 && count % 100 !in 12..14 -> "продукта"
            else -> "продуктов"
        }
    }
    
    private fun showLoading(show: Boolean) {
        binding.progressBar.visibility = if (show) View.VISIBLE else View.GONE
        binding.btnGenerate.isEnabled = !show
        binding.chipGroupMealType.isEnabled = !show
        binding.chipGroupCuisine.isEnabled = !show
        binding.sliderCookTime.isEnabled = !show
        binding.sliderServings.isEnabled = !show
    }
    
    private fun showError(message: String) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
    }
    
    override fun onResume() {
        super.onResume()
        // Всегда обновляем список продуктов при возвращении на экран
        // Используем свежие данные из БД
        loadFridgeItemsFresh()
    }
    
    private fun loadFridgeItemsFresh() {
        lifecycleScope.launch {
            try {
                // Используем FridgeSharedViewModel для получения гарантированно свежих данных
                val sharedViewModel = androidx.lifecycle.ViewModelProvider(requireActivity())[com.example.diplom.ui.fridge.FridgeSharedViewModel::class.java]
                val items = sharedViewModel.getItemsOnce()
                
                if (items.isEmpty()) {
                    binding.tvFridgeItems.text = "Холодильник пуст. Добавьте продукты через сканирование."
                    ingredientAdapter.submitList(emptyList())
                    binding.btnGenerate.isEnabled = false
                } else {
                    binding.tvFridgeItems.text = "${items.size} ${getProductWord(items.size)} доступно"
                    ingredientAdapter.submitList(items.toList())
                    binding.btnGenerate.isEnabled = true
                }
            } catch (e: Exception) {
                binding.tvFridgeItems.text = "Ошибка загрузки продуктов"
                binding.btnGenerate.isEnabled = false
            }
        }
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
