package com.example.diplom.data.supabase

import retrofit2.Response
import retrofit2.http.*

interface PostsApi {
    
    // Получение ленты из view
    @GET("social_feed?select=*&order=created_at.desc")
    suspend fun getSocialFeed(): Response<List<SocialFeedItem>>
    
    // Получение одного поста по ID из view (view не требует RLS проверки)
    @GET("social_feed")
    suspend fun getPostById(@Query("id") postId: String): Response<List<SocialFeedItem>>
    
    // Создание поста
    @POST("posts")
    @Headers("Prefer: return=representation")
    suspend fun createPost(@Body post: SupabasePost): Response<List<SupabasePost>>
    
    // Удаление поста
    @DELETE("posts")
    suspend fun deletePost(@Query("id") id: String): Response<Unit>
    
    // Лайки
    @GET("likes?select=*")
    suspend fun getLikes(
        @Query("post_id") postId: String,
        @Query("user_id") userId: String
    ): Response<List<SupabaseLike>>
    
    @POST("likes")
    suspend fun createLike(@Body like: SupabaseLike): Response<List<SupabaseLike>>
    
    @DELETE("likes")
    suspend fun deleteLike(
        @Query("post_id") postId: String,
        @Query("user_id") userId: String
    ): Response<Unit>
    
    // Подписки
    @GET("follows?select=*")
    suspend fun getFollows(
        @Query("follower_id") followerId: String,
        @Query("following_id") followingId: String
    ): Response<List<SupabaseFollow>>
    
    @POST("follows")
    suspend fun createFollow(@Body follow: SupabaseFollow): Response<List<SupabaseFollow>>
    
    @DELETE("follows")
    suspend fun deleteFollow(
        @Query("follower_id") followerId: String,
        @Query("following_id") followingId: String
    ): Response<Unit>
    
    // Профили
    @GET("profiles?select=*")
    suspend fun getProfile(@Query("user_id") userId: String): Response<List<SupabaseProfile>>
}
