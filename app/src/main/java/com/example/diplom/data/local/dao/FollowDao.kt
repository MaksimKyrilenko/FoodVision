package com.example.diplom.data.local.dao

import androidx.room.*
import com.example.diplom.data.local.entity.FollowEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FollowDao {
    
    @Query("SELECT * FROM follows WHERE followerId = :userId")
    fun getFollowing(userId: String): Flow<List<FollowEntity>>
    
    @Query("SELECT * FROM follows WHERE followingId = :userId")
    fun getFollowers(userId: String): Flow<List<FollowEntity>>
    
    @Query("SELECT EXISTS(SELECT 1 FROM follows WHERE followerId = :followerId AND followingId = :followingId)")
    suspend fun isFollowing(followerId: String, followingId: String): Boolean
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun follow(follow: FollowEntity)
    
    @Query("DELETE FROM follows WHERE followerId = :followerId AND followingId = :followingId")
    suspend fun unfollow(followerId: String, followingId: String)
    
    @Query("SELECT COUNT(*) FROM follows WHERE followerId = :userId")
    suspend fun getFollowingCount(userId: String): Int
    
    @Query("SELECT COUNT(*) FROM follows WHERE followingId = :userId")
    suspend fun getFollowersCount(userId: String): Int
}
