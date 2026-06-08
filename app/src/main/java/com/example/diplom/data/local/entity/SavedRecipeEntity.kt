package com.example.diplom.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_recipes")
data class SavedRecipeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val recipeId: String, // ID рецепта из Supabase или локальный
    val title: String,
    val description: String?,
    val imageUrl: String?,
    val cookingTime: Int?,
    val difficulty: String?,
    val isPinned: Boolean = false,
    val savedAt: Long = System.currentTimeMillis()
)
