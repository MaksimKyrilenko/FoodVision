package com.example.diplom.ui.mealplan

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.diplom.data.gigachat.DayPlan
import com.example.diplom.data.gigachat.Meal
import com.example.diplom.data.gigachat.MealPlan
import com.example.diplom.data.gigachat.Recipe
import com.google.gson.Gson
import com.example.diplom.R
import com.example.diplom.databinding.ActivityMealPlanBinding
import com.example.diplom.ui.recipe.RecipeResultActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.launch

/**
 * Активность для отображения и генерации плана питания на 7 дней
 */
class MealPlanActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMealPlanBinding
    private lateinit var viewModel: MealPlanViewModel
    private lateinit var dayPlanAdapter: DayPlanAdapter

    private var currentMealPlan: MealPlan? = null
    private var selectedDayIndex = 0

    companion object {
        private const val TAG = "MealPlanActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMealPlanBinding.inflate(layoutInflater)
        setContentView(binding.root)

        viewModel = ViewModelProvider(this)[MealPlanViewModel::class.java]

        setupToolbar()
        setupDayTabs()
        setupRecyclerView()
        setupButtons()
        observeViewModel()

        // Проверяем наличие плана при запуске
        checkExistingMealPlan()
    }

    private fun checkExistingMealPlan() {
        lifecycleScope.launch {
            val existingPlan = viewModel.loadActiveMealPlan()
            if (existingPlan != null) {
                // План есть - показываем контент
                showPlanContent()
                currentMealPlan = existingPlan
                displayDayPlan(0)
            } else {
                // Плана нет - показываем стартовый экран
                showEmptyState()
            }
        }
    }

    private fun showEmptyState() {
        binding.layoutEmptyState.visibility = View.VISIBLE
        binding.layoutPlanContent.visibility = View.GONE
        binding.tabLayoutDays.visibility = View.GONE
        binding.toolbar.title = "План питания"
    }

    private fun showPlanContent() {
        binding.layoutEmptyState.visibility = View.GONE
        binding.layoutPlanContent.visibility = View.VISIBLE
        binding.tabLayoutDays.visibility = View.VISIBLE
        binding.toolbar.title = "План на неделю"
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }

    private fun setupDayTabs() {
        val days = listOf("Пн", "Вт", "Ср", "Чт", "Пт")
        days.forEach { day ->
            binding.tabLayoutDays.addTab(binding.tabLayoutDays.newTab().setText(day))
        }

        binding.tabLayoutDays.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                tab?.let {
                    selectedDayIndex = it.position
                    displayDayPlan(selectedDayIndex)
                }
            }

            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })
    }

    private fun setupRecyclerView() {
        dayPlanAdapter = DayPlanAdapter(
            onMealClick = { meal ->
                openMealDetails(meal)
            }
        )

        binding.rvDayPlan.apply {
            layoutManager = LinearLayoutManager(this@MealPlanActivity)
            adapter = dayPlanAdapter
        }
    }

    private fun setupButtons() {
        // Кнопка генерации первого плана (старотовый экран)
        binding.btnGenerateFirst.setOnClickListener {
            generateMealPlan()
        }

        // Кнопка генерации нового плана (в режиме просмотра)
        binding.btnGenerateNew.setOnClickListener {
            showGenerateConfirmationDialog()
        }

        // Кнопка списка покупок
        binding.btnShoppingList.setOnClickListener {
            currentMealPlan?.let { plan ->
                showShoppingList(plan)
            }
        }
    }

    private fun observeViewModel() {
        viewModel.isLoading.observe(this) { isLoading ->
            binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
            binding.btnGenerateNew.isEnabled = !isLoading
        }

        viewModel.error.observe(this) { error ->
            error?.let {
                Snackbar.make(binding.root, it, Snackbar.LENGTH_LONG).show()
            }
        }

        viewModel.mealPlan.observe(this) { mealPlan ->
            mealPlan?.let {
                currentMealPlan = it
                showPlanContent() // Переключаемся на контент
                displayDayPlan(selectedDayIndex)
                updateShoppingListButton(it)
            }
        }

        viewModel.hasMealPlan.observe(this) { hasPlan ->
            if (hasPlan) {
                showPlanContent()
            } else {
                showEmptyState()
            }
        }
    }

    private fun generateMealPlan() {
        // Получаем диетические предпочтения пользователя (можно добавить выбор в UI)
        val dietary = emptyList<String>() // TODO: загрузить из профиля
        val allergens = emptyList<String>() // TODO: загрузить из профиля

        viewModel.generateMealPlan(dietary, allergens)
    }

    private fun displayDayPlan(dayIndex: Int) {
        currentMealPlan?.let { plan ->
            if (dayIndex < plan.days.size) {
                val dayPlan = plan.days[dayIndex]
                displayDayInfo(dayPlan)
            }
        }
    }

    private fun displayDayInfo(dayPlan: DayPlan) {
        // Обновляем заголовок с названием дня
        binding.tvDayTitle.text = dayPlan.day

        // Создаем список приемов пищи для адаптера
        val meals = listOf(
            MealItem("Завтрак", dayPlan.breakfast, R.drawable.emoji_food_beverage_24),
            MealItem("Обед", dayPlan.lunch, R.drawable.restaurant_24),
            MealItem("Ужин", dayPlan.dinner, R.drawable.ramen_dining_24)
        )

        dayPlanAdapter.submitList(meals)

        // Обновляем сводку по дню
        val totalCalories = dayPlan.breakfast.calories + dayPlan.lunch.calories + dayPlan.dinner.calories
        binding.tvDaySummary.text = "Всего: $totalCalories ккал • ${dayPlan.breakfast.cookTime + dayPlan.lunch.cookTime + dayPlan.dinner.cookTime} мин"
    }

    private fun openMealDetails(mealItem: MealItem) {
        // Помечаем ингредиенты которые есть в холодильнике
        val fromFridgeSet = mealItem.meal.fromFridge.map { it.name.lowercase() }.toSet()
        val markedIngredients = mealItem.meal.ingredients.map { ingredient ->
            ingredient.copy(inFridge = fromFridgeSet.contains(ingredient.name.lowercase()))
        }

        // Создаем Recipe объект из Meal
        val recipe = Recipe(
            title = mealItem.meal.name,
            description = mealItem.meal.description,
            cookTime = mealItem.meal.cookTime,
            servings = 1,
            cuisine = "",
            mealType = mealItem.mealType,
            tags = emptyList(),
            ingredients = markedIngredients,
            steps = mealItem.meal.steps.takeIf { it.isNotEmpty() } ?: listOf(
                "Шаг 1: Подготовьте все ингредиенты",
                "Шаг 2: Следуйте инструкциям по приготовлению",
                "Шаг 3: Подавайте и наслаждайтесь!"
            ),
            imageUrl = null
        )

        // Сериализуем в JSON
        val recipeJson = Gson().toJson(recipe)

        // Создаем Intent для открытия деталей рецепта
        val intent = Intent(this, RecipeResultActivity::class.java).apply {
            putExtra("recipe_json", recipeJson)
            putExtra("is_from_meal_plan", true)
        }
        startActivity(intent)
    }

    private fun showShoppingList(mealPlan: MealPlan) {
        ShoppingListBottomSheet.newInstance(mealPlan)
            .show(supportFragmentManager, "shopping_list")
    }

    private fun updateShoppingListButton(mealPlan: MealPlan) {
        val missingCount = mealPlan.missingIngredients.size
        binding.btnShoppingList.text = "Список покупок ($missingCount)"
        binding.btnShoppingList.visibility = if (missingCount > 0) View.VISIBLE else View.GONE
    }

    private fun showGenerateConfirmationDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Новый план питания")
            .setMessage("Сгенерировать новый план на неделю? Текущий план будет заменен.")
            .setPositiveButton("Сгенерировать") { _, _ ->
                generateMealPlan()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
}

/**
 * Представление одного приема пищи для адаптера
 */
data class MealItem(
    val mealType: String,
    val meal: com.example.diplom.data.gigachat.Meal,
    val iconResId: Int
)
