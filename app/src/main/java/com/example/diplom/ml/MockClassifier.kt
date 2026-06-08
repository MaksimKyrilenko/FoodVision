package com.example.diplom.ml

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import kotlin.random.Random

/**
 * Улучшенная заглушка классификатора для демонстрации без реальной модели
 * Анализирует цвета изображения для более реалистичных результатов
 */
object MockClassifier {

    private const val TAG = "MockClassifier"

    // Расширенный список продуктов с цветовыми ассоциациями
    private val foodByColor = mapOf(
        "red" to listOf("apple", "strawberry", "tomato", "watermelon", "cherry"),
        "orange" to listOf("orange", "carrot", "pumpkin", "mango", "peach"),
        "yellow" to listOf("banana", "lemon", "corn", "pineapple", "cheese"),
        "green" to listOf("broccoli", "cucumber", "avocado", "salad", "grape"),
        "brown" to listOf("bread", "chocolate", "coffee", "steak", "potato"),
        "white" to listOf("milk", "rice", "yogurt", "egg", "cauliflower"),
        "mixed" to listOf("pizza", "burger", "sandwich", "pasta", "sushi")
    )

    /**
     * Улучшенная имитация классификации с анализом цветов
     */
    fun classifyImage(bitmap: Bitmap): List<Pair<String, Float>> {
        Log.d(TAG, "Демо-режим: анализ изображения")
        
        // Имитируем задержку обработки
        Thread.sleep(500)

        // Анализируем доминирующие цвета
        val dominantColor = analyzeDominantColor(bitmap)
        
        // Выбираем продукты на основе цвета
        val colorCategory = getColorCategory(dominantColor)
        val possibleFoods = foodByColor[colorCategory] ?: foodByColor["mixed"]!!
        
        // Генерируем результаты
        val results = mutableListOf<Pair<String, Float>>()
        val shuffledFoods = possibleFoods.shuffled()
        
        // Первый результат с высокой вероятностью
        results.add(Pair(shuffledFoods[0], Random.nextFloat() * 0.25f + 0.65f))
        
        // Второй результат со средней вероятностью
        if (shuffledFoods.size > 1) {
            results.add(Pair(shuffledFoods[1], Random.nextFloat() * 0.15f + 0.15f))
        }
        
        // Третий результат с низкой вероятностью
        if (shuffledFoods.size > 2) {
            results.add(Pair(shuffledFoods[2], Random.nextFloat() * 0.08f + 0.05f))
        }
        
        // Добавляем случайные продукты из других категорий
        val allFoods = foodByColor.values.flatten().shuffled()
        for (food in allFoods) {
            if (results.size >= 5) break
            if (results.none { it.first == food }) {
                results.add(Pair(food, Random.nextFloat() * 0.05f + 0.01f))
            }
        }

        Log.d(TAG, "Демо-результаты: ${results.take(3).joinToString { "${it.first}:${(it.second*100).toInt()}%" }}")
        return results.sortedByDescending { it.second }.take(5)
    }

    /**
     * Анализ доминирующего цвета изображения
     */
    private fun analyzeDominantColor(bitmap: Bitmap): Int {
        val sampleSize = 10
        val width = bitmap.width
        val height = bitmap.height
        
        var totalRed = 0L
        var totalGreen = 0L
        var totalBlue = 0L
        var pixelCount = 0
        
        // Сэмплируем пиксели для определения среднего цвета
        for (x in 0 until width step (width / sampleSize)) {
            for (y in 0 until height step (height / sampleSize)) {
                val pixel = bitmap.getPixel(x, y)
                totalRed += Color.red(pixel)
                totalGreen += Color.green(pixel)
                totalBlue += Color.blue(pixel)
                pixelCount++
            }
        }
        
        val avgRed = (totalRed / pixelCount).toInt()
        val avgGreen = (totalGreen / pixelCount).toInt()
        val avgBlue = (totalBlue / pixelCount).toInt()
        
        return Color.rgb(avgRed, avgGreen, avgBlue)
    }

    /**
     * Определение категории цвета
     */
    private fun getColorCategory(color: Int): String {
        val red = Color.red(color)
        val green = Color.green(color)
        val blue = Color.blue(color)
        
        val max = maxOf(red, green, blue)
        val min = minOf(red, green, blue)
        
        // Проверка на оттенки серого/белого
        if (max - min < 30) {
            return if (max > 200) "white" else "brown"
        }
        
        // Определение доминирующего цвета
        return when (max) {
            red -> when {
                green > 100 && blue < 100 -> "orange"
                green > 100 && blue > 100 -> "mixed"
                else -> "red"
            }
            green -> when {
                red > 100 -> "yellow"
                else -> "green"
            }
            blue -> "mixed"
            else -> "mixed"
        }
    }

    /**
     * Проверка, является ли изображение пищевым продуктом
     */
    fun isFoodItem(bitmap: Bitmap): Boolean {
        return Random.nextFloat() > 0.15f
    }
}