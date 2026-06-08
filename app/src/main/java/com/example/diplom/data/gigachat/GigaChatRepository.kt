package com.example.diplom.data.gigachat

import com.example.diplom.BuildConfig
import com.example.diplom.data.unsplash.UnsplashClient
import com.example.diplom.data.foodish.FoodishClient
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.absoluteValue

class GigaChatRepository {
    
    private var cachedToken: String? = null
    private var tokenExpiresAt: Long = 0L
    
    private suspend fun getValidToken(): String {
        val nowSeconds = System.currentTimeMillis() / 1000
        if (cachedToken == null || nowSeconds >= tokenExpiresAt - 60) {
            val credentials = "Basic ${BuildConfig.GIGACHAT_KEY}"
            val response = GigaChatClient.authApi.getToken(credentials)
            cachedToken = response.accessToken
            tokenExpiresAt = response.expiresAt
        }
        return cachedToken!!
    }
    
    suspend fun generateRecipe(
        ingredients: List<String>,
        mealType: String,
        cuisine: String,
        maxTimeMinutes: Int,
        servings: Int,
        dietary: List<String>,
        allergens: List<String>
    ): Recipe {
        val token = getValidToken()
        
        // Только выбранные ингредиенты
        val selectedIngredients = ingredients
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        
        // Логируем что передаём
        android.util.Log.d("GigaChat", "Выбранные продукты: $selectedIngredients")
        
        val prompt = buildString {
            append("ВАЖНО! У тебя есть ТОЛЬКО эти продукты (больше НИЧЕГО нет):\n")
            selectedIngredients.forEachIndexed { index, ingredient ->
                append("${index + 1}. $ingredient\n")
            }
            append("\n")
            append("СТРОГИЕ ПРАВИЛА:\n")
            append("1. Используй ТОЛЬКО продукты из списка выше\n")
            append("2. НЕ добавляй продукты, которых НЕТ в списке (например, если нет колбасы - НЕ добавляй колбасу)\n")
            append("3. Можешь использовать производные: из апельсина - сок, из банана - пюре\n")
            append("4. Разрешены базовые приправы: соль, перец, масло, вода, сахар\n")
            append("5. Если продукта НЕТ в списке - его ЗАПРЕЩЕНО использовать\n")
            append("6. Время приготовления НЕ ДОЛЖНО превышать указанное максимальное время\n")
            append("7. Рецепт должен соответствовать указанному типу блюда (завтрак/обед/ужин/перекус)\n")
            append("\n")
            append("ТИП БЛЮДА (СТРОГО): $mealType - рецепт должен подходить именно для этого приёма пищи\n")
            append("Кухня: $cuisine\n")
            append("МАКСИМАЛЬНОЕ ВРЕМЯ ПРИГОТОВЛЕНИЯ (СТРОГО): $maxTimeMinutes минут - рецепт должен укладываться в это время\n")
            append("Порций: $servings\n")
            if (dietary.isNotEmpty()) {
                append("Диета: ${dietary.joinToString(", ")}\n")
            }
            if (allergens.isNotEmpty()) {
                append("Исключить: ${allergens.joinToString(", ")}\n")
            }
            append("\n")
            append("Формат ответа (только JSON, без текста):\n")
            append("""
                {
                  "title": "название",
                  "description": "описание",
                  "cook_time": $maxTimeMinutes,
                  "servings": $servings,
                  "cuisine": "$cuisine",
                  "meal_type": "$mealType",
                  "tags": ["тег1"],
                  "ingredients": [
                    {"name": "ТОЛЬКО продукты из списка выше", "amount": "количество", "in_fridge": true}
                  ],
                  "steps": [
                    "Подготовьте продукты: нарежьте овощи, промойте крупы",
                    "Нагрейте сковороду/кастрюлю, добавьте масло при необходимости",
                    "Следуйте пошаговой инструкции по приготовлению",
                    "Проверьте готовность по времени и внешнему виду",
                    "Подавайте и наслаждайтесь!"
                  ]
                }
            """.trimIndent())
        }
        
        android.util.Log.d("GigaChat", "Промпт:\n$prompt")
        
        val request = ChatRequest(
            messages = listOf(
                GigaMessage(
                    role = "system",
                    content = "Ты шеф-повар specializing в русской и славянской домашней кухне. " +
                        "Создаёшь простые, привычные блюда из доступных продуктов. " +
                        "ДЛЯ КАЖДОГО РЕЦЕПТА ПИШИ МИНИМУМ 5 ПОДРОБНЫХ ШАГОВ ПРИГОТОВЛЕНИЯ: подготовка, нарезка, обжарка, варка, подача. " +
                        "Каждый шаг должен быть конкретным: что делать, как резать, на каком огне, сколько времени. " +
                        "СТРОГО соблюдай указанное время приготовления и тип блюда. " +
                        "ТИПЫ БЛЮД (чёткие границы): " +
                        "- ЗАВТРАК: каши, яичница/омлет, сырники, блины, смузи, тосты, мюсли/гранола (лёгкие быстрые блюда). " +
                        "- ОБЕД: супы, борщ, солянка, котлеты с гарниром, паста, плов, запеканки, салаты с мясом (сытные блюда). " +
                        "- УЖИН: печёное мясо/рыба, тушёные овощи, овощные запеканки, лёгкие салаты, каши с молоком (не тяжёлая еда). " +
                        "- ПЕРЕКУС: бутерброды, салаты, фрукты, орехи, йогурт, смузи, яйца вкрутую (быстро и просто). " +
                        "Если указан ОБЕД - готовь сытный обед, а не лёгкий завтрак. " +
                        "Если указано 30 минут - рецепт должен укладываться в это время. " +
                        "Используй ТОЛЬКО указанные продукты. Отвечай ТОЛЬКО JSON без markdown."
                ),
                GigaMessage(role = "user", content = prompt)
            )
        )
        
        val response = GigaChatClient.chatApi.chat(
            bearer = "Bearer $token",
            request = request
        )
        
        val rawJson = response.choices.first().message.content
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        
        android.util.Log.d("GigaChat", "Ответ от GigaChat:\n$rawJson")
        android.util.Log.d("GigaChat", "Длина ответа: ${rawJson.length} символов")
        
        // Проверяем что JSON валидный и не обрывается
        if (!rawJson.startsWith("{") || !rawJson.endsWith("}")) {
            android.util.Log.e("GigaChat", "JSON обрывается или поврежден!")
            throw IllegalStateException("Неполный ответ от AI. Попробуйте ещё раз.")
        }
        
        val recipe = Gson().fromJson(rawJson, Recipe::class.java)
        
        android.util.Log.d("GigaChat", "Ингредиенты до фильтрации: ${recipe.ingredients.map { it.name }}")
        
        // СТРОГАЯ фильтрация: оставляем ТОЛЬКО выбранные продукты + базовые + производные
        val allowedSet = selectedIngredients.map { it.lowercase().trim() }.toSet()
        val basicSet = setOf("соль", "перец", "масло", "вода", "сахар")
        val derivativeWords = setOf("сок", "пюре", "цедра", "кожура", "мякоть", "долька", "кусочек")
        
        val filteredIngredients = recipe.ingredients.filter { ingredient ->
            val name = ingredient.name.lowercase().trim()
            
            android.util.Log.d("GigaChat", "Проверяем ингредиент: $name")
            
            // Проверяем базовые приправы
            val isBasic = basicSet.any { basic -> name.contains(basic) }
            if (isBasic) {
                android.util.Log.d("GigaChat", "  ✓ Базовая приправа")
                return@filter true
            }
            
            // Проверяем выбранные продукты
            val isAllowed = allowedSet.any { allowed -> 
                val matches = name.contains(allowed) || allowed.contains(name)
                if (matches) {
                    android.util.Log.d("GigaChat", "  ✓ Совпадает с выбранным: $allowed")
                }
                matches
            }
            
            if (!isAllowed) {
                android.util.Log.d("GigaChat", "  ✗ НЕ совпадает ни с одним выбранным продуктом")
            }
            
            isAllowed
        }
        
        android.util.Log.d("GigaChat", "Ингредиенты после фильтрации: ${filteredIngredients.map { it.name }}")
        
        // Генерируем URL изображения на основе названия и ингредиентов
        val ingredientNames = filteredIngredients.map { it.name }
        val imageUrl = generateRecipeImageUrl(recipe.title, ingredientNames)
        
        return recipe.copy(
            ingredients = filteredIngredients,
            imageUrl = imageUrl
        )
    }
    
