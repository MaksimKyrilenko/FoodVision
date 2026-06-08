package com.example.diplom.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDateTime

/**
 * Entity для хранения ингредиентов в холодильнике
 */
@Entity(tableName = "fridge_items")
data class FridgeItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    
    val name: String,
    val category: String,  // овощи, мясо, молочное, крупы, прочее
    val quantity: Float,
    val unit: String,  // шт, г, л, мл
    val expiresAt: Long? = null,  // timestamp
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    
    // Флаг "заканчивается"
    val isRunningLow: Boolean = false,
    
    // Дополнительная информация
    val calories: Float = 0f,
    val protein: Float = 0f,
    val fat: Float = 0f,
    val carbs: Float = 0f,
    
    // Для синхронизации с Supabase
    val supabaseId: Int? = null,
    val isSynced: Boolean = false
)

/**
 * Категории ингредиентов
 */
enum class IngredientCategory(val displayName: String) {
    VEGETABLES("Овощи и фрукты"),
    MEAT("Мясо и рыба"),
    DAIRY("Молочное"),
    GRAINS("Крупы и бакалея"),
    OTHER("Прочее")
}

/**
 * Единицы измерения
 */
enum class MeasurementUnit(val displayName: String, val abbreviation: String) {
    PIECES("Штуки", "шт"),
    GRAMS("Граммы", "г"),
    MILLILITERS("Миллилитры", "мл"),
    LITERS("Литры", "л"),
    KILOGRAMS("Килограммы", "кг")
}
