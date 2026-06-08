package com.example.diplom.data.repository

import android.util.Log
import com.google.gson.JsonObject
import com.example.diplom.data.SupabaseClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * Retrofit API для Supabase Auth
 */
interface SupabaseAuthApi {
    @POST("signup")
    suspend fun signUp(@Body body: JsonObject): JsonObject
    
    @POST("token?grant_type=password")
    suspend fun signIn(@Body body: JsonObject): JsonObject
    
    @POST("token?grant_type=refresh_token")
    suspend fun refreshToken(@Body body: JsonObject): JsonObject
}

/**
 * Репозиторий для работы с аутентификацией через Supabase
 */
class AuthRepository(private val context: android.content.Context) {
    
    companion object {
        private const val TAG = "AuthRepository"
        private const val PREFS_NAME = "supabase_auth"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_USER_ID = "user_id"
    }
    
    private val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
    
    private val authApi by lazy { 
        SupabaseClient.authRetrofit.create(SupabaseAuthApi::class.java) 
    }
    
    /**
     * Восстановить сессию при запуске приложения
     */
    fun restoreSession() {
        val accessToken = prefs.getString(KEY_ACCESS_TOKEN, null)
        if (accessToken != null) {
            SupabaseClient.setAccessToken(accessToken)
            Log.d(TAG, "✓ Сессия восстановлена")
        }
    }
    
    /**
     * Сохранить токены
     */
    private fun saveTokens(accessToken: String?, refreshToken: String?, userId: String?) {
        prefs.edit().apply {
            putString(KEY_ACCESS_TOKEN, accessToken)
            putString(KEY_REFRESH_TOKEN, refreshToken)
            putString(KEY_USER_ID, userId)
            apply()
        }
    }
    
    /**
     * Очистить токены
     */
    private fun clearTokens() {
        prefs.edit().clear().apply()
    }
    
