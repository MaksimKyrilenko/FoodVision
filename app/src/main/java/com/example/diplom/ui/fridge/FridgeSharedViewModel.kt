package com.example.diplom.ui.fridge

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.diplom.data.local.AppDatabase
import com.example.diplom.data.local.entity.FridgeItemEntity
import com.example.diplom.data.repository.FridgeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * Shared ViewModel для холодильника с кешированием
 * Использует Singleton паттерн для сохранения данных между Activity
 */
class FridgeSharedViewModel(application: Application) : AndroidViewModel(application) {
    
    companion object {
        private const val TAG = "FridgeSharedViewModel"
        
        // Singleton кеш для всего приложения
        @Volatile
        private var cachedItemsList: List<FridgeItemEntity>? = null
        
        @Volatile
        private var isDataLoaded = false
        
        private val lock = Any()
        
        /**
         * Сбросить глобальный кеш (вызывать при изменениях в холодильнике)
         */
        fun invalidateCache() {
            synchronized(lock) {
                Log.d(TAG, "⟳ Инвалидация кэша (было: ${cachedItemsList?.size} ингредиентов)")
                cachedItemsList = null
                isDataLoaded = false
                Log.d(TAG, "Глобальный кеш инвалидирован")
            }
        }
    }
    
    private val fridgeRepository: FridgeRepository by lazy {
        val database = AppDatabase.getDatabase(application)
        FridgeRepository(database.fridgeDao())
    }
    
    // LiveData для UI
    private val _cachedItems = MutableLiveData<List<FridgeItemEntity>>()
    val cachedItems: LiveData<List<FridgeItemEntity>> = _cachedItems
    
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading
    
    /**
     * Получить все ингредиенты (с глобальным кешированием)
     */
    fun getAllItems(forceRefresh: Boolean = false): Flow<List<FridgeItemEntity>> = flow {
        // Если есть кеш и не требуется обновление - используем кеш
        if (!forceRefresh && isDataLoaded && cachedItemsList != null) {
            Log.d(TAG, "✓ Использование глобального кеша (${cachedItemsList?.size} ингредиентов)")
            emit(cachedItemsList!!)
            return@flow
        }
        
        // При forceRefresh всегда загружаем свежие данные
        Log.d(TAG, "⟳ Загрузка из репозитория (forceRefresh=$forceRefresh)")
        fridgeRepository.getAllItems().collect { items ->
            cachedItemsList = items
            isDataLoaded = true
            _cachedItems.postValue(items)
            Log.d(TAG, "✓ Загружено ${items.size} ингредиентов, кэш обновлён")
            emit(items)
        }
    }.flowOn(Dispatchers.IO)
    
    /**
     * Добавить ингредиент
     */
    suspend fun addItem(item: FridgeItemEntity): Result<Long> {
        val result = fridgeRepository.addItem(item)
        if (result.isSuccess) {
            // Инвалидируем глобальный кеш
            invalidateCache()
        }
        return result
    }
    
    /**
     * Обновить ингредиент
     */
    suspend fun updateItem(item: FridgeItemEntity): Result<Unit> {
        val result = fridgeRepository.updateItem(item)
        if (result.isSuccess) {
            // Инвалидируем глобальный кеш
            invalidateCache()
        }
        return result
    }
    
    /**
     * Удалить ингредиент
     */
    suspend fun deleteItem(item: FridgeItemEntity): Result<Unit> {
        val result = fridgeRepository.deleteItem(item)
        if (result.isSuccess) {
            // Инвалидируем глобальный кеш
            invalidateCache()
        }
        return result
    }
    
    /**
     * Получить кешированные данные синхронно
     */
    fun getCachedItemsSync(): List<FridgeItemEntity>? {
        return cachedItemsList
    }
    
    /**
     * Получить все ингредиенты один раз (без Flow)
     * Используется когда нужны гарантированно свежие данные
     */
    suspend fun getItemsOnce(): List<FridgeItemEntity> {
        Log.d(TAG, "⟳ getItemsOnce() called")
        Log.d(TAG, "   Кеш ДО инвалидации: ${cachedItemsList?.size ?: 0} ингредиентов")
        invalidateCache()
        Log.d(TAG, "   Кеш ПОСЛЕ инвалидации: ${cachedItemsList?.size ?: "null"}")
        
        val items = fridgeRepository.getAllItemsOnce()
        Log.d(TAG, "   Получено из БД: ${items.size} ингредиентов")
        
        cachedItemsList = items
        isDataLoaded = true
        _cachedItems.postValue(items)
        Log.d(TAG, "✓ getItemsOnce() завершен, возвращаем ${items.size} ингредиентов")
        return items
    }
}
