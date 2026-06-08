package com.example.diplom.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "posts")
data class PostEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val authorId: String, // ID автора
    val authorName: String,
    val authorAvatar: String?,
    val recipeId: Int, // Ссылка на рецепт
    val recipeTitle: String,
    val recipeDescription: String,
    val recipeImageUrl: String?,
    val recipeIngredients: String? = null, // JSON строка с ингредиентами
    val recipeSteps: String? = null, // JSON строка с шагами
    val caption: String, // Подпись к посту
    val likesCount: Int = 0,
    val isLiked: Boolean = false,
    val isFollowing: Boolean = false, // Статус подписки на автора
    val createdAt: Long = System.currentTimeMillis()
)
