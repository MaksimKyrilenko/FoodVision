package com.example.diplom.ml

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Улучшенный класс для загрузки модели TensorFlow Lite
 * Поддерживает несколько источников и обработку ошибок
 */
object ModelDownloader {

    private const val TAG = "ModelDownloader"
    
    // Несколько вариантов моделей для загрузки
    private val MODEL_URLS = listOf(
        // MobileNetV2 - легкая и быстрая модель
        "https://storage.googleapis.com/tfhub-lite-models/google/lite-model/mobilenet_v2_1.0_224/1/default/1.tflite",
        // EfficientNet Lite0 - более точная модель
        "https://storage.googleapis.com/tfhub-lite-models/tensorflow/lite-model/efficientnet/lite0/fp32/2.tflite",
        // MobileNetV3 - новая версия
        "https://storage.googleapis.com/tfhub-lite-models/google/lite-model/mobilenet_v3_small_100_224/feature_vector/5/default/1.tflite"
    )
    
    private const val MODEL_FILE_NAME = "food_model.tflite"
    private const val LABELS_FILE_NAME = "labels.txt"
    private const val MIN_MODEL_SIZE = 1024 * 1024 // 1MB минимум

    /**
     * Проверка наличия модели
     */
    fun isModelAvailable(context: Context): Boolean {
        // Проверяем в assets
        try {
            val assetFd = context.assets.openFd(MODEL_FILE_NAME)
            val size = assetFd.length
            assetFd.close()
            
            if (size > MIN_MODEL_SIZE) {
                Log.d(TAG, "Модель найдена в assets: $size bytes")
                return true
            }
        } catch (e: Exception) {
            Log.d(TAG, "Модель не найдена в assets")
        }

        // Проверяем в internal storage
        val internalFile = File(context.filesDir, MODEL_FILE_NAME)
        val available = internalFile.exists() && internalFile.length() > MIN_MODEL_SIZE
        
        if (available) {
            Log.d(TAG, "Модель найдена в internal storage: ${internalFile.length()} bytes")
        }
        
        return available
    }

    /**
     * Загрузка модели с прогрессом
     */
    suspend fun downloadModel(context: Context, onProgress: (Int) -> Unit = {}): Boolean {
        return withContext(Dispatchers.IO) {
            Log.i(TAG, "Начало загрузки модели")
            
            // Пробуем загрузить из каждого URL по очереди
            for ((index, url) in MODEL_URLS.withIndex()) {
                Log.d(TAG, "Попытка загрузки из источника ${index + 1}/${MODEL_URLS.size}")
                
                val success = downloadFromUrl(context, url, onProgress)
                if (success) {
                    Log.i(TAG, "Модель успешно загружена из источника ${index + 1}")
                    return@withContext true
                }
            }
            
            Log.w(TAG, "Не удалось загрузить модель ни из одного источника")
            false
        }
    }

    /**
     * Загрузка модели с конкретного URL
     */
    private suspend fun downloadFromUrl(
        context: Context, 
        urlString: String, 
        onProgress: (Int) -> Unit
    ): Boolean {
        var connection: HttpURLConnection? = null
        var outputStream: FileOutputStream? = null
        
        return try {
            val url = URL(urlString)
            connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 30000
            connection.readTimeout = 60000
            connection.setRequestProperty("User-Agent", "Mozilla/5.0")
            connection.connect()

            val responseCode = connection.responseCode
            if (responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(TAG, "HTTP ошибка: $responseCode")
                return false
            }

            val fileLength = connection.contentLength
            Log.d(TAG, "Размер файла: $fileLength bytes")
            
            val inputStream = connection.inputStream
            val outputFile = File(context.filesDir, MODEL_FILE_NAME)
            outputStream = FileOutputStream(outputFile)

            val buffer = ByteArray(8192)
            var totalBytesRead = 0L
            var bytesRead: Int
            var lastProgress = 0

            while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                outputStream.write(buffer, 0, bytesRead)
                totalBytesRead += bytesRead
                
                // Обновляем прогресс каждые 5%
                if (fileLength > 0) {
                    val progress = (totalBytesRead * 100 / fileLength).toInt()
                    if (progress >= lastProgress + 5) {
                        lastProgress = progress
                        withContext(Dispatchers.Main) {
                            onProgress(progress)
                        }
                    }
                }
            }

            outputStream.flush()
            outputStream.close()
            inputStream.close()

            // Финальная проверка
            val downloadedSize = outputFile.length()
            Log.d(TAG, "Загружено: $downloadedSize bytes")
            
            if (downloadedSize > MIN_MODEL_SIZE) {
                withContext(Dispatchers.Main) {
                    onProgress(100)
                }
                true
            } else {
                Log.w(TAG, "Загруженный файл слишком маленький")
                outputFile.delete()
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка загрузки: ${e.message}", e)
            false
        } finally {
            outputStream?.close()
            connection?.disconnect()
        }
    }

