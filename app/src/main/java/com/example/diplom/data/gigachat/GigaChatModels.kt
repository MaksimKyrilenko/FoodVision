package com.example.diplom.data.gigachat

import com.google.gson.annotations.SerializedName

data class TokenResponse(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("expires_at") val expiresAt: Long
)

data class ChatRequest(
    val model: String = "GigaChat",
    val messages: List<GigaMessage>,
    @SerializedName("max_tokens") val maxTokens: Int = 1500,
    val temperature: Double = 0.7
)

data class GigaMessage(
    val role: String,
    val content: String
)

data class ChatResponse(
    val choices: List<GigaChoice>
)

data class GigaChoice(
    val message: GigaMessage
)

data class Recipe(
    val title: String,
    val description: String,
    @SerializedName("cook_time") val cookTime: Int,
    val servings: Int,
    val cuisine: String,
    @SerializedName("meal_type") val mealType: String,
    val tags: List<String>,
    val ingredients: List<RecipeIngredient>,
    val steps: List<String>,
    @SerializedName("image_url") val imageUrl: String? = null
)

data class RecipeIngredient(
    val name: String,
    val amount: String,
    @SerializedName("in_fridge") val inFridge: Boolean = false
)

/**
 * Модель плана питания на неделю
 */
data class MealPlan(
    val days: List<DayPlan>,
    @SerializedName("missing_ingredients") val missingIngredients: List<MissingIngredient> = emptyList(),
    @SerializedName("shopping_list") val shoppingList: ShoppingList? = null
)

/**
 * План на один день (завтрак, обед, ужин)
 */
data class DayPlan(
    val day: String,
    val breakfast: Meal,
    val lunch: Meal,
    val dinner: Meal
)

/**
 * Одно блюдо (завтрак/обед/ужин)
 */
data class Meal(
    val name: String,
    val description: String,
    val calories: Int,
    @SerializedName("cook_time") val cookTime: Int,
    val ingredients: List<RecipeIngredient>,
    @SerializedName("from_fridge") val fromFridge: List<RecipeIngredient> = emptyList(),
    val steps: List<String> = emptyList()
)

/**
 * Отсутствующий ингредиент (который нужно купить)
 */
data class MissingIngredient(
    val name: String,
    val amount: String,
    val days: List<String>,
    val reason: String
)

/**
 * Список покупок сгруппированный по категориям
 */
data class ShoppingList(
    val categories: List<ShoppingCategory>
)

data class ShoppingCategory(
    val name: String,
    val items: List<ShoppingItem>
)

data class ShoppingItem(
    val name: String,
    val amount: String,
    val urgent: Boolean = false
)
