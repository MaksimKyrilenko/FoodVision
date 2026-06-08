package com.example.diplom.data.repository

import android.util.Log
import com.example.diplom.data.SupabaseClient
import com.example.diplom.data.models.UserProfile
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.Query

/**
 * Retrofit API для Supabase Profiles
 */
interface SupabaseProfileApi {
    @GET("profiles")
    suspend fun getProfile(
        @Query("user_id") filter: String,
        @Query("select") select: String = "*"
    ): List<UserProfile>
    
    @PATCH("profiles")
    suspend fun updateProfile(
        @Query("user_id") filter: String,
        @Body body: JsonObject,
        @retrofit2.http.Header("Prefer") prefer: String = "return=representation"
    ): List<UserProfile>
    
    @retrofit2.http.POST("profiles")
    suspend fun createProfile(
        @Body body: JsonObject,
        @retrofit2.http.Header("Prefer") prefer: String = "return=representation"
    ): List<UserProfile>
}

/**
 * Репозиторий для работы с профилем пользователя через Supabase
 */
class ProfileRepository(private val context: android.content.Context? = null) {
    
    companion object {
        private const val TAG = "ProfileRepository"
        private const val CACHE_DURATION_MS = 30_000L // 30 секунд
    }
    
    private val profileApi by lazy { 
        SupabaseClient.retrofit.create(SupabaseProfileApi::class.java) 
    }
    
    private val authRepository by lazy {
        context?.let { AuthRepository(it) }
    }
    
    // Простой кеш профилей
    private val profileCache = mutableMapOf<String, Pair<UserProfile, Long>>()
    
