package com.example.diplom.data.supabase

import android.util.Log
import com.example.diplom.data.SupabaseClient
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SupabaseRepository {
    
    private val api: PostsApi by lazy {
        if (!SupabaseClient.isInitialized()) {
            throw IllegalStateException("SupabaseClient not initialized!")
        }
        SupabaseClient.retrofit.create(PostsApi::class.java)
    }
    
    private val gson = Gson()
    
    // ==================== SOCIAL FEED ====================
    
    suspend fun getSocialFeed(): Result<List<SocialFeedItem>> = withContext(Dispatchers.IO) {
        try {
            val response = api.getSocialFeed()
            if (response.isSuccessful && response.body() != null) {
                Log.d("SupabaseRepo", "✓ Loaded ${response.body()!!.size} posts from feed")
                Result.success(response.body()!!)
            } else {
                Log.e("SupabaseRepo", "Error loading feed: ${response.code()}")
                Result.failure(Exception("HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Log.e("SupabaseRepo", "Error loading feed", e)
            Result.failure(e)
        }
    }
    
    // ==================== POSTS ====================
    
    suspend fun createPost(
        authorId: String,
        title: String,
        description: String,
        imageUrl: String?,
        ingredients: List<String>,
        steps: List<String>,
        caption: String
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            Log.d("SupabaseRepo", "=== Creating post ===")
            Log.d("SupabaseRepo", "Author ID: $authorId")
            Log.d("SupabaseRepo", "Title: $title")
            Log.d("SupabaseRepo", "Caption: $caption")
            
            val post = SupabasePost(
                authorId = authorId,
                recipeTitle = title,
                recipeDescription = description,
                recipeImageUrl = imageUrl,
                recipeIngredients = gson.toJson(ingredients),
                recipeSteps = gson.toJson(steps),
                caption = caption,
                isPublished = true
            )
            
            val response = api.createPost(post)
            
            if (!response.isSuccessful) {
                val errorBody = response.errorBody()?.string()
                Log.e("SupabaseRepo", "Post creation failed: ${response.code()}")
                Log.e("SupabaseRepo", "Error body: $errorBody")
                return@withContext Result.failure(Exception("Failed: ${response.code()} - $errorBody"))
            }
            
            val postList = response.body()
            if (postList == null || postList.isEmpty()) {
                Log.e("SupabaseRepo", "Response is empty")
                return@withContext Result.failure(Exception("Empty response"))
            }
            
            val createdPost = postList[0]
            val postId = createdPost.id
            
            if (postId == null) {
                Log.e("SupabaseRepo", "Post ID is null")
                return@withContext Result.failure(Exception("Post ID is null"))
            }
            
            Log.d("SupabaseRepo", "✓ Post created with ID: $postId")
            Result.success(postId)
        } catch (e: Exception) {
            Log.e("SupabaseRepo", "✗ Exception creating post", e)
            Result.failure(e)
        }
    }
    
    suspend fun deletePost(postId: Int): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = api.deletePost("eq.$postId")
            if (response.isSuccessful) {
                Log.d("SupabaseRepo", "✓ Post deleted")
                Result.success(Unit)
            } else {
                Log.e("SupabaseRepo", "Delete failed: ${response.code()}")
                Result.failure(Exception("HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Log.e("SupabaseRepo", "Error deleting post", e)
            Result.failure(e)
        }
    }
    
    // ==================== LIKES ====================
    
    suspend fun getUserLikes(userId: String): Result<List<SupabaseLike>> = withContext(Dispatchers.IO) {
        try {
            val response = api.getLikes("", "eq.$userId")
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                Log.e("SupabaseRepo", "Error loading likes: ${response.code()}")
                Result.failure(Exception("HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Log.e("SupabaseRepo", "Error loading likes", e)
            Result.failure(e)
        }
    }
    
    suspend fun getPostLikes(postId: Int): Result<List<SupabaseLike>> = withContext(Dispatchers.IO) {
        try {
            val response = api.getLikes("eq.$postId", "")
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!)
            } else {
                Log.e("SupabaseRepo", "Error loading post likes: ${response.code()}")
                Result.failure(Exception("HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Log.e("SupabaseRepo", "Error loading post likes", e)
            Result.failure(e)
        }
    }
    
    suspend fun likePost(postId: Int, userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            // Сначала проверяем, существует ли уже лайк
            val existingLikes = api.getLikes("eq.$postId", "eq.$userId")
            if (existingLikes.isSuccessful && existingLikes.body()?.isNotEmpty() == true) {
                Log.d("SupabaseRepo", "✓ Like already exists, skipping insert")
                return@withContext Result.success(Unit)
            }
            
            // Добавляем новый лайк
            val like = SupabaseLike(userId = userId, postId = postId)
            val response = api.createLike(like)
            if (response.isSuccessful) {
                Log.d("SupabaseRepo", "✓ Like added successfully")
                Result.success(Unit)
            } else if (response.code() == 409) {
                // Лайк уже существует (race condition) - это нормально
                Log.d("SupabaseRepo", "✓ Like already exists (409 - race condition)")
                Result.success(Unit)
            } else {
                val errorBody = response.errorBody()?.string()
                Log.e("SupabaseRepo", "Like failed: ${response.code()}, error: $errorBody")
                Result.failure(Exception("HTTP ${response.code()}: $errorBody"))
            }
        } catch (e: Exception) {
            Log.e("SupabaseRepo", "Error liking", e)
            Result.failure(e)
        }
    }
    
    suspend fun unlikePost(postId: Int, userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = api.deleteLike("eq.$postId", "eq.$userId")
            if (response.isSuccessful) {
                Log.d("SupabaseRepo", "✓ Like removed")
                Result.success(Unit)
            } else if (response.code() == 404) {
                // Лайк не найден - это нормально при удалении
                Log.d("SupabaseRepo", "✓ Like not found (404)")
                Result.success(Unit)
            } else {
                Log.e("SupabaseRepo", "Unlike failed: ${response.code()}")
                Result.failure(Exception("HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Log.e("SupabaseRepo", "Error unliking", e)
            Result.failure(e)
        }
    }
    
    suspend fun getPostLikesCount(postId: Int): Result<Int> = withContext(Dispatchers.IO) {
        try {
            Log.d("SupabaseRepo", "Fetching likes count for post $postId from social_feed view...")
            val response = api.getPostById("eq.$postId")
            if (response.isSuccessful) {
                val posts = response.body()
                Log.d("SupabaseRepo", "Response: ${posts?.size} posts found")
                if (posts != null && posts.isNotEmpty()) {
                    val likesCount = posts[0].likesCount
                    Log.d("SupabaseRepo", "✓ Got likes count for post $postId: $likesCount")
                    Result.success(likesCount)
                } else {
                    Log.e("SupabaseRepo", "Post $postId not found in social_feed view")
                    Result.failure(Exception("Post not found"))
                }
            } else {
                val errorBody = response.errorBody()?.string()
                Log.e("SupabaseRepo", "Get post failed: ${response.code()}, error: $errorBody")
                Result.failure(Exception("HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Log.e("SupabaseRepo", "Error getting post likes count", e)
            Result.failure(e)
        }
    }
    
    // ==================== FOLLOWS ====================
    
    suspend fun followUser(followerId: String, followingId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val follow = SupabaseFollow(followerId = followerId, followingId = followingId)
            val response = api.createFollow(follow)
            if (response.isSuccessful) {
                Result.success(Unit)
            } else if (response.code() == 409) {
                // Запись уже существует - это не ошибка
                Log.d("SupabaseRepo", "Follow already exists (409) - treating as success")
                Result.success(Unit)
            } else {
                Log.e("SupabaseRepo", "Follow failed: ${response.code()}")
                Result.failure(Exception("HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Log.e("SupabaseRepo", "Error following", e)
            Result.failure(e)
        }
    }
    
    suspend fun unfollowUser(followerId: String, followingId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = api.deleteFollow("eq.$followerId", "eq.$followingId")
            if (response.isSuccessful) {
                Result.success(Unit)
            } else {
                Log.e("SupabaseRepo", "Unfollow failed: ${response.code()}")
                Result.failure(Exception("HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Log.e("SupabaseRepo", "Error unfollowing", e)
            Result.failure(e)
        }
    }
    
    suspend fun getUserFollows(userId: String): Result<List<SupabaseFollow>> = withContext(Dispatchers.IO) {
        try {
            // Получаем все подписки где пользователь является подписчиком
            val response = api.getFollows("eq.$userId", "*")
            if (response.isSuccessful) {
                val follows = response.body() ?: emptyList()
                Log.d("SupabaseRepo", "✓ Loaded ${follows.size} follows for user $userId")
                Result.success(follows)
            } else {
                Log.e("SupabaseRepo", "Get follows failed: ${response.code()}")
                Result.failure(Exception("HTTP ${response.code()}"))
            }
        } catch (e: Exception) {
            Log.e("SupabaseRepo", "Error getting follows", e)
            Result.failure(e)
        }
    }
}
