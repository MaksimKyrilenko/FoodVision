package com.example.diplom.data.local.dao

import androidx.room.*
import com.example.diplom.data.local.entity.LikeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LikeDao {
    
    @Query("SELECT * FROM likes WHERE userId = :userId")
    fun getUserLikes(userId: String): Flow<List<LikeEntity>>
    
    @Query("SELECT * FROM likes WHERE postId = :postId")
    fun getPostLikes(postId: Int): Flow<List<LikeEntity>>
    
    @Query("SELECT EXISTS(SELECT 1 FROM likes WHERE userId = :userId AND postId = :postId)")
    suspend fun isLiked(userId: String, postId: Int): Boolean
    
    @Query("SELECT COUNT(*) FROM likes WHERE postId = :postId")
    suspend fun getLikesCount(postId: Int): Int
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLike(like: LikeEntity)
    
    @Query("DELETE FROM likes WHERE userId = :userId AND postId = :postId")
    suspend fun deleteLike(userId: String, postId: Int)
    
    @Query("DELETE FROM likes WHERE postId = :postId")
    suspend fun deletePostLikes(postId: Int)
}
