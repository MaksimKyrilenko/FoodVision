package com.example.diplom.data.mealdb

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

data class MealDbResponse(
    val meals: List<Meal>?
)

data class Meal(
    val idMeal: String,
    val strMeal: String,
    val strMealThumb: String
)

interface MealDbApiService {
    @GET("api/json/v1/1/search.php")
    suspend fun searchMeals(@Query("s") query: String): MealDbResponse
    
    @GET("api/json/v1/1/filter.php")
    suspend fun filterByIngredient(@Query("i") ingredient: String): MealDbResponse
}

object MealDbClient {
    private val retrofit = Retrofit.Builder()
        .baseUrl("https://www.themealdb.com/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
    
    val api: MealDbApiService = retrofit.create(MealDbApiService::class.java)
}