    /**
     * Генерирует качественный план питания на 7 дней (понедельник - воскресенье)
     * Использует стандартные продукты, без ограничений холодильника
     * Сравнение с холодильником происходит после генерации
     */
    suspend fun generateMealPlan(
        dietary: List<String>,
        allergens: List<String>
    ): MealPlan {
        // Пробуем сгенерировать сначала на 5 дней, если ошибка - на 4, потом на 3
        val dayAttempts = listOf(5, 4, 3)
        var lastError: Exception? = null
        
        for (days in dayAttempts) {
            try {
                return generateMealPlanWithDays(days, dietary, allergens)
            } catch (e: Exception) {
                android.util.Log.w("GigaChat", "Не удалось сгенерировать план на $days дней: ${e.message}")
                lastError = e
                continue
            }
        }
        
        throw lastError ?: Exception("Не удалось сгенерировать план питания")
    }
    
    private suspend fun generateMealPlanWithDays(
        daysCount: Int,
        dietary: List<String>,
        allergens: List<String>
    ): MealPlan {
        val token = getValidToken()
        
        val dayNames = when (daysCount) {
            5 -> "понедельник, вторник, среда, четверг, пятница"
            4 -> "понедельник, вторник, среда, четверг"
            3 -> "понедельник, вторник, среда"
            else -> "1, 2, 3"
        }

        val prompt = buildString {
            append("Создай КАЧЕСТВЕННЫЙ план питания на РОВНО $daysCount дней: $dayNames.\n\n")

            append("ЗАДАЧА:\n")
            append("Создать разнообразное, здоровое меню с использованием стандартных продуктов.\n")
            append("План должен быть реалистичным, питательным и разнообразным.\n\n")

            if (dietary.isNotEmpty()) {
                append("ДИЕТИЧЕСКИЕ ОГРАНИЧЕНИЯ: ${dietary.joinToString(", ")}\n\n")
            }

            if (allergens.isNotEmpty()) {
                append("ИСКЛЮЧИТЬ (АЛЛЕРГЕНЫ): ${allergens.joinToString(", ")}\n\n")
            }

            append("ТРЕБОВАНИЯ К ПЛАНУ:\n")
            append("1. Каждый день: завтрак, обед и ужин\n")
            append("2. РУССКАЯ/СЛАВЯНСКАЯ кухня: борщ, щи, каши, запеканки, котлеты, блины, супы, курица/говядина/свинина\n")
            append("3. Продукты: картошка, капуста, морковь, лук, гречка, рис, макароны, курица, фарш, сметана, яйца, творог\n")
            append("4. Калорийность: завтрак ~400-500 ккал, обед ~600-700 ккал, ужин ~500-600 ккал\n")
            append("5. Время приготовления: завтрак 10-20 мин, обед/ужин 30-60 мин\n")
            append("6. Разнообразие: разные блюда каждый день\n")
            append("7. ВАЖНО: В каждом рецепте указывай ВСЕ ингредиенты из названия и описания (картошка, лук, яйца, масло и т.д.)\n")
            append("8. Указывай ТИП продукта: свиной фарш, куриное филе, говяжий фарш, сливочное масло, растительное масло\n")
            append("9. Минимум 4-6 ингредиентов на блюдо, включая специи и базовые продукты\n\n")

            append("ФОРМАТ ОТВЕТА (только JSON):\n")
            append("""
                {
                  "days": [
                    {
                      "day": "Понедельник",
                      "breakfast":{"name":"Гречневая каша","description":"С маслом","calories":450,"cook_time":15,"ingredients":[{"name":"гречка","amount":"100г"},{"name":"вода","amount":"200мл"},{"name":"масло","amount":"20г"}],"from_fridge":[],"steps":["Промойте гречку","Залейте водой","Варите 15 минут"]},
                      "lunch":{"name":"Щи","description":"Свежие","calories":650,"cook_time":45,"ingredients":[{"name":"капуста","amount":"300г"},{"name":"свинина","amount":"150г"},{"name":"картофель","amount":"200г"},{"name":"морковь","amount":"100г"}],"from_fridge":[],"steps":["Нарежьте капусту","Обжарьте овощи","Варите 30 минут"]},
                      "dinner":{"name":"Котлеты","description":"С картошкой","calories":550,"cook_time":30,"ingredients":[{"name":"свиной фарш","amount":"300г"},{"name":"картофель","amount":"400г"},{"name":"яйцо","amount":"1 шт"},{"name":"лук","amount":"100г"}],"from_fridge":[],"steps":["Смешайте фарш","Сформируйте котлеты","Жарьте 10 минут"]}
                    }
                  ],
                  "missing_ingredients": []
                }
            """.trimIndent())
        }

        android.util.Log.d("GigaChat", "Промпт для плана питания:\n$prompt")

        val request = ChatRequest(
            messages = listOf(
                GigaMessage(
                    role = "system",
                    content = "Ты шеф-повар specializing в русской и славянской домашней кухне. " +
                        "Создаёшь простые, привычные блюда: борщ, щи, каши, запеканки, котлеты, блины, пироги, супы. " +
                        "Используй обычные продукты из русского магазина. " +
                        "ДЛЯ КАЖДОГО БЛЮДА ОБЯЗАТЕЛЬНО ПИШИ 4-5 КОНКРЕТНЫХ ШАГА ПРИГОТОВЛЕНИЯ. " +
                        "Шаги должны быть информативными: подготовка, нарезка, обжарка, варка, подача. " +
                        "ФОРМАТ: days - массив из РОВНО $daysCount объектов ($dayNames). " +
                        "Каждый день: day, breakfast, lunch, dinner (все объекты!). " +
                        "ФОРМАТ ШАГОВ: массив строк [\"шаг 1\", \"шаг 2\", ...] - НЕ объектов. " +
                        "JSON должен быть КОМПАКТНЫМ без лишних пробелов. " +
                        "Отвечай ТОЛЬКО JSON без markdown, без текста до/после JSON."
                ),
                GigaMessage(role = "user", content = prompt)
            ),
            maxTokens = 12000
        )

        val response = GigaChatClient.chatApi.chat(
            bearer = "Bearer $token",
            request = request
        )

        val rawJson = response.choices.first().message.content
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        android.util.Log.d("GigaChat", "Длина ответа: ${rawJson.length} символов")
        android.util.Log.d("GigaChat", "Ответ для плана питания:\n$rawJson")

        // Проверка на обрыв JSON
        if (!rawJson.startsWith("{") || !rawJson.endsWith("}")) {
            android.util.Log.e("GigaChat", "⚠️ JSON оборван! Последние 100 символов: ${rawJson.takeLast(100)}")
            throw Exception("Ответ от GigaChat слишком длинный и был обрезан. Попробуйте еще раз.")
        }
        
        // Проверка на дублирующиеся скобки (частая ошибка)
        val openBraces = rawJson.count { it == '{' }
        val closeBraces = rawJson.count { it == '}' }
        if (openBraces != closeBraces) {
            android.util.Log.e("GigaChat", "⚠️ Несбалансированные скобки: {=$openBraces, }=$closeBraces")
        }

        return try {
            Gson().fromJson(rawJson, MealPlan::class.java)
        } catch (e: Exception) {
            android.util.Log.e("GigaChat", "❌ Ошибка парсинга JSON: ${e.message}")
            android.util.Log.e("GigaChat", "JSON около ошибки: ${rawJson.take(500)}...")
            throw Exception("Некорректный формат ответа от AI. Попробуйте еще раз.")
        }
    }
    
