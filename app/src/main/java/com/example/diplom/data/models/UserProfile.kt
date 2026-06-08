package com.example.diplom.data.models

import com.google.gson.annotations.SerializedName
import java.time.LocalDateTime

/**
 * Модель профиля пользователя
 */
data class UserProfile(
    @SerializedName("id")
    val id: String,
    
    @SerializedName("user_id")
    val userId: String,
    
    @SerializedName("name")
    val name: String = "",
    
    @SerializedName("avatar_url")
    val avatarUrl: String? = null,
    
    @SerializedName("bio")
    val bio: String = "",
    
    @SerializedName("dietary_preferences")
    val dietaryPreferences: List<String> = emptyList(),
    
    @SerializedName("allergies")
    val allergies: List<String> = emptyList(),
    
    @SerializedName("created_at")
    val createdAt: String? = null,
    
    @SerializedName("updated_at")
    val updatedAt: String? = null
)

/**
 * Диетические предпочтения
 */
enum class DietaryPreference(val displayName: String) {
    VEGETARIAN("Вегетарианец"),
    VEGAN("Веган"),
    GLUTEN_FREE("Без глютена"),
    LACTOSE_FREE("Без лактозы"),
    KETO("Кето"),
    HALAL("Халяль")
}

/**
 * Аллергены
 */
enum class Allergen(val displayName: String) {
    NUTS("Орехи"),
    SEAFOOD("Морепродукты"),
    EGGS("Яйца"),
    DAIRY("Молочные продукты"),
    GLUTEN("Глютен"),
    SOY("Соя"),
    SESAME("Кунжут"),
    MUSTARD("Горчица")
}
