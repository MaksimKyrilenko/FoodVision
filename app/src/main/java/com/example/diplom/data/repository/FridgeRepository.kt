package com.example.diplom.data.repository

import android.util.Log
import com.example.diplom.data.local.dao.FridgeItemDao
import com.example.diplom.data.local.entity.FridgeItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Репозиторий для работы с холодильником
 */
class FridgeRepository(private val fridgeItemDao: FridgeItemDao) {
    
    companion object {
        private const val TAG = "FridgeRepository"
    }
    
    /**
     * Получить все ингредиенты
     */
    fun getAllItems(): Flow<List<FridgeItemEntity>> {
        Log.d(TAG, "Получение всех ингредиентов")
        return fridgeItemDao.getAllItems()
    }
    
    /**
     * Получить ингредиенты по категории
     */
    fun getItemsByCategory(category: String): Flow<List<FridgeItemEntity>> {
        Log.d(TAG, "Получение ингредиентов категории: $category")
        return fridgeItemDao.getItemsByCategory(category)
    }
    
    /**
     * Поиск ингредиентов
     */
    fun searchItems(query: String): Flow<List<FridgeItemEntity>> {
        Log.d(TAG, "Поиск ингредиентов: $query")
        return fridgeItemDao.searchItems(query)
    }
    
    /**
     * Получить ингредиенты, срок которых истекает
     */
    fun getExpiringItems(daysAhead: Int = 1): Flow<List<FridgeItemEntity>> {
        val futureTimestamp = System.currentTimeMillis() + (daysAhead * 24 * 60 * 60 * 1000)
        Log.d(TAG, "Получение ингредиентов, срок которых истекает в течение $daysAhead дней")
        return fridgeItemDao.getExpiringItems(futureTimestamp)
    }
    
    /**
     * Добавить ингредиент
     */
    suspend fun addItem(item: FridgeItemEntity): Result<Long> = withContext(Dispatchers.IO) {
        try {
            val id = fridgeItemDao.insertItem(item)
            Log.d(TAG, "✓ Ингредиент добавлен: ${item.name} (ID: $id)")
            Result.success(id)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка добавления ингредиента", e)
            Result.failure(e)
        }
    }
    
    /**
     * Добавить несколько ингредиентов (например, из детекции)
     */
    suspend fun addItems(items: List<FridgeItemEntity>): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            fridgeItemDao.insertItems(items)
            Log.d(TAG, "✓ Добавлено ${items.size} ингредиентов")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка добавления ингредиентов", e)
            Result.failure(e)
        }
    }
    
    /**
     * Обновить ингредиент
     */
    suspend fun updateItem(item: FridgeItemEntity): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            fridgeItemDao.updateItem(item)
            Log.d(TAG, "✓ Ингредиент обновлён: ${item.name}")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка обновления ингредиента", e)
            Result.failure(e)
        }
    }
    
    /**
     * Удалить ингредиент
     */
    suspend fun deleteItem(item: FridgeItemEntity): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            fridgeItemDao.deleteItem(item)
            Log.d(TAG, "✓ Ингредиент удалён: ${item.name}")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка удаления ингредиента", e)
            Result.failure(e)
        }
    }
    
    /**
     * Удалить ингредиент по ID
     */
    suspend fun deleteItemById(id: Int): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            fridgeItemDao.deleteItemById(id)
            Log.d(TAG, "✓ Ингредиент удалён (ID: $id)")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка удаления ингредиента", e)
            Result.failure(e)
        }
    }
    
    /**
     * Очистить весь холодильник
     */
    suspend fun clearFridge(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            fridgeItemDao.clearFridge()
            Log.d(TAG, "✓ Холодильник очищен")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка очистки холодильника", e)
            Result.failure(e)
        }
    }
    
    /**
     * Получить количество ингредиентов
     */
    fun getItemCount(): Flow<Int> {
        return fridgeItemDao.getItemCount()
    }
    
    /**
     * Получить все ингредиенты один раз (без Flow)
     */
    suspend fun getAllItemsOnce(): List<FridgeItemEntity> = withContext(Dispatchers.IO) {
        try {
            val items = fridgeItemDao.getAllItemsOnce()
            Log.d(TAG, "✓ Получено ${items.size} ингредиентов из БД (getAllItemsOnce)")
            items
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка получения ингредиентов", e)
            emptyList()
        }
    }
    
    /**
     * Получить ингредиенты, которые заканчиваются
     */
    fun getRunningLowItems(): Flow<List<FridgeItemEntity>> {
        Log.d(TAG, "Получение ингредиентов, которые заканчиваются")
        return fridgeItemDao.getRunningLowItems()
    }
    
    /**
     * Отметить ингредиент как "заканчивается"
     */
    suspend fun markAsRunningLow(itemId: Int, isRunningLow: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            fridgeItemDao.updateRunningLowStatus(itemId, isRunningLow)
            Log.d(TAG, "✓ Статус 'заканчивается' обновлён (ID: $itemId, isRunningLow: $isRunningLow)")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка обновления статуса", e)
            Result.failure(e)
        }
    }
}
