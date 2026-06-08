package com.example.diplom

import android.app.Application
import com.example.diplom.data.SupabaseClient
import com.example.diplom.data.repository.AuthRepository

/**
 * Application класс для инициализации глобальных компонентов
 */
class FoodVisionApp : Application() {
    
    override fun onCreate() {
        super.onCreate()
        
        // Инициализируем Supabase
        SupabaseClient.initialize(this)
        
        // Восстанавливаем сессию пользователя
        val authRepository = AuthRepository(this)
        authRepository.restoreSession()
    }
}
