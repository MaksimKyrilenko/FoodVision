package com.example.diplom.ui.fridge

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.example.diplom.data.local.AppDatabase
import com.example.diplom.data.local.entity.FridgeItemEntity
import com.example.diplom.data.repository.FridgeRepository
import kotlinx.coroutines.launch

/**
 * ViewModel для управления холодильником
 */
class FridgeViewModel(application: Application) : AndroidViewModel(application) {
    
    private val fridgeRepository: FridgeRepository
    
    companion object {
        private const val TAG = "FridgeViewModel"
    }
    
    // LiveData для состояния
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading
    
    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error
    
    private val _addSuccess = MutableLiveData<Boolean>()
    val addSuccess: LiveData<Boolean> = _addSuccess
    
    // Все ингредиенты
    val allItems: LiveData<List<FridgeItemEntity>>
    
    // Количество ингредиентов
    val itemCount: LiveData<Int>
    
    init {
        val database = AppDatabase.getDatabase(application)
        fridgeRepository = FridgeRepository(database.fridgeDao())
        
        allItems = fridgeRepository.getAllItems().asLiveData()
        itemCount = fridgeRepository.getItemCount().asLiveData()
    }
    
    /**
     * Получить ингредиенты по категории
     */
    fun getItemsByCategory(category: String): LiveData<List<FridgeItemEntity>> {
        return fridgeRepository.getItemsByCategory(category).asLiveData()
    }
    
    /**
     * Поиск ингредиентов
     */
    fun searchItems(query: String): LiveData<List<FridgeItemEntity>> {
        return fridgeRepository.searchItems(query).asLiveData()
    }
    
    /**
     * Получить ингредиенты, срок которых истекает
     */
    fun getExpiringItems(): LiveData<List<FridgeItemEntity>> {
        return fridgeRepository.getExpiringItems().asLiveData()
    }
    
    /**
     * Добавить ингредиент
     */
    fun addItem(item: FridgeItemEntity) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            val result = fridgeRepository.addItem(item)
            
            result.onSuccess {
                Log.d(TAG, "✓ Ингредиент добавлен")
                _addSuccess.value = true
                // Инвалидируем глобальный кеш
                FridgeSharedViewModel.invalidateCache()
            }
            
            result.onFailure { exception ->
                Log.e(TAG, "❌ Ошибка добавления", exception)
                _error.value = exception.message ?: "Ошибка добавления ингредиента"
                _addSuccess.value = false
            }
            
            _isLoading.value = false
        }
    }
    
    /**
     * Добавить несколько ингредиентов (из детекции)
     */
    fun addItems(items: List<FridgeItemEntity>) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            val result = fridgeRepository.addItems(items)
            
            result.onSuccess {
                Log.d(TAG, "✓ Ингредиенты добавлены")
                _addSuccess.value = true
                // Инвалидируем глобальный кеш
                FridgeSharedViewModel.invalidateCache()
            }
            
            result.onFailure { exception ->
                Log.e(TAG, "❌ Ошибка добавления", exception)
                _error.value = exception.message ?: "Ошибка добавления ингредиентов"
                _addSuccess.value = false
            }
            
            _isLoading.value = false
        }
    }
    
    /**
     * Обновить ингредиент
     */
    fun updateItem(item: FridgeItemEntity) {
        viewModelScope.launch {
            _isLoading.value = true
            
            val result = fridgeRepository.updateItem(item)
            
            result.onSuccess {
                Log.d(TAG, "✓ Ингредиент обновлён")
                // Инвалидируем глобальный кеш
                FridgeSharedViewModel.invalidateCache()
            }
            
            result.onFailure { exception ->
                Log.e(TAG, "❌ Ошибка обновления", exception)
                _error.value = exception.message
            }
            
            _isLoading.value = false
        }
    }
    
    /**
     * Удалить ингредиент
     */
    fun deleteItem(item: FridgeItemEntity) {
        viewModelScope.launch {
            _isLoading.value = true
            
            val result = fridgeRepository.deleteItem(item)
            
            result.onSuccess {
                Log.d(TAG, "✓ Ингредиент удалён")
                // Инвалидируем глобальный кеш
                FridgeSharedViewModel.invalidateCache()
            }
            
            result.onFailure { exception ->
                Log.e(TAG, "❌ Ошибка удаления", exception)
                _error.value = exception.message
            }
            
            _isLoading.value = false
        }
    }
    
    /**
     * Очистить холодильник
     */
    fun clearFridge() {
        viewModelScope.launch {
            _isLoading.value = true
            
            val result = fridgeRepository.clearFridge()
            
            result.onSuccess {
                Log.d(TAG, "✓ Холодильник очищен")
                // Инвалидируем глобальный кеш
                FridgeSharedViewModel.invalidateCache()
            }
            
            result.onFailure { exception ->
                Log.e(TAG, "❌ Ошибка очистки", exception)
                _error.value = exception.message
            }
            
            _isLoading.value = false
        }
    }
}
