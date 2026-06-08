package com.example.diplom.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entity для хранения плана питания в Room Database
 */
@Entity(tableName = "meal_plans")
data class MealPlanEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    // Название плана (можно сохранить несколько)
    val name: String = "План на неделю",

    // JSON с данными плана
    val planJson: String,

    // Метаданные
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),

    // Флаг активности (текущий план)
    val isActive: Boolean = true,

    // Статистика
    val totalCaloriesPerDay: Int = 0,
    val totalDays: Int = 7
)
