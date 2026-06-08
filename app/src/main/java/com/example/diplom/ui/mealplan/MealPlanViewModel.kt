package com.example.diplom.ui.mealplan

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.diplom.data.gigachat.GigaChatRepository
import com.example.diplom.data.gigachat.Meal
import com.example.diplom.data.gigachat.MealPlan
import com.example.diplom.data.gigachat.MissingIngredient
import com.example.diplom.data.gigachat.RecipeIngredient
import com.example.diplom.data.gigachat.ShoppingCategory
import com.example.diplom.data.gigachat.ShoppingItem
import com.example.diplom.data.local.AppDatabase
import com.example.diplom.data.local.dao.MealPlanDao
import com.example.diplom.data.local.entity.MealPlanEntity
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ViewModel для MealPlanActivity
 * Работает с Room Database для хранения планов
 */
class MealPlanViewModel(application: Application) : AndroidViewModel(application) {

    private val gigaChatRepository = GigaChatRepository()
    private val gson = Gson()
    private val database = AppDatabase.getDatabase(application)
    private val mealPlanDao: MealPlanDao = database.mealPlanDao()

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val _mealPlan = MutableLiveData<MealPlan?>()
    val mealPlan: LiveData<MealPlan?> = _mealPlan

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _hasMealPlan = MutableLiveData<Boolean>()
    val hasMealPlan: LiveData<Boolean> = _hasMealPlan

    // Список продуктов из холодильника для сравнения
    private var fridgeItems: List<String> = emptyList()

    companion object {
        private const val TAG = "MealPlanViewModel"
    }

    init {
        // Проверяем наличие плана при инициализации
        viewModelScope.launch {
            mealPlanDao.getActiveMealPlan().collect { entity ->
                _hasMealPlan.value = entity != null
                if (entity != null) {
                    try {
                        val plan = gson.fromJson(entity.planJson, MealPlan::class.java)
                        _mealPlan.value = plan
                    } catch (e: Exception) {
                        Log.e(TAG, "Ошибка парсинга плана", e)
                    }
                }
            }
        }
    }

    /**
     * Загружает сохраненный активный план питания
     * И пересчитывает сравнение с холодильником на случай если продукты изменились
     */
    suspend fun loadActiveMealPlan(): MealPlan? {
        return withContext(Dispatchers.IO) {
            val entity = mealPlanDao.getActiveMealPlan().first()
            if (entity != null) {
                try {
                    val plan = gson.fromJson(entity.planJson, MealPlan::class.java)

                    // Пересчитываем сравнение с актуальным холодильником
                    val fridgeDao = database.fridgeDao()
                    val currentFridgeItems = fridgeDao.getAllItems().first().map { it.name.lowercase() }
                    val updatedPlan = analyzePlanWithFridge(plan, currentFridgeItems)

                    _mealPlan.postValue(updatedPlan)
                    Log.d(TAG, "Загружен план из Room: ${updatedPlan.days.size} дней, пересчитано с холодильником")
                    updatedPlan
                } catch (e: Exception) {
                    Log.e(TAG, "Ошибка загрузки плана из Room", e)
                    null
                }
            } else {
                Log.d(TAG, "Нет активного плана в Room")
                null
            }
        }
    }

    /**
     * Генерирует новый план питания через GigaChat
     * План генерируется свободно, без ограничений холодильника
     * Затем происходит сравнение с холодильником
     */
    fun generateMealPlan(
        dietary: List<String>,
        allergens: List<String>
    ) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null

