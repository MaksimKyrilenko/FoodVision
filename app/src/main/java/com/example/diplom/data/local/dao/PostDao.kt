package com.example.diplom.data.local.dao

import androidx.room.*
import com.example.diplom.data.local.entity.PostEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PostDao {
    
    @Query("SELECT * FROM posts ORDER BY createdAt DESC")
    fun getAllPosts(): Flow<List<PostEntity>>
    
    @Query("SELECT * FROM posts WHERE authorId = :authorId ORDER BY createdAt DESC")
    fun getPostsByAuthor(authorId: String): Flow<List<PostEntity>>
    
    @Query("SELECT * FROM posts WHERE id = :postId")
    suspend fun getPostById(postId: Int): PostEntity?
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPost(post: PostEntity): Long
    
    @Delete
    suspend fun deletePost(post: PostEntity)
    
    @Query("UPDATE posts SET likesCount = :likesCount, isLiked = :isLiked WHERE id = :postId")
    suspend fun updateLikeStatus(postId: Int, likesCount: Int, isLiked: Boolean)
    
    @Query("SELECT COUNT(*) FROM posts WHERE authorId = :authorId")
    suspend fun getPostsCountByAuthor(authorId: String): Int
}
