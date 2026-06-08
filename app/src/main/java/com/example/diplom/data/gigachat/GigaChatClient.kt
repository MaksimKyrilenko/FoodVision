package com.example.diplom.data.gigachat

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

object GigaChatClient {
    
    private const val AUTH_URL = "https://ngw.devices.sberbank.ru:9443/api/v2/"
    private const val API_URL = "https://gigachat.devices.sberbank.ru/api/v1/"
    
    private fun buildUnsafeOkHttp(): OkHttpClient {
        val trustAll = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(c: Array<X509Certificate>, a: String) {}
            override fun checkServerTrusted(c: Array<X509Certificate>, a: String) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
        })
        val ssl = SSLContext.getInstance("SSL").apply {
            init(null, trustAll, SecureRandom())
        }
        return OkHttpClient.Builder()
            .sslSocketFactory(ssl.socketFactory, trustAll[0] as X509TrustManager)
            .hostnameVerifier { _, _ -> true }
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .addInterceptor(HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            })
            .build()
    }
    
    val authApi: GigaChatApi = Retrofit.Builder()
        .baseUrl(AUTH_URL)
        .client(buildUnsafeOkHttp())
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(GigaChatApi::class.java)
    
    val chatApi: GigaChatApi = Retrofit.Builder()
        .baseUrl(API_URL)
        .client(buildUnsafeOkHttp())
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(GigaChatApi::class.java)
}
