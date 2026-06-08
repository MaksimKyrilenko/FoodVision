package com.example.diplom.ml

import android.graphics.Bitmap
import android.util.LruCache

/**
 * Кэш для результатов классификации
 * Позволяет избежать повторной обработки одинаковых изображений
 */
object ClassificationCache {
    
    private const val CACHE_SIZE = 20 // Максимум 20 результатов в кэше
    
    private val cache = LruCache<String, CachedResult>(CACHE_SIZE)
    
    data class CachedResult(
        val results: List<Pair<String, Float>>,
        val timestamp: Long = System.currentTimeMillis()
    )
    
    /**
     * Генерация ключа для изображения
     */
    private fun generateKey(bitmap: Bitmap): String {
        val pixels = IntArray(100)
        val step = bitmap.width / 10
        for (i in 0 until 10) {
            for (j in 0 until 10) {
                val x = (i * step).coerceAtMost(bitmap.width - 1)
                val y = (j * step).coerceAtMost(bitmap.height - 1)
                pixels[i * 10 + j] = bitmap.getPixel(x, y)
            }
        }
        return pixels.contentHashCode().toString()
    }
    
    /**
     * Получение результата из кэша
     */
    fun get(bitmap: Bitmap): List<Pair<String, Float>>? {
        val key = generateKey(bitmap)
        val cached = cache.get(key)
        
        // Проверяем, что результат не старше 5 минут
        if (cached != null && System.currentTimeMillis() - cached.timestamp < 300000) {
            return cached.results
        }
        
        return null
    }
    
    /**
     * Сохранение результата в кэш
     */
    fun put(bitmap: Bitmap, results: List<Pair<String, Float>>) {
        val key = generateKey(bitmap)
        cache.put(key, CachedResult(results))
    }
    
    /**
     * Очистка кэша
     */
    fun clear() {
        cache.evictAll()
    }
    
    /**
     * Получение размера кэша
     */
    fun size(): Int = cache.size()
}
