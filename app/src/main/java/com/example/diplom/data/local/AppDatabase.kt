package com.example.diplom.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.diplom.data.local.dao.FridgeItemDao
import com.example.diplom.data.local.dao.MealPlanDao
import com.example.diplom.data.local.dao.RecipeDao
import com.example.diplom.data.local.entity.FridgeItemEntity
import com.example.diplom.data.local.entity.MealPlanEntity
import com.example.diplom.data.local.entity.RecipeEntity

/**
 * Room Database для приложения
 */
@Database(
    entities = [
        FridgeItemEntity::class,
        RecipeEntity::class,
        com.example.diplom.data.local.entity.SavedRecipeEntity::class,
        com.example.diplom.data.local.entity.PostEntity::class,
        com.example.diplom.data.local.entity.FollowEntity::class,
        com.example.diplom.data.local.entity.LikeEntity::class,
        MealPlanEntity::class
    ],
    version = 11,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    
    abstract fun fridgeDao(): FridgeItemDao
    abstract fun recipeDao(): RecipeDao
    abstract fun savedRecipeDao(): com.example.diplom.data.local.dao.SavedRecipeDao
    abstract fun postDao(): com.example.diplom.data.local.dao.PostDao
    abstract fun followDao(): com.example.diplom.data.local.dao.FollowDao
    abstract fun likeDao(): com.example.diplom.data.local.dao.LikeDao
    abstract fun mealPlanDao(): MealPlanDao
    
    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null
        
        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "foodvision_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