            try {
                // 1. Удаляем старый активный план перед генерацией нового
                withContext(Dispatchers.IO) {
                    mealPlanDao.deactivateAllMealPlans()
                    Log.d(TAG, "Старый план деактивирован")
                }

                // 2. Генерируем план через GigaChat (свободно, без ограничений)
                val plan = withContext(Dispatchers.IO) {
                    gigaChatRepository.generateMealPlan(dietary, allergens)
                }

                // 3. Получаем продукты из холодильника для сравнения
                val fridgeDao = database.fridgeDao()
                fridgeItems = fridgeDao.getAllItems().first().map { it.name.lowercase() }

                // 4. Сравниваем план с холодильником и обновляем статусы
                val analyzedPlan = analyzePlanWithFridge(plan, fridgeItems)

                // 5. Сохраняем в Room
                saveMealPlanToRoom(analyzedPlan)

                _mealPlan.value = analyzedPlan
                Log.d(TAG, "Новый план сгенерирован и сохранен в Room")

            } catch (e: Exception) {
                Log.e(TAG, "Ошибка генерации плана", e)
                _error.value = "Ошибка генерации: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Сравнивает сгенерированный план с содержимым холодильника
     * Обновляет поля from_fridge в каждом блюде и создает список недостающих продуктов
     */
    private fun analyzePlanWithFridge(plan: MealPlan, fridgeItems: List<String>): MealPlan {
        val allMissingIngredients = mutableListOf<MissingIngredient>()
        val shoppingCategories = mutableMapOf<String, MutableList<ShoppingItem>>()

        // Категории для списка покупок
        val categoryMapping = mapOf(
            "овощ" to "Овощи и фрукты",
            "фрукт" to "Овощи и фрукты",
            "мясо" to "Мясо и рыба",
            "рыба" to "Мясо и рыба",
            "куриц" to "Мясо и рыба",
            "говядин" to "Мясо и рыба",
            "свинин" to "Мясо и рыба",
            "молоко" to "Молочное",
            "сыр" to "Молочное",
            "творог" to "Молочное",
            "йогурт" to "Молочное",
            "кефир" to "Молочное",
            "сливки" to "Молочное",
            "масло" to "Молочное",
            "рис" to "Крупы и бакалея",
            "гречка" to "Крупы и бакалея",
            "паста" to "Крупы и бакалея",
            "макарон" to "Крупы и бакалея",
            "круп" to "Крупы и бакалея",
            "мука" to "Крупы и бакалея",
            "хлеб" to "Крупы и бакалея",
            "яйц" to "Прочее"
        )

        fun categorizeIngredient(name: String): String {
            val lower = name.lowercase()
            for ((key, category) in categoryMapping) {
                if (lower.contains(key)) return category
            }
            return "Прочее"
        }

        // Логируем что есть в холодильнике
        android.util.Log.d("MealPlanViewModel", "Продукты в холодильнике: $fridgeItems")

        val updatedDays = plan.days.map { dayPlan ->
            fun analyzeMeal(meal: Meal): Meal {
                val fromFridge = mutableListOf<RecipeIngredient>()
                val mealMissing = mutableListOf<Pair<String, String>>() // name -> amount

                meal.ingredients.forEach { ingredient ->
                    val ingredientName = ingredient.name.lowercase().trim()
                    val isInFridge = fridgeItems.any { fridgeItem ->
                        val fridgeLower = fridgeItem.trim()
                        // Проверяем точное совпадение или частичное
                        fridgeLower == ingredientName ||
                        ingredientName.contains(fridgeLower) ||
                        fridgeLower.contains(ingredientName) ||
                        // Проверяем основное слово (первое слово ингредиента)
                        ingredientName.split(" ").firstOrNull()?.let { firstWord ->
                            fridgeLower == firstWord || fridgeLower.contains(firstWord) || firstWord.contains(fridgeLower)
                        } ?: false
                    }

                    // Логируем каждый ингредиент для диагностики
                    android.util.Log.d("MealPlanViewModel", "Ингредиент: '$ingredientName' -> в холодильнике: $isInFridge")

                    if (isInFridge) {
                        fromFridge.add(ingredient) // Добавляем объект RecipeIngredient
                    } else {
                        mealMissing.add(ingredient.name to ingredient.amount)

                        // Добавляем в список покупок
                        val category = categorizeIngredient(ingredient.name)
                        shoppingCategories.getOrPut(category) { mutableListOf() }
                            .add(ShoppingItem(ingredient.name, ingredient.amount, urgent = false))
                    }
                }

                // Добавляем в список недостающих для всего плана
                mealMissing.forEach { (name, amount) ->
                    val existing = allMissingIngredients.find { it.name == name }
                    if (existing == null) {
                        allMissingIngredients.add(
                            MissingIngredient(
                                name = name,
                                amount = amount,
                                days = listOf(dayPlan.day),
                                reason = "для ${meal.name}"
                            )
                        )
                    } else {
                        // Обновляем существующий
                        val updatedDays = existing.days.toMutableList()
                        if (!updatedDays.contains(dayPlan.day)) {
                            updatedDays.add(dayPlan.day)
                        }
                        val index = allMissingIngredients.indexOf(existing)
                        allMissingIngredients[index] = existing.copy(days = updatedDays)
                    }
                }

                return meal.copy(fromFridge = fromFridge.map { RecipeIngredient(it.name, it.amount) })
            }

            dayPlan.copy(
                breakfast = analyzeMeal(dayPlan.breakfast),
                lunch = analyzeMeal(dayPlan.lunch),
                dinner = analyzeMeal(dayPlan.dinner)
            )
        }

        // Создаем структуру списка покупок
        val categories = shoppingCategories.map { (name, items) ->
            // Убираем дубликаты и суммируем количества (упрощенно)
            val uniqueItems = items.groupBy { it.name }.map { (name, duplicates) ->
                ShoppingItem(name, duplicates.first().amount, duplicates.any { it.urgent })
            }
            ShoppingCategory(name, uniqueItems)
        }.sortedBy { it.name }

        val shoppingList = com.example.diplom.data.gigachat.ShoppingList(categories)

        return plan.copy(
            days = updatedDays,
            missingIngredients = allMissingIngredients,
            shoppingList = shoppingList
        )
    }

    /**
     * Сохраняет план питания в Room Database
     */
    private suspend fun saveMealPlanToRoom(plan: MealPlan) {
        withContext(Dispatchers.IO) {
            try {
                // Деактивируем старые планы
                mealPlanDao.deactivateAllMealPlans()

                // Создаем новый Entity
                val totalCalories = plan.days.sumOf { day ->
                    day.breakfast.calories + day.lunch.calories + day.dinner.calories
                } / plan.days.size

                val entity = MealPlanEntity(
                    planJson = gson.toJson(plan),
                    isActive = true,
                    totalCaloriesPerDay = totalCalories,
                    totalDays = plan.days.size
                )

                mealPlanDao.insertMealPlan(entity)
                Log.d(TAG, "План сохранен в Room")
            } catch (e: Exception) {
                Log.e(TAG, "Ошибка сохранения в Room", e)
                throw e
            }
        }
    }

    /**
     * Удаляет текущий план
     */
    fun deleteMealPlan() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                mealPlanDao.deactivateAllMealPlans()
            }
            _mealPlan.value = null
            _hasMealPlan.value = false
            Log.d(TAG, "План удален")
        }
    }

    /**
     * Обновляет сравнение с холодильником (если продукты изменились)
     */
    fun refreshFridgeComparison() {
        viewModelScope.launch {
            _mealPlan.value?.let { plan ->
                val fridgeDao = database.fridgeDao()
                fridgeItems = fridgeDao.getAllItems().first().map { it.name.lowercase() }
                val analyzedPlan = analyzePlanWithFridge(plan, fridgeItems)
                _mealPlan.value = analyzedPlan
                saveMealPlanToRoom(analyzedPlan)
            }
        }
    }
}
