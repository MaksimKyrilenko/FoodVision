package com.example.diplom.ui.auth

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.diplom.data.repository.AuthRepository
import com.example.diplom.data.repository.ProfileRepository
import kotlinx.coroutines.launch

/**
 * ViewModel для управления аутентификацией
 */
class AuthViewModel(application: Application) : AndroidViewModel(application) {
    
    private val authRepository by lazy { AuthRepository(application) }
    private val profileRepository by lazy { ProfileRepository() }
    
    companion object {
        private const val TAG = "AuthViewModel"
    }
    
    // LiveData для состояния
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading
    
    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error
    
    private val _authState = MutableLiveData<AuthState>()
    val authState: LiveData<AuthState> = _authState
    
    sealed class AuthState {
        object Idle : AuthState()
        object Loading : AuthState()
        data class SignedIn(val userId: String) : AuthState()
        data class Error(val message: String) : AuthState()
    }
    
    init {
        checkAuthStatus()
    }
    
    /**
     * Проверить статус авторизации
     */
    private fun checkAuthStatus() {
        val sharedPref = getApplication<Application>().getSharedPreferences("auth", 0)
        val userId = sharedPref.getString("user_id", null)
        
        if (userId != null) {
            _authState.value = AuthState.SignedIn(userId)
        } else {
            _authState.value = AuthState.Idle
        }
    }
    
    /**
     * Регистрация
     */
    fun signUp(email: String, password: String, confirmPassword: String, username: String = "") {
        if (!validateInput(email, password, confirmPassword)) return
        
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            val result = authRepository.signUp(email, password)
            
            result.onSuccess { userId ->
                Log.d(TAG, "✓ Регистрация успешна")
                // Сохраняем userId в SharedPreferences
                val sharedPref = getApplication<Application>().getSharedPreferences("auth", 0)
                sharedPref.edit().putString("user_id", userId).apply()
                
                // Создаём профиль с именем пользователя
                if (username.isNotEmpty()) {
                    createProfile(userId, username)
                }
                
                _authState.value = AuthState.SignedIn(userId)
            }
            
            result.onFailure { exception ->
                Log.e(TAG, "❌ Ошибка регистрации", exception)
                _error.value = exception.message ?: "Ошибка регистрации"
                _authState.value = AuthState.Error(exception.message ?: "Неизвестная ошибка")
            }
            
            _isLoading.value = false
        }
    }
    
    /**
     * Создать профиль с именем пользователя
     */
    private fun createProfile(userId: String, username: String) {
        viewModelScope.launch {
            val result = profileRepository.updateProfile(
                userId = userId,
                name = username,
                bio = "",
                dietaryPreferences = emptyList(),
                allergies = emptyList()
            )
            
            result.onSuccess {
                Log.d(TAG, "✓ Профиль создан с именем: $username")
            }
            
            result.onFailure { exception ->
                Log.e(TAG, "❌ Ошибка создания профиля", exception)
            }
        }
    }
    
    /**
     * Вход
     */
    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _error.value = "Заполните все поля"
            return
        }
        
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            val result = authRepository.signIn(email, password)
            
            result.onSuccess { userId ->
                Log.d(TAG, "✓ Вход успешен")
                // Сохраняем userId в SharedPreferences
                val sharedPref = getApplication<Application>().getSharedPreferences("auth", 0)
                sharedPref.edit().putString("user_id", userId).apply()
                _authState.value = AuthState.SignedIn(userId)
            }
            
            result.onFailure { exception ->
                Log.e(TAG, "❌ Ошибка входа", exception)
                _error.value = exception.message ?: "Ошибка входа"
                _authState.value = AuthState.Error(exception.message ?: "Неизвестная ошибка")
            }
            
            _isLoading.value = false
        }
    }
    
    /**
     * Выход
     */
    fun signOut() {
        viewModelScope.launch {
            _isLoading.value = true
            
            val result = authRepository.signOut()
            
            result.onSuccess {
                Log.d(TAG, "✓ Выход успешен")
                // Удаляем userId из SharedPreferences
                val sharedPref = getApplication<Application>().getSharedPreferences("auth", 0)
                sharedPref.edit().remove("user_id").apply()
                _authState.value = AuthState.Idle
            }
            
            result.onFailure { exception ->
                Log.e(TAG, "❌ Ошибка выхода", exception)
                _error.value = exception.message
            }
            
            _isLoading.value = false
        }
    }
    
    /**
     * Валидация входных данных
     */
    private fun validateInput(email: String, password: String, confirmPassword: String): Boolean {
        when {
            email.isBlank() -> {
                _error.value = "Введите email"
                return false
            }
            !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches() -> {
                _error.value = "Некорректный email"
                return false
            }
            password.isBlank() -> {
                _error.value = "Введите пароль"
                return false
            }
            password.length < 6 -> {
                _error.value = "Пароль должен быть минимум 6 символов"
                return false
            }
            password != confirmPassword -> {
                _error.value = "Пароли не совпадают"
                return false
            }
        }
        return true
    }
}
