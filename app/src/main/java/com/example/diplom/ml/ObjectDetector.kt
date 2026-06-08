package com.example.diplom.ml

import android.content.Context
import android.graphics.Bitmap
import android.util.Log

/**
 * Обертка для детекции объектов на изображении
 * Использует YOLO для распознавания пищевых продуктов
 */
class ObjectDetector(private val context: Context) {
    
    companion object {
        private const val TAG = "ObjectDetector"
    }
    
    private val fruitsDetector by lazy { FruitsDetector(context) }
    
    /**
     * Выполнить детекцию объектов на изображении
     */
    fun detect(bitmap: Bitmap): List<DetectionResult> {
        return try {
            Log.d(TAG, "Начало детекции объектов")
            fruitsDetector.detect(bitmap)
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка при детекции", e)
            emptyList()
        }
    }
}
