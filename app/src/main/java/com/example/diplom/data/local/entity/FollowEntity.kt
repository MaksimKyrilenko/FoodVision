package com.example.diplom.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "follows")
data class FollowEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val followerId: String, // Кто подписался
    val followingId: String, // На кого подписались
    val createdAt: Long = System.currentTimeMillis()
)