    private suspend fun generateRecipeImageUrl(recipeTitle: String, ingredients: List<String> = emptyList()): String {
        return withContext(Dispatchers.IO) {
            try {
                // Строим поисковый запрос на основе названия и ингредиентов
                val searchQuery = buildFoodSearchQuery(recipeTitle, ingredients)
                android.util.Log.d("GigaChat", "Поиск изображения для: '$recipeTitle' | Запрос: '$searchQuery'")
                
                // Используем Unsplash API для поиска по ключевым словам
                val unsplashResponse = UnsplashClient.api.searchPhotos(
                    query = searchQuery,
                    perPage = 5,
                    orientation = "landscape"
                )
                
                // Берем первое изображение из результатов или используем fallback
                val imageUrl = if (unsplashResponse.results.isNotEmpty()) {
                    val selectedImage = unsplashResponse.results.first()
                    android.util.Log.d("GigaChat", "✓ Найдено изображение: ${selectedImage.urls.regular}")
                    selectedImage.urls.regular
                } else {
                    android.util.Log.w("GigaChat", "Нет результатов поиска, используем fallback")
                    getFallbackImageUrl(recipeTitle)
                }
                imageUrl
            } catch (e: Exception) {
                android.util.Log.e("GigaChat", "Ошибка получения изображения из Unsplash", e)
                getFallbackImageUrl(recipeTitle)
            }
        }
    }
    
