package com.example.diplom.data.local.dao

import androidx.room.*
import com.example.diplom.data.local.entity.MealPlanEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO для работы с планами питания
 */
@Dao
interface MealPlanDao {

    @Query("SELECT * FROM meal_plans ORDER BY updatedAt DESC")
    fun getAllMealPlans(): Flow<List<MealPlanEntity>>

    @Query("SELECT * FROM meal_plans WHERE isActive = 1 LIMIT 1")
    fun getActiveMealPlan(): Flow<MealPlanEntity?>

    @Query("SELECT * FROM meal_plans WHERE id = :id")
    suspend fun getMealPlanById(id: Int): MealPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMealPlan(mealPlan: MealPlanEntity): Long

    @Update
    suspend fun updateMealPlan(mealPlan: MealPlanEntity)

    @Delete
    suspend fun deleteMealPlan(mealPlan: MealPlanEntity)

    @Query("DELETE FROM meal_plans")
    suspend fun deleteAllMealPlans()

    @Query("UPDATE meal_plans SET isActive = 0")
    suspend fun deactivateAllMealPlans()

    @Query("UPDATE meal_plans SET isActive = 1 WHERE id = :id")
    suspend fun setActiveMealPlan(id: Int)

    @Query("SELECT COUNT(*) FROM meal_plans")
    fun getMealPlanCount(): Flow<Int>
}