    /**
     * Регистрация нового пользователя
     */
    suspend fun signUp(email: String, password: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val body = JsonObject().apply {
                addProperty("email", email)
                addProperty("password", password)
            }
            
            Log.d(TAG, "Отправка запроса регистрации для: $email")
            Log.d(TAG, "Тело запроса: $body")
            val response = authApi.signUp(body)
            Log.d(TAG, "Полный ответ сервера: $response")
            
            // Получаем userId и access_token
            val userId = when {
                response.has("user") && response.get("user").isJsonObject -> {
                    val user = response.get("user").asJsonObject
                    user.get("id")?.asString ?: ""
                }
                response.has("id") -> response.get("id").asString
                else -> ""
            }
            
            val accessToken = response.get("access_token")?.asString
            val refreshToken = response.get("refresh_token")?.asString
            
            if (userId.isEmpty()) {
                Log.e(TAG, "❌ Не удалось получить userId из ответа")
                return@withContext Result.failure(Exception("Не удалось создать пользователя"))
            }
            
            // Сохраняем токены
            saveTokens(accessToken, refreshToken, userId)
            
            // Сохраняем access token для авторизованных запросов
            if (accessToken != null) {
                SupabaseClient.setAccessToken(accessToken)
                Log.d(TAG, "✓ Access token сохранён")
            }
            
            Log.d(TAG, "✓ Пользователь зарегистрирован: $email (ID: $userId)")
            Result.success(userId)
        } catch (e: retrofit2.HttpException) {
            Log.e(TAG, "❌ HTTP Ошибка регистрации: ${e.code()}", e)
            Log.e(TAG, "Тело ошибки: ${e.response()?.errorBody()?.string()}")
            val errorMessage = when (e.code()) {
                429 -> "Слишком много попыток. Подождите 5-10 минут или увеличьте лимиты в Supabase Dashboard (Authentication → Rate Limits)"
                400 -> "Неверный формат email или пароль слишком короткий (минимум 6 символов)"
                401 -> "Неверный API ключ Supabase"
                422 -> "Пользователь с таким email уже существует"
                403 -> "Email Auth не включен в Supabase"
                else -> "HTTP ${e.code()}: ${e.message()}"
            }
            Result.failure(Exception(errorMessage))
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка регистрации", e)
            Result.failure(Exception(e.message ?: "Ошибка регистрации"))
        }
    }
    
    /**
     * Вход пользователя
     */
    suspend fun signIn(email: String, password: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val body = JsonObject().apply {
                addProperty("email", email)
                addProperty("password", password)
            }
            
            Log.d(TAG, "Отправка запроса входа для: $email")
            Log.d(TAG, "Тело запроса: $body")
            val response = authApi.signIn(body)
            Log.d(TAG, "Ответ сервера: $response")
            
            val userId = response.get("user")?.asJsonObject?.get("id")?.asString ?: ""
            val accessToken = response.get("access_token")?.asString
            val refreshToken = response.get("refresh_token")?.asString
            
            if (userId.isEmpty()) {
                Log.e(TAG, "❌ Не удалось получить userId из ответа")
                return@withContext Result.failure(Exception("Не удалось войти"))
            }
            
            // Сохраняем токены
            saveTokens(accessToken, refreshToken, userId)
            
            // Сохраняем access token для авторизованных запросов
            if (accessToken != null) {
                SupabaseClient.setAccessToken(accessToken)
                Log.d(TAG, "✓ Access token сохранён")
            }
            
            Log.d(TAG, "✓ Пользователь вошёл: $email (ID: $userId)")
            Result.success(userId)
        } catch (e: retrofit2.HttpException) {
            Log.e(TAG, "❌ HTTP Ошибка входа: ${e.code()}", e)
            Log.e(TAG, "Тело ошибки: ${e.response()?.errorBody()?.string()}")
            val errorMessage = when (e.code()) {
                400 -> "Неверный email или пароль"
                401 -> "Неверный API ключ Supabase"
                429 -> "Слишком много попыток входа. Подождите минуту"
                else -> "HTTP ${e.code()}: ${e.message()}"
            }
            Result.failure(Exception(errorMessage))
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка входа", e)
            Result.failure(Exception(e.message ?: "Ошибка входа"))
        }
    }
    
    /**
     * Выход пользователя
     */
    suspend fun signOut(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            // Очищаем токены
            clearTokens()
            SupabaseClient.setAccessToken(null)
            Log.d(TAG, "✓ Пользователь вышел")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка выхода", e)
            Result.failure(e)
        }
    }
    
    /**
     * Проверить авторизацию
     */
    fun isAuthenticated(): Boolean {
        return SupabaseClient.getAccessToken() != null
    }
    
    /**
     * Получить токен доступа
     */
    fun getAccessToken(): String? {
        return SupabaseClient.getAccessToken()
    }
    
    /**
     * Обновить токен доступа через refresh_token
     */
    suspend fun refreshAccessToken(): Result<String> = withContext(Dispatchers.IO) {
        try {
            val refreshToken = prefs.getString(KEY_REFRESH_TOKEN, null)
            if (refreshToken == null) {
                Log.e(TAG, "❌ Refresh token не найден")
                return@withContext Result.failure(Exception("Refresh token не найден"))
            }
            
            val body = JsonObject().apply {
                addProperty("refresh_token", refreshToken)
            }
            
            Log.d(TAG, "Обновление access token...")
            val response = authApi.refreshToken(body)
            
            val userId = response.get("user")?.asJsonObject?.get("id")?.asString ?: ""
            val newAccessToken = response.get("access_token")?.asString
            val newRefreshToken = response.get("refresh_token")?.asString
            
            if (newAccessToken == null) {
                Log.e(TAG, "❌ Не удалось получить новый access token")
                return@withContext Result.failure(Exception("Не удалось обновить токен"))
            }
            
            // Сохраняем новые токены
            saveTokens(newAccessToken, newRefreshToken, userId)
            SupabaseClient.setAccessToken(newAccessToken)
            
            Log.d(TAG, "✓ Access token обновлён")
            Result.success(userId)
        } catch (e: retrofit2.HttpException) {
            Log.e(TAG, "❌ Ошибка обновления токена: ${e.code()}", e)
            // Если refresh token тоже истек - нужно перелогиниться
            if (e.code() == 401) {
                clearTokens()
                SupabaseClient.setAccessToken(null)
            }
            Result.failure(Exception("Токен истек, требуется повторный вход"))
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка обновления токена", e)
            Result.failure(e)
        }
    }
}
