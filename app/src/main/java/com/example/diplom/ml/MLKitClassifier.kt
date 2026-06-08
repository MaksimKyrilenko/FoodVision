package com.example.diplom.ml

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabel
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

/**
 * Улучшенный классификатор на основе Google ML Kit
 * Поддерживает распознавание нескольких объектов на одном изображении
 */
class MLKitClassifier(private val context: Context) {

    // Image Labeling для общей классификации
    private val imageLabeler by lazy {
        val options = ImageLabelerOptions.Builder()
            .setConfidenceThreshold(0.3f)  // Понижаем порог для большего количества результатов
            .build()
        ImageLabeling.getClient(options)
    }

    // Object Detection для распознавания нескольких объектов
    private val objectDetector by lazy {
        val options = ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()
        ObjectDetection.getClient(options)
    }

    companion object {
        private const val TAG = "MLKitClassifier"
        
        // Список пищевых продуктов для фильтрации
        private val FOOD_KEYWORDS = setOf(
            "food", "vegetable", "fruit", "potato", "cucumber", "tomato",
            "carrot", "apple", "banana", "orange", "bread", "meat",
            "fish", "cheese", "egg", "milk", "rice", "pasta", "pizza",
            "burger", "sandwich", "salad", "soup", "cake", "cookie",
            "plant", "produce", "ingredient", "dish", "meal"
        )
    }

    /**
     * Комбинированная классификация с фокусом на конкретные продукты
     */
    suspend fun classifyImage(bitmap: Bitmap): List<Pair<String, Float>> {
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        
        // Используем только Image Labeling (более конкретные результаты)
        val labelResults = detectLabels(inputImage)
        
        // Фильтруем: берем только конкретные продукты, исключаем общие категории
        val specificFoods = labelResults.filter { (label, confidence) ->
            isSpecificFood(label) && confidence >= 0.5f
        }
        
        val results = specificFoods.sortedByDescending { it.second }.take(3)
        
        Log.d(TAG, "ML Kit конкретные продукты: ${results.joinToString { "${it.first}:${(it.second*100).toInt()}%" }}")
        
        return results
    }

    /**
     * Проверка, является ли метка конкретным продуктом (не общей категорией)
     */
    private fun isSpecificFood(label: String): Boolean {
        val lowerLabel = label.lowercase()
        
        // Исключаем общие категории
        val genericCategories = setOf(
            "food", "dish", "meal", "cuisine", "ingredient",
            "vegetable", "fruit", "plant", "produce", "natural foods",
            "whole food", "vegan nutrition", "staple food", "local food"
        )
        
        if (genericCategories.contains(lowerLabel)) {
            return false
        }
        
        // Принимаем конкретные продукты
        val specificFoods = setOf(
            "potato", "cucumber", "tomato", "carrot", "apple",
            "banana", "orange", "lemon", "onion", "garlic",
            "pepper", "cabbage", "lettuce", "broccoli", "cauliflower",
            "eggplant", "zucchini", "pumpkin", "corn", "peas",
            "beans", "bread", "cheese", "egg", "meat", "fish",
            "chicken", "beef", "pork", "rice", "pasta", "pizza",
            "burger", "sandwich", "salad", "soup", "cake", "cookie"
        )
        
        return specificFoods.any { food ->
            lowerLabel.contains(food) || food.contains(lowerLabel)
        }
    }

    /**
     * Детекция объектов на изображении
     */
    private suspend fun detectObjects(inputImage: InputImage): List<Pair<String, Float>> = suspendCoroutine { continuation ->
        objectDetector.process(inputImage)
            .addOnSuccessListener { detectedObjects ->
                val results = mutableListOf<Pair<String, Float>>()
                
                detectedObjects.forEach { obj ->
                    obj.labels.forEach { label ->
                        results.add(Pair(label.text, label.confidence))
                        Log.d(TAG, "Объект обнаружен: ${label.text} (${(label.confidence*100).toInt()}%)")
                    }
                }
                
                continuation.resume(results)
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "Ошибка детекции объектов: ${e.message}")
                continuation.resume(emptyList())
            }
    }

    /**
     * Классификация меток изображения
     */
    private suspend fun detectLabels(inputImage: InputImage): List<Pair<String, Float>> = suspendCoroutine { continuation ->
        imageLabeler.process(inputImage)
            .addOnSuccessListener { labels: List<ImageLabel> ->
                val results = labels.map { label ->
                    Pair(label.text, label.confidence)
                }
                
                Log.d(TAG, "Метки обнаружены: ${results.take(5).joinToString { "${it.first}:${(it.second*100).toInt()}%" }}")
                
                continuation.resume(results)
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "Ошибка классификации меток: ${e.message}")
                continuation.resume(emptyList())
            }
    }

    /**
     * Проверка, относится ли метка к еде
     */
    private fun isFoodRelated(label: String): Boolean {
        val lowerLabel = label.lowercase()
        return FOOD_KEYWORDS.any { keyword ->
            lowerLabel.contains(keyword) || keyword.contains(lowerLabel)
        }
    }

    /**
     * Освобождение ресурсов
     */
    fun close() {
        try {
            imageLabeler.close()
            objectDetector.close()
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка закрытия: ${e.message}")
        }
    }
}