    /**
     * Получение пути к модели
     */
    fun getModelPath(context: Context): String? {
        // Проверяем internal storage
        val internalFile = File(context.filesDir, MODEL_FILE_NAME)
        if (internalFile.exists() && internalFile.length() > MIN_MODEL_SIZE) {
            return internalFile.absolutePath
        }

        // Проверяем assets
        try {
            val assetFd = context.assets.openFd(MODEL_FILE_NAME)
            val size = assetFd.length
            assetFd.close()
            
            if (size > MIN_MODEL_SIZE) {
                return "assets://$MODEL_FILE_NAME"
            }
        } catch (e: Exception) {
            // Модели нет в assets
        }

        return null
    }

    /**
     * Получение меток классов
     */
    fun getLabels(context: Context): List<String> {
        // Пробуем загрузить из assets
        try {
            return context.assets.open(LABELS_FILE_NAME).bufferedReader().use { reader ->
                reader.readLines().filter { it.isNotBlank() }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Не удалось загрузить метки из assets")
        }

        // Пробуем загрузить из internal storage
        try {
            val labelsFile = File(context.filesDir, LABELS_FILE_NAME)
            if (labelsFile.exists()) {
                return labelsFile.readLines().filter { it.isNotBlank() }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Не удалось загрузить метки из internal storage")
        }

        // Возвращаем стандартные метки
        Log.d(TAG, "Используются стандартные метки")
        return getDefaultLabels()
    }

    /**
     * Стандартные метки для пищевых продуктов
     */
    private fun getDefaultLabels(): List<String> {
        return listOf(
            "apple", "banana", "bread", "burger", "cake",
            "carrot", "cheese", "chicken", "chocolate", "coffee",
            "cookie", "egg", "fish", "grape", "hotdog",
            "ice_cream", "milk", "orange", "pasta", "pizza",
            "potato", "rice", "salad", "sandwich", "soup",
            "steak", "strawberry", "sushi", "tea", "tomato",
            "water", "wine", "yogurt", "avocado", "broccoli",
            "lemon", "pineapple", "watermelon", "cucumber", "mushroom",
            "bell_pepper", "corn", "meat_loaf", "burrito", "espresso",
            "cheeseburger", "mashed_potato", "cauliflower", "zucchini", "pumpkin"
        )
    }

    /**
     * Удаление загруженной модели
     */
    fun deleteModel(context: Context): Boolean {
        return try {
            val modelFile = File(context.filesDir, MODEL_FILE_NAME)
            if (modelFile.exists()) {
                modelFile.delete()
            } else {
                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка удаления модели: ${e.message}")
            false
        }
    }

    /**
     * Получение размера модели
     */
    fun getModelSize(context: Context): Long {
        val internalFile = File(context.filesDir, MODEL_FILE_NAME)
        return if (internalFile.exists()) {
            internalFile.length()
        } else {
            try {
                val assetFd = context.assets.openFd(MODEL_FILE_NAME)
                val size = assetFd.length
                assetFd.close()
                size
            } catch (e: Exception) {
                0L
            }
        }
    }
}
