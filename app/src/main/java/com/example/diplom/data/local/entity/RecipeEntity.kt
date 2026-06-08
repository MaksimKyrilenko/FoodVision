package com.example.diplom.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import com.example.diplom.data.local.Converters

@Entity(tableName = "recipes")
@TypeConverters(Converters::class)
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val title: String,
    val description: String,
    val cookTime: Int,
    val servings: Int,
    val cuisine: String,
    val mealType: String,
    val tags: List<String>,
    val ingredientsJson: String, // JSON строка с ингредиентами
    val steps: List<String>,
    val imageUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false,
    val isPinned: Boolean = false
)
