package com.example.diplom.utils

import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log

/**
 * Улучшенный утилитный класс для работы с изображениями
 * Предоставляет оптимизированные методы для предобработки
 */
object ImageUtils {

    private const val TAG = "ImageUtils"

    /**
     * Изменение размера изображения с высоким качеством
     */
    fun resizeBitmap(bitmap: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        return try {
            Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка изменения размера: ${e.message}")
            bitmap
        }
    }

    /**
     * Обрезка изображения до квадрата (центральная часть)
     */
    fun cropToSquare(bitmap: Bitmap): Bitmap {
        return try {
            val size = minOf(bitmap.width, bitmap.height)
            val x = (bitmap.width - size) / 2
            val y = (bitmap.height - size) / 2
            Bitmap.createBitmap(bitmap, x, y, size, size)
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка обрезки: ${e.message}")
            bitmap
        }
    }

    /**
     * Поворот изображения на заданный угол
     */
    fun rotateBitmap(bitmap: Bitmap, degrees: Float): Bitmap {
        return try {
            val matrix = Matrix().apply {
                postRotate(degrees)
            }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка поворота: ${e.message}")
            bitmap
        }
    }

    /**
     * Нормализация значений пикселей в диапазон [0, 1]
     */
    fun normalizePixel(pixel: Int): Float {
        return pixel / 255.0f
    }

    /**
     * Нормализация значений пикселей в диапазон [-1, 1]
     */
    fun normalizePixelToRange(pixel: Int): Float {
        return (pixel / 127.5f) - 1.0f
    }

    /**
     * Извлечение RGB компонентов из значения пикселя
     */
    fun extractRGB(pixel: Int): Triple<Int, Int, Int> {
        val r = (pixel shr 16 and 0xFF)
        val g = (pixel shr 8 and 0xFF)
        val b = (pixel and 0xFF)
        return Triple(r, g, b)
    }

    /**
     * Создание копии изображения с возможностью изменения конфигурации
     */
    fun createMutableCopy(bitmap: Bitmap): Bitmap {
        return try {
            bitmap.copy(Bitmap.Config.ARGB_8888, true)
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка создания копии: ${e.message}")
            bitmap
        }
    }

    /**
     * Проверка, является ли изображение квадратным
     */
    fun isSquare(bitmap: Bitmap): Boolean {
        return bitmap.width == bitmap.height
    }

    /**
     * Получение информации об изображении
     */
    fun getImageInfo(bitmap: Bitmap): String {
        return buildString {
            append("Размер: ${bitmap.width}x${bitmap.height}\n")
            append("Конфигурация: ${bitmap.config}\n")
            append("Размер в байтах: ${bitmap.byteCount}\n")
            append("Квадратное: ${if (isSquare(bitmap)) "Да" else "Нет"}\n")
        }
    }

    /**
     * Оптимизация размера изображения для обработки
     */
    fun optimizeForProcessing(bitmap: Bitmap, maxSize: Int = 1024): Bitmap {
        return try {
            val width = bitmap.width
            val height = bitmap.height
            
            if (width <= maxSize && height <= maxSize) {
                return bitmap
            }
            
            val scale = minOf(maxSize.toFloat() / width, maxSize.toFloat() / height)
            val newWidth = (width * scale).toInt()
            val newHeight = (height * scale).toInt()
            
            Log.d(TAG, "Оптимизация: ${width}x${height} -> ${newWidth}x${newHeight}")
            
            val optimized = resizeBitmap(bitmap, newWidth, newHeight)
            
            // Освобождаем память от оригинала если он большой
            if (width > maxSize * 2 || height > maxSize * 2) {
                bitmap.recycle()
            }
            
            optimized
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка оптимизации: ${e.message}")
            bitmap
        }
    }

    /**
     * Проверка качества изображения
     */
    fun checkImageQuality(bitmap: Bitmap): ImageQuality {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = width * height
        
        return when {
            pixels < 50000 -> ImageQuality.LOW
            pixels < 200000 -> ImageQuality.MEDIUM
            pixels < 1000000 -> ImageQuality.HIGH
            else -> ImageQuality.VERY_HIGH
        }
    }

    enum class ImageQuality {
        LOW, MEDIUM, HIGH, VERY_HIGH
    }
}
