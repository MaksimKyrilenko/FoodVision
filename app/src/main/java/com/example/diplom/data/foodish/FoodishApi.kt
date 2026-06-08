package com.example.diplom.data.foodish

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET

data class FoodishResponse(
    val image: String
)

interface FoodishApiService {
    @GET("api/")
    suspend fun getRandomFoodImage(): FoodishResponse
}

object FoodishClient {
    private val retrofit = Retrofit.Builder()
        .baseUrl("https://foodish-api.com/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
    
    val api: FoodishApiService = retrofit.create(FoodishApiService::class.java)
}