    /**
     * Получить профиль текущего пользователя
     */
    suspend fun getCurrentProfile(userId: String): Result<UserProfile> = withContext(Dispatchers.IO) {
        // Проверяем кеш
        val cached = profileCache[userId]
        if (cached != null) {
            val (profile, timestamp) = cached
            if (System.currentTimeMillis() - timestamp < CACHE_DURATION_MS) {
                Log.d(TAG, "✓ Профиль из кеша: ${profile.name}")
                return@withContext Result.success(profile)
            }
        }
        
        try {
            // Используем фильтр eq для точного совпадения
            val profiles = profileApi.getProfile("eq.$userId")
            
            if (profiles.isEmpty()) {
                Log.w(TAG, "Профиль не найден, создаём пустой")
                // Возвращаем пустой профиль, который будет создан при первом обновлении
                val emptyProfile = UserProfile(
                    id = userId,
                    userId = userId,
                    name = "",
                    bio = "",
                    avatarUrl = null,
                    dietaryPreferences = emptyList(),
                    allergies = emptyList(),
                    createdAt = null,
                    updatedAt = null
                )
                // Кешируем пустой профиль
                profileCache[userId] = emptyProfile to System.currentTimeMillis()
                return@withContext Result.success(emptyProfile)
            }
            
            Log.d(TAG, "✓ Профиль загружен: ${profiles[0].name}")
            // Кешируем профиль
            profileCache[userId] = profiles[0] to System.currentTimeMillis()
            Result.success(profiles[0])
        } catch (e: retrofit2.HttpException) {
            if (e.code() == 401) {
                Log.w(TAG, "⚠️ Токен истек, пытаемся обновить...")
                // Пытаемся обновить токен
                authRepository?.let { repo ->
                    val refreshResult = repo.refreshAccessToken()
                    if (refreshResult.isSuccess) {
                        // Токен обновлен, повторяем запрос
                        try {
                            val profiles = profileApi.getProfile("eq.$userId")
                            if (profiles.isEmpty()) {
                                val emptyProfile = UserProfile(
                                    id = userId,
                                    userId = userId,
                                    name = "",
                                    bio = "",
                                    avatarUrl = null,
                                    dietaryPreferences = emptyList(),
                                    allergies = emptyList(),
                                    createdAt = null,
                                    updatedAt = null
                                )
                                profileCache[userId] = emptyProfile to System.currentTimeMillis()
                                return@withContext Result.success(emptyProfile)
                            }
                            profileCache[userId] = profiles[0] to System.currentTimeMillis()
                            return@withContext Result.success(profiles[0])
                        } catch (retryError: Exception) {
                            Log.e(TAG, "❌ Ошибка после обновления токена", retryError)
                        }
                    }
                }
                // Если не удалось обновить токен - требуется повторный вход
                Log.e(TAG, "❌ Не удалось обновить токен, требуется повторный вход")
                Result.failure(Exception("AUTH_EXPIRED"))
            } else {
                Log.e(TAG, "❌ Ошибка загрузки профиля: HTTP ${e.code()}", e)
                // Для других HTTP ошибок возвращаем пустой профиль
                val emptyProfile = UserProfile(
                    id = userId,
                    userId = userId,
                    name = "",
                    bio = "",
                    avatarUrl = null,
                    dietaryPreferences = emptyList(),
                    allergies = emptyList(),
                    createdAt = null,
                    updatedAt = null
                )
                profileCache[userId] = emptyProfile to System.currentTimeMillis()
                Result.success(emptyProfile)
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка загрузки профиля", e)
            // Возвращаем пустой профиль вместо ошибки
            val emptyProfile = UserProfile(
                id = userId,
                userId = userId,
                name = "",
                bio = "",
                avatarUrl = null,
                dietaryPreferences = emptyList(),
                allergies = emptyList(),
                createdAt = null,
                updatedAt = null
            )
            profileCache[userId] = emptyProfile to System.currentTimeMillis()
            Result.success(emptyProfile)
        }
    }
    
    /**
     * Получить профиль по ID пользователя
     */
    suspend fun getProfileById(userId: String): Result<UserProfile> = getCurrentProfile(userId)
    
    /**
     * Обновить профиль
     */
    suspend fun updateProfile(
        userId: String,
        name: String,
        bio: String,
        dietaryPreferences: List<String>,
        allergies: List<String>
    ): Result<UserProfile> = withContext(Dispatchers.IO) {
        try {
            val body = JsonObject().apply {
                addProperty("name", name)
                addProperty("bio", bio)
                add("dietary_preferences", com.google.gson.Gson().toJsonTree(dietaryPreferences))
                add("allergies", com.google.gson.Gson().toJsonTree(allergies))
            }
            
            Log.d(TAG, "Обновление профиля для user_id: $userId")
            Log.d(TAG, "Данные: $body")
            
            // Пытаемся обновить профиль
            val profiles = try {
                profileApi.updateProfile("eq.$userId", body)
            } catch (updateError: Exception) {
                Log.w(TAG, "Не удалось обновить профиль, пробуем создать: ${updateError.message}")
                
                // Если профиль не найден, создаём его
                val createBody = JsonObject().apply {
                    addProperty("user_id", userId)
                    addProperty("name", name)
                    addProperty("bio", bio)
                    add("dietary_preferences", com.google.gson.Gson().toJsonTree(dietaryPreferences))
                    add("allergies", com.google.gson.Gson().toJsonTree(allergies))
                }
                
                try {
                    Log.d(TAG, "Создание нового профиля...")
                    profileApi.createProfile(createBody)
                } catch (createError: Exception) {
                    Log.e(TAG, "❌ Не удалось создать профиль", createError)
                    throw createError
                }
            }
            
            if (profiles.isEmpty()) {
                Log.e(TAG, "❌ Профиль не обновлён (пустой ответ)")
                return@withContext Result.failure(Exception("Не удалось обновить профиль"))
            }
            
            Log.d(TAG, "✓ Профиль обновлён: ${profiles[0].name}")
            Result.success(profiles[0])
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка обновления профиля", e)
            val errorMessage = when {
                e.message?.contains("400") == true -> "Неверный формат данных"
                e.message?.contains("404") == true -> "Профиль не найден в базе"
                e.message?.contains("401") == true -> "Ошибка авторизации"
                e.message?.contains("403") == true -> "Нет прав для изменения профиля. Проверь RLS политики в Supabase"
                else -> e.message ?: "Ошибка обновления профиля"
            }
            Result.failure(Exception(errorMessage))
        }
    }
    
    /**
     * Обновить аватар
     */
    suspend fun updateAvatar(userId: String, avatarUrl: String): Result<UserProfile> = withContext(Dispatchers.IO) {
        try {
            val body = JsonObject().apply {
                addProperty("avatar_url", avatarUrl)
            }
            
            // Используем фильтр eq для точного совпадения
            val profiles = profileApi.updateProfile("eq.$userId", body)
            
            if (profiles.isEmpty()) {
                return@withContext Result.failure(Exception("Ошибка обновления аватара"))
            }
            
            Log.d(TAG, "✓ Аватар обновлён")
            Result.success(profiles[0])
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка обновления аватара", e)
            Result.failure(e)
        }
    }
}