    /**
     * Формирует поисковый запрос для Unsplash на основе названия рецепта и ингредиентов
     */
    private fun buildFoodSearchQuery(recipeTitle: String, ingredients: List<String> = emptyList()): String {
        val dishTypes = mapOf(
            "салат" to "salad",
            "суп" to "soup",
            "борщ" to "soup",
            "каша" to "oatmeal breakfast",
            "пюре" to "mashed",
            "смузи" to "smoothie bowl",
            "коктейль" to "drink",
            "напиток" to "drink",
            "десерт" to "dessert",
            "торт" to "cake dessert",
            "пирог" to "pie",
            "блины" to "pancakes",
            "оладьи" to "pancakes",
            "сырники" to "pancakes",
            "запеканка" to "casserole",
            "рагу" to "stew",
            "жаркое" to "roast",
            "котлеты" to "meatballs",
            "шашлык" to "kebab grill",
            "плов" to "rice pilaf",
            "паста" to "pasta",
            "спагетти" to "pasta spaghetti",
            "пицца" to "pizza",
            "бургер" to "burger",
            "сэндвич" to "sandwich",
            "тост" to "toast",
            "омлет" to "omelette",
            "яичница" to "eggs breakfast"
        )
        
        val ingredientsMap = mapOf(
            "помидор" to "tomato",
            "помидоры" to "tomato",
            "томатный" to "tomato",
            "огурец" to "cucumber",
            "картофель" to "potato",
            "картошка" to "potato",
            "морковь" to "carrot",
            "капуста" to "cabbage",
            "лук" to "onion",
            "луковый" to "onion",
            "чеснок" to "garlic",
            "перец" to "pepper",
            "баклажан" to "eggplant",
            "кабачок" to "zucchini",
            "тыква" to "pumpkin",
            "свекла" to "beet",
            "курица" to "chicken",
            "куриный" to "chicken",
            "говядина" to "beef",
            "свинина" to "pork",
            "рыба" to "fish",
            "лосось" to "salmon",
            "креветки" to "shrimp",
            "яйцо" to "egg",
            "яйца" to "egg",
            "яблоко" to "apple",
            "яблочный" to "apple",
            "клубника" to "strawberry",
            "малина" to "raspberry",
            "черника" to "blueberry",
            "апельсин" to "orange citrus",
            "апельсиновый" to "orange citrus",
            "банан" to "banana",
            "банановый" to "banana",
            "лимон" to "lemon citrus",
            "лимонный" to "lemon citrus",
            "лайм" to "lime citrus",
            "груша" to "pear",
            "грушевый" to "pear",
            "персик" to "peach",
            "персиковый" to "peach",
            "ананас" to "pineapple",
            "киви" to "kiwi",
            "манго" to "mango",
            "виноград" to "grapes",
            "гранат" to "pomegranate",
            "авокадо" to "avocado",
            "кокос" to "coconut",
            "дыня" to "melon",
            "арбуз" to "watermelon",
            "шоколад" to "chocolate",
            "шоколадный" to "chocolate",
            "сыр" to "cheese",
            "сырный" to "cheese",
            "грибы" to "mushroom",
            "грибной" to "mushroom",
            "мед" to "honey",
            "орехи" to "nuts",
            "ореховый" to "nuts"
        )
        
        val words = recipeTitle.lowercase().split(" ", "-")
        val translatedParts = mutableListOf<String>()
        
        // Ищем тип блюда
        var foundDish = false
        for (word in words) {
            if (!foundDish) {
                dishTypes[word]?.let { 
                    translatedParts.add(it)
                    foundDish = true
                }
            }
        }
        
        // Ищем ингредиенты из названия (максимум 1)
        var ingredientCount = 0
        for (word in words) {
            if (ingredientCount >= 1) break
            ingredientsMap[word]?.let {
                translatedParts.add(it)
                ingredientCount++
            }
        }
        
        // Добавляем ингредиенты из списка (максимум 2 дополнительных)
        val addedFromIngredients = mutableSetOf<String>()
        for (ingredient in ingredients.take(3)) {
            val ingredientWords = ingredient.lowercase().split(" ", ",", "-")
            for (word in ingredientWords) {
                if (addedFromIngredients.size >= 2) break
                ingredientsMap[word]?.let { translated ->
                    if (translated !in translatedParts && translated !in addedFromIngredients) {
                        translatedParts.add(translated)
                        addedFromIngredients.add(translated)
                    }
                }
            }
        }
        
        // Формируем финальный запрос - ВСЕГДА с едой
        return if (translatedParts.isNotEmpty()) {
            translatedParts.joinToString(" ") + " food"
        } else {
            "food meal dish"
        }
    }
    
    /**
     * Возвращает fallback изображение еды
     */
    private fun getFallbackImageUrl(recipeTitle: String): String {
        val imageId = (recipeTitle.hashCode().absoluteValue % 900) + 100
        return "https://picsum.photos/seed/recipe$imageId/800/600"
    }
}
