package com.example.diplom.data.gigachat

import retrofit2.http.*
import java.util.UUID

interface GigaChatApi {
    
    @POST("oauth")
    @FormUrlEncoded
    suspend fun getToken(
        @Header("Authorization") credentials: String,
        @Header("RqUID") rquid: String = UUID.randomUUID().toString(),
        @Field("scope") scope: String = "GIGACHAT_API_PERS"
    ): TokenResponse
    
    @POST("chat/completions")
    suspend fun chat(
        @Header("Authorization") bearer: String,
        @Body request: ChatRequest
    ): ChatResponse
}
