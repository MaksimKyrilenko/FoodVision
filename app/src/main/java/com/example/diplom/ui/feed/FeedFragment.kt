package com.example.diplom.ui.feed

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.diplom.data.local.AppDatabase
import com.example.diplom.data.repository.RecipeRepository
import com.example.diplom.databinding.FragmentFeedBinding
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.gson.Gson
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class FeedFragment : Fragment() {
    
    private var _binding: FragmentFeedBinding? = null
    private val binding get() = _binding!!
    
    private lateinit var recipeRepository: RecipeRepository
    private lateinit var adapter: RecipeCardAdapter
    private val gson = Gson()
    
    private var allRecipes: List<com.example.diplom.data.local.entity.RecipeEntity> = emptyList()
    private var currentFilter: String = "Все"
    private var searchQuery: String = ""
    private var isDataLoaded = false // Флаг для предотвращения повторной загрузки
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFeedBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        val database = AppDatabase.getDatabase(requireContext())
        recipeRepository = RecipeRepository(database.recipeDao())
        
        setupRecyclerView()
        setupSearchBar()
        setupCategoryFilters()
        
        // Загружаем данные только если они ещё не загружены
        if (!isDataLoaded) {
            loadRecipes()
            isDataLoaded = true
        }
    }
    
    private fun setupRecyclerView() {
        adapter = RecipeCardAdapter(
            onRecipeClick = { recipe ->
                openRecipeDetail(recipe)
            },
            onFavoriteClick = { recipe ->
                Snackbar.make(binding.root, "Избранное", Snackbar.LENGTH_SHORT).show()
            },
            onPinClick = { recipe ->
                togglePinned(recipe)
            },
            onDeleteClick = { recipe ->
                showDeleteConfirmation(recipe)
            },
            isSavedChecker = { _ -> false }
        )
        
        binding.rvRecipes.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@FeedFragment.adapter
        }
    }
    
    private fun openRecipeDetail(recipe: com.example.diplom.data.local.entity.RecipeEntity) {
        val ingredientsType = object : com.google.gson.reflect.TypeToken<List<com.example.diplom.data.gigachat.RecipeIngredient>>() {}.type
        val ingredients: List<com.example.diplom.data.gigachat.RecipeIngredient> = gson.fromJson(
            recipe.ingredientsJson,
            ingredientsType
        )
        
        val recipeObj = com.example.diplom.data.gigachat.Recipe(
            title = recipe.title,
            description = recipe.description,
            cookTime = recipe.cookTime,
            servings = recipe.servings,
            cuisine = recipe.cuisine,
            mealType = recipe.mealType,
            tags = recipe.tags,
            ingredients = ingredients,
            steps = recipe.steps,
            imageUrl = recipe.imageUrl
        )
        
        val recipeJson = gson.toJson(recipeObj)
        val intent = android.content.Intent(requireContext(), com.example.diplom.ui.recipe.RecipeResultActivity::class.java).apply {
            putExtra("recipe_json", recipeJson)
            putExtra("recipe_id", recipe.id)
            putExtra("is_from_feed", true) // Указываем что открыто из главной
        }
        startActivity(intent)
    }
    
    private fun setupSearchBar() {
        android.util.Log.d("FeedFragment", "setupSearchBar called")
        
        binding.etSearch.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                searchQuery = s?.toString() ?: ""
                android.util.Log.d("FeedFragment", "Search query changed: $searchQuery")
                applyFilters()
            }
        })
        
        binding.etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                // Скрываем клавиатуру при нажатии на кнопку поиска
                val imm = requireContext().getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                imm.hideSoftInputFromWindow(binding.etSearch.windowToken, 0)
                true
            } else {
                false
            }
        }
    }
    
    private fun setupCategoryFilters() {
        binding.chipGroupCategories.setOnCheckedStateChangeListener { group, checkedIds ->
            if (checkedIds.isNotEmpty()) {
                val chip = group.findViewById<Chip>(checkedIds[0])
                currentFilter = chip?.text?.toString() ?: "Все"
                applyFilters()
            }
        }
    }
    
    private fun loadRecipes() {
        lifecycleScope.launch {
            recipeRepository.getAllRecipes().collectLatest { recipes ->
                allRecipes = recipes
                applyFilters()
            }
        }
    }
    
    // Публичный метод для принудительного обновления данных
    fun refreshData() {
        isDataLoaded = false
        loadRecipes()
        isDataLoaded = true
    }
    
    private fun applyFilters() {
        var filteredRecipes = allRecipes
        
        android.util.Log.d("FeedFragment", "applyFilters: total=${allRecipes.size}, filter=$currentFilter, search=$searchQuery")
        
        // Фильтр по категории
        if (currentFilter != "Все") {
            filteredRecipes = filteredRecipes.filter { recipe ->
                when (currentFilter) {
                    "Завтрак" -> recipe.mealType.contains("завтрак", ignoreCase = true)
                    "Обед" -> recipe.mealType.contains("обед", ignoreCase = true)
                    "Ужин" -> recipe.mealType.contains("ужин", ignoreCase = true)
                    "Десерт" -> recipe.mealType.contains("десерт", ignoreCase = true) || 
                               recipe.tags.any { it.contains("десерт", ignoreCase = true) }
                    "Быстрые" -> recipe.cookTime <= 30
                    "Веганское" -> recipe.tags.any { 
                        it.contains("веган", ignoreCase = true) || 
                        it.contains("растительн", ignoreCase = true) 
                    }
                    else -> true
                }
            }
            android.util.Log.d("FeedFragment", "After category filter: ${filteredRecipes.size}")
        }
        
        // Поиск по названию и описанию
        if (searchQuery.isNotEmpty()) {
            filteredRecipes = filteredRecipes.filter { recipe ->
                recipe.title.contains(searchQuery, ignoreCase = true) ||
                recipe.description.contains(searchQuery, ignoreCase = true) ||
                recipe.tags.any { it.contains(searchQuery, ignoreCase = true) } ||
                recipe.cuisine.contains(searchQuery, ignoreCase = true)
            }
            android.util.Log.d("FeedFragment", "After search filter: ${filteredRecipes.size}")
        }
        
        if (filteredRecipes.isEmpty()) {
            binding.layoutEmptyState.visibility = View.VISIBLE
            binding.rvRecipes.visibility = View.GONE
        } else {
            binding.layoutEmptyState.visibility = View.GONE
            binding.rvRecipes.visibility = View.VISIBLE
            adapter.submitList(filteredRecipes)
        }
    }
    
    private fun togglePinned(recipe: com.example.diplom.data.local.entity.RecipeEntity) {
        lifecycleScope.launch {
            val result = recipeRepository.togglePinned(recipe.id, !recipe.isPinned)
            if (result.isSuccess) {
                val message = if (!recipe.isPinned) "Рецепт закреплён" else "Рецепт откреплён"
                Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT).show()
            }
        }
    }
    
    private fun showDeleteConfirmation(recipe: com.example.diplom.data.local.entity.RecipeEntity) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Удалить рецепт?")
            .setMessage("Вы уверены, что хотите удалить \"${recipe.title}\"?")
            .setPositiveButton("Удалить") { _, _ ->
                deleteRecipe(recipe)
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
    
    private fun deleteRecipe(recipe: com.example.diplom.data.local.entity.RecipeEntity) {
        lifecycleScope.launch {
            val result = recipeRepository.deleteRecipe(recipe)
            if (result.isSuccess) {
                Snackbar.make(binding.root, "Рецепт удалён", Snackbar.LENGTH_SHORT).show()
            } else {
                Snackbar.make(binding.root, "Ошибка при удалении", Snackbar.LENGTH_SHORT).show()
            }
        }
    }
    
    override fun onResume() {
        super.onResume()
        // Обновляем только если пользователь вернулся после создания/редактирования рецепта
        // Не перезагружаем при обычном переключении вкладок
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
