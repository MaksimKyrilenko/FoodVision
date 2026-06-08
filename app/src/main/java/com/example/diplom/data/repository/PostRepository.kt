package com.example.diplom.data.repository

import com.example.diplom.data.local.dao.FollowDao
import com.example.diplom.data.local.dao.PostDao
import com.example.diplom.data.local.entity.FollowEntity
import com.example.diplom.data.local.entity.PostEntity
import com.example.diplom.data.supabase.SupabasePost
import com.example.diplom.data.supabase.SupabaseRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

class PostRepository(
    private val postDao: PostDao,
    private val followDao: FollowDao,
    private val likeDao: com.example.diplom.data.local.dao.LikeDao
) {
    
    private val supabaseRepo = SupabaseRepository()
    
    companion object {
        private const val TAG = "PostRepository"
        private const val MAX_RETRIES = 2
        private const val RETRY_DELAY_MS = 1000L
    }
    
    /**
     * Вспомогательная функция для повторных попыток при таймауте
     */
    private suspend fun <T> retryOnTimeout(
        maxRetries: Int = MAX_RETRIES,
        delayMs: Long = RETRY_DELAY_MS,
        block: suspend () -> Result<T>
    ): Result<T> {
        var lastException: Exception? = null
        
        repeat(maxRetries) { attempt ->
            try {
                val result = block()
                if (result.isSuccess) {
                    return result
                }
                lastException = result.exceptionOrNull() as? Exception
            } catch (e: java.net.SocketTimeoutException) {
                android.util.Log.w(TAG, "Attempt ${attempt + 1}/$maxRetries failed with timeout")
                lastException = e
                if (attempt < maxRetries - 1) {
                    kotlinx.coroutines.delay(delayMs)
                }
            } catch (e: Exception) {
                return Result.failure(e)
            }
        }
        
        return Result.failure(lastException ?: Exception("Unknown error"))
    }
    
    fun getAllPosts(): Flow<List<PostEntity>> = flow {
        // Сначала показываем локальные данные
        postDao.getAllPosts().collect { localPosts ->
            emit(localPosts)
        }
        
        // Затем синхронизируем с Supabase
        try {
            val result = supabaseRepo.getSocialFeed()
            result.onSuccess { feedItems ->
                // Конвертируем и сохраняем в локальную БД
                feedItems.forEach { feedItem ->
                    val localPost = feedItem.toLocalEntity()
                    postDao.insertPost(localPost)
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("PostRepository", "Sync error", e)
        }
    }
    
    fun getAllPostsWithLikeStatus(userId: String): Flow<List<PostEntity>> = flow {
        postDao.getAllPosts().collect { posts ->
            // Обновляем статус лайка и подписки для каждого поста
            val postsWithStatus = posts.map { post ->
                val isLiked = likeDao.isLiked(userId, post.id)
                val isFollowing = if (post.authorId != userId) {
                    followDao.isFollowing(userId, post.authorId)
                } else {
                    false // Не показываем кнопку подписки для своих постов
                }
                post.copy(isLiked = isLiked, isFollowing = isFollowing)
            }
            emit(postsWithStatus)
        }
        
        // Синхронизируем с Supabase в фоне
        try {
            // Загружаем посты (они уже содержат likes_count из Supabase)
            val result = supabaseRepo.getSocialFeed()
            result.onSuccess { feedItems ->
                feedItems.forEach { feedItem ->
                    val localPost = feedItem.toLocalEntity()
                    postDao.insertPost(localPost)
                }
            }
            
            // Загружаем лайки пользователя
            val likesResult = supabaseRepo.getUserLikes(userId)
            likesResult.onSuccess { likes ->
                // Сохраняем лайки пользователя
                likes.forEach { like ->
                    likeDao.insertLike(
                        com.example.diplom.data.local.entity.LikeEntity(
                            userId = like.userId,
                            postId = like.postId
                        )
                    )
                }
                android.util.Log.d(TAG, "✓ Synced ${likes.size} likes from Supabase")
            }
            
            // Загружаем подписки пользователя
            val followsResult = supabaseRepo.getUserFollows(userId)
            followsResult.onSuccess { follows ->
                // Сохраняем подписки пользователя
                follows.forEach { follow ->
                    followDao.follow(
                        FollowEntity(
                            followerId = follow.followerId,
                            followingId = follow.followingId
                        )
                    )
                }
                android.util.Log.d(TAG, "✓ Synced ${follows.size} follows from Supabase")
            }
        } catch (e: Exception) {
            android.util.Log.e("PostRepository", "Sync error", e)
        }
    }
    
    fun getPostsByAuthorWithLikeStatus(authorId: String, userId: String): Flow<List<PostEntity>> = flow {
        postDao.getPostsByAuthor(authorId).collect { posts ->
            // Обновляем статус лайка и подписки для каждого поста
            val postsWithStatus = posts.map { post ->
                val isLiked = likeDao.isLiked(userId, post.id)
                val isFollowing = if (post.authorId != userId) {
                    followDao.isFollowing(userId, post.authorId)
                } else {
                    false
                }
                post.copy(isLiked = isLiked, isFollowing = isFollowing)
            }
            emit(postsWithStatus)
        }
    }
    
    suspend fun checkLikeStatus(userId: String, postId: Int): Boolean = withContext(Dispatchers.IO) {
        likeDao.isLiked(userId, postId)
    }
    
    suspend fun getLikesCount(postId: Int): Int = withContext(Dispatchers.IO) {
        likeDao.getLikesCount(postId)
    }
    
    fun getPostsByAuthor(authorId: String): Flow<List<PostEntity>> {
        return postDao.getPostsByAuthor(authorId)
    }
    
    suspend fun createPost(
        post: PostEntity, 
        ingredients: List<String> = emptyList(), 
        steps: List<String> = emptyList()
    ): Result<Long> = withContext(Dispatchers.IO) {
        try {
            // Сохраняем локально
            val localId = postDao.insertPost(post)
            android.util.Log.d("PostRepository", "Post saved locally with ID: $localId")
            
            // Синхронизируем с Supabase
            try {
                android.util.Log.d("PostRepository", "Starting Supabase sync...")
                android.util.Log.d("PostRepository", "Author ID: ${post.authorId}")
                android.util.Log.d("PostRepository", "Recipe title: ${post.recipeTitle}")
                android.util.Log.d("PostRepository", "Ingredients: $ingredients")
                android.util.Log.d("PostRepository", "Steps: $steps")
                
                val result = supabaseRepo.createPost(
                    authorId = post.authorId,
                    title = post.recipeTitle,
                    description = post.recipeDescription ?: "",
                    imageUrl = post.recipeImageUrl,
                    ingredients = ingredients,
                    steps = steps,
                    caption = post.caption
                )
                
                result.onSuccess { postId ->
                    android.util.Log.d("PostRepository", "✓ Post synced to Supabase! Post ID: $postId")
                }
                
                result.onFailure { error ->
                    android.util.Log.e("PostRepository", "✗ Supabase sync failed: ${error.message}", error)
                }
            } catch (e: Exception) {
                android.util.Log.e("PostRepository", "✗ Supabase sync exception", e)
            }
            
            Result.success(localId)
        } catch (e: Exception) {
            android.util.Log.e("PostRepository", "✗ Failed to create post", e)
            Result.failure(e)
        }
    }
    
    suspend fun deletePost(post: PostEntity): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            postDao.deletePost(post)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun toggleLike(postId: Int, userId: String, currentLikesCount: Int, isLiked: Boolean): Result<Unit> = 
        withContext(Dispatchers.IO) {
            try {
                android.util.Log.d(TAG, "=== Toggle Like Start ===")
                android.util.Log.d(TAG, "postId=$postId, userId=$userId")
                android.util.Log.d(TAG, "currentLikesCount=$currentLikesCount, isLiked=$isLiked")
                
                // Мгновенно обновляем локально для быстрого отклика UI
                val newLikesCount = if (isLiked) currentLikesCount - 1 else currentLikesCount + 1
                val newIsLiked = !isLiked
                
                postDao.updateLikeStatus(postId, newLikesCount, newIsLiked)
                
                // Обновляем таблицу likes для отслеживания статуса
                if (newIsLiked) {
                    likeDao.insertLike(
                        com.example.diplom.data.local.entity.LikeEntity(
                            userId = userId,
                            postId = postId
                        )
                    )
                } else {
                    likeDao.deleteLike(userId, postId)
                }
                
                android.util.Log.d(TAG, "✓ Like toggled locally: isLiked=$newIsLiked, count=$newLikesCount")
                
                // Синхронизируем с Supabase (не блокируем UI при ошибке)
                try {
                    android.util.Log.d(TAG, "Starting Supabase sync...")
                    
                    val syncResult = retryOnTimeout {
                        if (newIsLiked) {
                            android.util.Log.d(TAG, "Adding like to Supabase...")
                            supabaseRepo.likePost(postId, userId)
                        } else {
                            android.util.Log.d(TAG, "Removing like from Supabase...")
                            supabaseRepo.unlikePost(postId, userId)
                        }
                    }
                    
                    if (syncResult.isSuccess) {
                        android.util.Log.d(TAG, "✓ Like synced to Supabase successfully")
                        // Триггер в Supabase автоматически обновил likes_count
                        // Локальный счётчик уже корректен, дополнительный запрос не нужен
                    } else {
                        android.util.Log.w(TAG, "⚠️ Failed to sync like after retries: ${syncResult.exceptionOrNull()?.message}")
                    }
                } catch (e: java.net.SocketTimeoutException) {
                    android.util.Log.w(TAG, "⚠️ Supabase sync timeout - keeping local changes")
                } catch (e: Exception) {
                    android.util.Log.w(TAG, "⚠️ Supabase sync error: ${e.message}")
                }
                
                android.util.Log.d(TAG, "=== Toggle Like End ===")
                Result.success(Unit)
            } catch (e: Exception) {
                android.util.Log.e(TAG, "Error toggling like", e)
                Result.failure(e)
            }
        }
    
    suspend fun toggleFollow(currentUserId: String, targetUserId: String): Result<Boolean> = 
        withContext(Dispatchers.IO) {
            try {
                android.util.Log.d("PostRepository", "=== Toggle Follow Start ===")
                android.util.Log.d("PostRepository", "currentUserId=$currentUserId, targetUserId=$targetUserId")
                
                val isFollowing = followDao.isFollowing(currentUserId, targetUserId)
                android.util.Log.d("PostRepository", "Current follow status: $isFollowing")
                
                // Обновляем локально
                if (isFollowing) {
                    followDao.unfollow(currentUserId, targetUserId)
                    android.util.Log.d("PostRepository", "✓ Unfollowed locally")
                } else {
                    followDao.follow(FollowEntity(
                        followerId = currentUserId,
                        followingId = targetUserId
                    ))
                    android.util.Log.d("PostRepository", "✓ Followed locally")
                }
                
                val newFollowStatus = !isFollowing
                
                // Синхронизируем с Supabase (не блокируем при ошибке)
                try {
                    android.util.Log.d("PostRepository", "Starting Supabase sync...")
                    
                    val syncResult = retryOnTimeout {
                        if (newFollowStatus) {
                            supabaseRepo.followUser(currentUserId, targetUserId)
                        } else {
                            supabaseRepo.unfollowUser(currentUserId, targetUserId)
                        }
                    }
                    
                    if (syncResult.isSuccess) {
                        android.util.Log.d("PostRepository", "✓ Follow synced to Supabase successfully")
                    } else {
                        android.util.Log.w("PostRepository", "⚠️ Failed to sync follow after retries: ${syncResult.exceptionOrNull()?.message}")
                    }
                } catch (e: java.net.SocketTimeoutException) {
                    android.util.Log.w("PostRepository", "⚠️ Supabase sync timeout - keeping local changes")
                } catch (e: Exception) {
                    android.util.Log.w("PostRepository", "⚠️ Supabase sync error: ${e.message}")
                }
                
                android.util.Log.d("PostRepository", "=== Toggle Follow End ===")
                Result.success(newFollowStatus)
            } catch (e: Exception) {
                android.util.Log.e("PostRepository", "Error toggling follow", e)
                Result.failure(e)
            }
        }
    
    fun isFollowing(currentUserId: String, targetUserId: String): Flow<Boolean> = flow {
        emit(followDao.isFollowing(currentUserId, targetUserId))
    }
    
    fun getFollowersCount(userId: String): Flow<Int> = flow {
        val count = followDao.getFollowersCount(userId)
        android.util.Log.d(TAG, "getFollowersCount for $userId: $count")
        emit(count)
    }
    
    fun getFollowingCount(userId: String): Flow<Int> = flow {
        val count = followDao.getFollowingCount(userId)
        android.util.Log.d(TAG, "getFollowingCount for $userId: $count")
        emit(count)
    }
    
    fun getPostsCount(userId: String): Flow<Int> = flow {
        emit(postDao.getPostsCountByAuthor(userId))
    }
    
    /**
     * Синхронизировать подписки пользователя с Supabase
     */
    suspend fun syncFollows(userId: String) = withContext(Dispatchers.IO) {
        try {
            android.util.Log.d(TAG, "Syncing follows for user $userId...")
            val followsResult = supabaseRepo.getUserFollows(userId)
            followsResult.onSuccess { follows ->
                // Сохраняем подписки пользователя
                follows.forEach { follow ->
                    followDao.follow(
                        FollowEntity(
                            followerId = follow.followerId,
                            followingId = follow.followingId
                        )
                    )
                }
                android.util.Log.d(TAG, "✓ Synced ${follows.size} follows from Supabase")
            }
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to sync follows", e)
        }
    }
}

// Extension functions для конвертации между моделями
private fun com.example.diplom.data.supabase.SocialFeedItem.toLocalEntity(): PostEntity {
    return PostEntity(
        id = this.id,
        authorId = this.authorId,
        authorName = this.authorName,
        authorAvatar = this.authorAvatar,
        recipeId = this.id,
        recipeTitle = this.recipeTitle,
        recipeDescription = this.recipeDescription ?: "",
        recipeImageUrl = this.recipeImageUrl,
        recipeIngredients = this.recipeIngredients,
        recipeSteps = this.recipeSteps,
        caption = this.caption,
        likesCount = this.likesCount,
        isLiked = false, // Будет обновлено при проверке лайков
        isFollowing = false, // Будет обновлено при проверке подписок
        createdAt = System.currentTimeMillis()
    )
}
