package com.example.diplom.data

import android.content.Context
import com.google.gson.Gson
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Singleton для Supabase REST API клиента
 * Используем REST API вместо официальной библиотеки для большей гибкости
 */
object SupabaseClient {
    private var _retrofit: Retrofit? = null
    private var _authRetrofit: Retrofit? = null
    private var _accessToken: String? = null
    
    val retrofit: Retrofit
        get() = _retrofit ?: throw IllegalStateException("Supabase не инициализирован. Вызови initialize() сначала.")
    
    val authRetrofit: Retrofit
        get() = _authRetrofit ?: throw IllegalStateException("Supabase Auth не инициализирован. Вызови initialize() сначала.")
    
    // Константы - ВАЖНО: Замени на свои ключи из Supabase Dashboard
    const val SUPABASE_URL = "https://lwwuunucbudbrohqifmv.supabase.co"
    const val SUPABASE_ANON_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Imx3d3V1bnVjYnVkYnJvaHFpZm12Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3Nzc3NzA0NjMsImV4cCI6MjA5MzM0NjQ2M30.qLG6H7PBrpZeY0V_Gyx0Neuo_HVbrcTOmfNQzxt-t94"
    
    fun initialize(context: Context) {
        if (_retrofit != null) return
        
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(45, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(45, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(45, java.util.concurrent.TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val token = _accessToken ?: SUPABASE_ANON_KEY
                val request = chain.request().newBuilder()
                    .addHeader("apikey", SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer $token")
                    .addHeader("Content-Type", "application/json")
                    .build()
                
                // Retry logic
                var response = chain.proceed(request)
                var tryCount = 0
                while (!response.isSuccessful && tryCount < 2) {
                    tryCount++
                    android.util.Log.d("SupabaseClient", "Retry attempt $tryCount")
                    response.close()
                    response = chain.proceed(request)
                }
                response
            }
            .build()
        
        // REST API для таблиц
        _retrofit = Retrofit.Builder()
            .baseUrl("$SUPABASE_URL/rest/v1/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(Gson()))
            .build()
        
        // Auth API для аутентификации
        _authRetrofit = Retrofit.Builder()
            .baseUrl("$SUPABASE_URL/auth/v1/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(Gson()))
            .build()
    }
    
    fun setAccessToken(token: String?) {
        _accessToken = token
    }
    
    fun getAccessToken(): String? = _accessToken
    
    fun isInitialized(): Boolean = _retrofit != null && _authRetrofit != null
}

