package com.example.diplom.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.diplom.data.local.entity.FridgeItemEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO для работы с ингредиентами в холодильнике
 */
@Dao
interface FridgeItemDao {
    
    /**
     * Получить все ингредиенты
     */
    @Query("SELECT * FROM fridge_items ORDER BY category, name")
    fun getAllItems(): Flow<List<FridgeItemEntity>>
    
    /**
     * Получить ингредиенты по категории
     */
    @Query("SELECT * FROM fridge_items WHERE category = :category ORDER BY name")
    fun getItemsByCategory(category: String): Flow<List<FridgeItemEntity>>
    
    /**
     * Получить ингредиент по ID
     */
    @Query("SELECT * FROM fridge_items WHERE id = :id")
    suspend fun getItemById(id: Int): FridgeItemEntity?
    
    /**
     * Поиск ингредиентов по названию
     */
    @Query("SELECT * FROM fridge_items WHERE name LIKE '%' || :query || '%' ORDER BY name")
    fun searchItems(query: String): Flow<List<FridgeItemEntity>>
    
    /**
     * Получить ингредиенты, срок которых истекает в течение N дней
     */
    @Query("""
        SELECT * FROM fridge_items 
        WHERE expiresAt IS NOT NULL 
        AND expiresAt <= :futureTimestamp
        ORDER BY expiresAt ASC
    """)
    fun getExpiringItems(futureTimestamp: Long): Flow<List<FridgeItemEntity>>
    
    /**
     * Добавить ингредиент
     */
    @Insert
    suspend fun insertItem(item: FridgeItemEntity): Long
    
    /**
     * Добавить несколько ингредиентов
     */
    @Insert
    suspend fun insertItems(items: List<FridgeItemEntity>)
    
    /**
     * Обновить ингредиент
     */
    @Update
    suspend fun updateItem(item: FridgeItemEntity)
    
    /**
     * Удалить ингредиент
     */
    @Delete
    suspend fun deleteItem(item: FridgeItemEntity)
    
    /**
     * Удалить ингредиент по ID
     */
    @Query("DELETE FROM fridge_items WHERE id = :id")
    suspend fun deleteItemById(id: Int)
    
    /**
     * Очистить весь холодильник
     */
    @Query("DELETE FROM fridge_items")
    suspend fun clearFridge()
    
    /**
     * Получить количество ингредиентов
     */
    @Query("SELECT COUNT(*) FROM fridge_items")
    fun getItemCount(): Flow<Int>
    
    /**
     * Получить несинхронизированные ингредиенты
     */
    @Query("SELECT * FROM fridge_items WHERE isSynced = 0")
    suspend fun getUnsyncedItems(): List<FridgeItemEntity>
    
    /**
     * Получить все ингредиенты один раз (без Flow)
     */
    @Query("SELECT * FROM fridge_items ORDER BY category, name")
    suspend fun getAllItemsOnce(): List<FridgeItemEntity>
    
    /**
     * Получить ингредиенты, которые заканчиваются
     */
    @Query("SELECT * FROM fridge_items WHERE isRunningLow = 1 ORDER BY name")
    fun getRunningLowItems(): Flow<List<FridgeItemEntity>>
    
    /**
     * Обновить статус "заканчивается"
     */
    @Query("UPDATE fridge_items SET isRunningLow = :isRunningLow WHERE id = :id")
    suspend fun updateRunningLowStatus(id: Int, isRunningLow: Boolean)
}
