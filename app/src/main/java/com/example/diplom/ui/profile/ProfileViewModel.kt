package com.example.diplom.ui.profile

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.diplom.data.models.UserProfile
import com.example.diplom.data.repository.ProfileRepository
import kotlinx.coroutines.launch

/**
 * ViewModel для управления профилем пользователя
 */
class ProfileViewModel(application: Application) : AndroidViewModel(application) {
    
    private val profileRepository by lazy { ProfileRepository(application.applicationContext) }
    
    companion object {
        private const val TAG = "ProfileViewModel"
    }
    
    // LiveData для состояния
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading
    
    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error
    
    private val _profile = MutableLiveData<UserProfile?>()
    val profile: LiveData<UserProfile?> = _profile
    
    private val _saveSuccess = MutableLiveData<Boolean>()
    val saveSuccess: LiveData<Boolean> = _saveSuccess
    
    private val _authExpired = MutableLiveData<Boolean>()
    val authExpired: LiveData<Boolean> = _authExpired
    
    // Кеш для профиля
    private var cachedUserId: String? = null
    private var isProfileLoaded = false
    
    /**
     * Загрузить профиль текущего пользователя
     */
    fun loadCurrentProfile(userId: String, forceRefresh: Boolean = false) {
        // Если профиль уже загружен для этого пользователя и не требуется принудительное обновление
        if (isProfileLoaded && cachedUserId == userId && !forceRefresh) {
            Log.d(TAG, "✓ Профиль уже загружен из кеша")
            return
        }
        
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            val result = profileRepository.getCurrentProfile(userId)
            
            result.onSuccess { profile ->
                Log.d(TAG, "✓ Профиль загружен")
                _profile.value = profile
                cachedUserId = userId
                isProfileLoaded = true
            }
            
            result.onFailure { exception ->
                if (exception.message == "AUTH_EXPIRED") {
                    Log.e(TAG, "❌ Токен истек, требуется повторный вход")
                    _authExpired.value = true
                } else {
                    Log.e(TAG, "❌ Ошибка загрузки профиля", exception)
                    _error.value = exception.message ?: "Ошибка загрузки профиля"
                }
            }
            
            _isLoading.value = false
        }
    }
    
    /**
     * Сбросить кеш профиля
     */
    fun clearCache() {
        isProfileLoaded = false
        cachedUserId = null
    }
    
    /**
     * Загрузить профиль по ID пользователя
     */
    fun loadProfileById(userId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            val result = profileRepository.getProfileById(userId)
            
            result.onSuccess { profile ->
                Log.d(TAG, "✓ Профиль пользователя загружен")
                _profile.value = profile
            }
            
            result.onFailure { exception ->
                Log.e(TAG, "❌ Ошибка загрузки профиля", exception)
                _error.value = exception.message ?: "Ошибка загрузки профиля"
            }
            
            _isLoading.value = false
        }
    }
    
    /**
     * Обновить профиль
     */
    fun updateProfile(
        userId: String,
        name: String,
        bio: String,
        dietaryPreferences: List<String>,
        allergies: List<String>
    ) {
        if (name.isBlank()) {
            _error.value = "Введите имя"
            return
        }
        
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            val result = profileRepository.updateProfile(
                userId = userId,
                name = name,
                bio = bio,
                dietaryPreferences = dietaryPreferences,
                allergies = allergies
            )
            
            result.onSuccess { profile ->
                Log.d(TAG, "✓ Профиль обновлён")
                _profile.value = profile
                _saveSuccess.value = true
                // Обновляем кеш
                isProfileLoaded = true
                cachedUserId = userId
            }
            
            result.onFailure { exception ->
                Log.e(TAG, "❌ Ошибка обновления профиля", exception)
                _error.value = exception.message ?: "Ошибка обновления профиля"
                _saveSuccess.value = false
            }
            
            _isLoading.value = false
        }
    }
}
