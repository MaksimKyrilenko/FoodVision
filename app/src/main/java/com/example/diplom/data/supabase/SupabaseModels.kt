package com.example.diplom.data.supabase

import com.google.gson.annotations.SerializedName

// Модель поста
data class SupabasePost(
    val id: Int? = null,
    @SerializedName("author_id") val authorId: String,
    @SerializedName("recipe_title") val recipeTitle: String,
    @SerializedName("recipe_description") val recipeDescription: String? = null,
    @SerializedName("recipe_image_url") val recipeImageUrl: String? = null,
    @SerializedName("recipe_time_minutes") val recipeTimeMinutes: Int? = null,
    @SerializedName("recipe_servings") val recipeServings: Int = 1,
    @SerializedName("recipe_ingredients") val recipeIngredients: String, // JSON string
    @SerializedName("recipe_steps") val recipeSteps: String, // JSON string
    @SerializedName("recipe_tags") val recipeTags: String? = null, // JSON string
    val caption: String = "", // Подпись для поста
    @SerializedName("likes_count") val likesCount: Int = 0,
    @SerializedName("is_published") val isPublished: Boolean = true,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null
)

// Модель для ленты (из view social_feed)
data class SocialFeedItem(
    val id: Int,
    @SerializedName("author_id") val authorId: String,
    @SerializedName("author_name") val authorName: String,
    @SerializedName("author_avatar") val authorAvatar: String? = null,
    @SerializedName("recipe_title") val recipeTitle: String,
    @SerializedName("recipe_description") val recipeDescription: String,
    @SerializedName("recipe_image_url") val recipeImageUrl: String? = null,
    @SerializedName("recipe_ingredients") val recipeIngredients: String? = null,
    @SerializedName("recipe_steps") val recipeSteps: String? = null,
    val caption: String,
    @SerializedName("likes_count") val likesCount: Int = 0,
    @SerializedName("created_at") val createdAt: String? = null
)

// Лайки для постов
data class SupabaseLike(
    val id: Int? = null,
    @SerializedName("user_id") val userId: String,
    @SerializedName("post_id") val postId: Int,
    @SerializedName("created_at") val createdAt: String? = null
)

// Подписки
data class SupabaseFollow(
    val id: Int? = null,
    @SerializedName("follower_id") val followerId: String,
    @SerializedName("following_id") val followingId: String,
    @SerializedName("created_at") val createdAt: String? = null
)

// Профиль пользователя
data class SupabaseProfile(
    val id: String? = null,
    @SerializedName("user_id") val userId: String,
    val name: String,
    @SerializedName("avatar_url") val avatarUrl: String? = null,
    val bio: String? = null,
    @SerializedName("created_at") val createdAt: String? = null
)
