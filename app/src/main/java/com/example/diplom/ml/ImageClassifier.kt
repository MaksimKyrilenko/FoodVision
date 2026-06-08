package com.example.diplom.ml

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.diplom.utils.ImageUtils
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.gpu.CompatibilityList
import org.tensorflow.lite.gpu.GpuDelegate
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import java.io.FileInputStream
import java.io.File

/**
 * Улучшенный класс для классификации изображений пищевых продуктов
 * Использует TensorFlow Lite модель для распознавания
 * Поддерживает GPU ускорение и оптимизированную предобработку
 */
class ImageClassifier(private val context: Context) {

    private var interpreter: Interpreter? = null
    private var labels: List<String> = emptyList()
    private var gpuDelegate: GpuDelegate? = null
    private var isModelLoaded = false
    private val mlKitClassifier by lazy { MLKitClassifier(context) }
    private val yoloIngredientsClassifier by lazy { YoloIngredientsClassifier(context) }
    private val pyTorchYoloClassifier by lazy { PyTorchYoloClassifier(context) }
    private val fruits360Classifier by lazy { Fruits360Classifier(context) }

    companion object {
        private const val TAG = "ImageClassifier"
        private const val MODEL_FILE = "food_model.tflite"
        private const val LABELS_FILE = "labels.txt"
        private const val INPUT_SIZE = 224
        private const val NUM_CHANNELS = 3
        private const val NUM_BYTES_PER_CHANNEL = 4
        private const val TOP_K_RESULTS = 5
        private const val CONFIDENCE_THRESHOLD = 0.01f
        
        // Параметры нормализации (можно изменить для разных моделей)
        // MobileNetV2 TFHub: [0, 1] без mean/std
        // MobileNetV2 ImageNet: [-1, 1] с mean=127.5, std=127.5
        private const val IMAGE_MEAN = 0f
        private const val IMAGE_STD = 255f
        private const val USE_NORMALIZATION = true // false для [0,1], true для нормализации
    }

    /**
     * Инициализация классификатора с улучшенной обработкой ошибок
     */
    suspend fun initialize() {
        try {
            Log.d(TAG, "Начало инициализации классификатора")
            
            // Приоритет 1: Fruits360 (наша обученная модель на 78 классах)
            try {
                fruits360Classifier.initialize()
                if (fruits360Classifier.isReady()) {
                    isModelLoaded = true
                    Log.i(TAG, "Fruits360 готов к работе")
                    return
                }
            } catch (e: Exception) {
                Log.w(TAG, "Fruits360 недоступен: ${e.message}")
            }
            
            // Приоритет 2: PyTorch YOLO (наша обученная модель с GPU)
            try {
                pyTorchYoloClassifier.initialize()
                if (pyTorchYoloClassifier.isReady()) {
                    isModelLoaded = true
                    Log.i(TAG, "PyTorch YOLO готов к работе")
                    return
                }
            } catch (e: Exception) {
                Log.w(TAG, "PyTorch YOLO недоступен: ${e.message}")
            }
            
            // Приоритет 3: YOLO Ingredients (TFLite версия)
            try {
                yoloIngredientsClassifier.initialize()
                if (yoloIngredientsClassifier.isReady()) {
                    isModelLoaded = true
                    Log.i(TAG, "YOLO Ingredients готов к работе")
                    return
                }
            } catch (e: Exception) {
                Log.w(TAG, "YOLO Ingredients недоступен: ${e.message}")
            }
            
            // Приоритет 4: Стандартная TFLite модель
            labels = loadLabels()
            Log.d(TAG, "Загружено меток: ${labels.size}")

            val modelBuffer = loadModelFile()
            if (modelBuffer == null) {
                Log.w(TAG, "Модель не найдена, используется демо-режим")
                isModelLoaded = false
                return
            }

            val options = createInterpreterOptions()
            interpreter = Interpreter(modelBuffer, options)
            
            logModelInfo()
            
            isModelLoaded = true
            Log.i(TAG, "Классификатор успешно инициализирован")

        } catch (e: Exception) {
            Log.e(TAG, "Ошибка инициализации: ${e.message}", e)
            isModelLoaded = false
            interpreter = null
        }
    }

    /**
     * Загрузка файла модели из assets или internal storage
     */
    private fun loadModelFile(): MappedByteBuffer? {
        return try {
            // Сначала пробуем загрузить из internal storage
            val internalFile = File(context.filesDir, MODEL_FILE)
            if (internalFile.exists() && internalFile.length() > 1024 * 1024) {
                Log.d(TAG, "Загрузка модели из internal storage: ${internalFile.length()} bytes")
                return loadModelFromFile(internalFile)
            }

            // Затем пробуем assets
            val assetFileDescriptor = context.assets.openFd(MODEL_FILE)
            val fileSize = assetFileDescriptor.length
            
            if (fileSize > 1024 * 1024) {
                Log.d(TAG, "Загрузка модели из assets: $fileSize bytes")
                val inputStream = FileInputStream(assetFileDescriptor.fileDescriptor)
                val fileChannel = inputStream.channel
                val startOffset = assetFileDescriptor.startOffset
                val declaredLength = assetFileDescriptor.declaredLength
                val modelBuffer = fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength)
                assetFileDescriptor.close()
                return modelBuffer
            } else {
                Log.w(TAG, "Файл модели слишком маленький: $fileSize bytes")
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Не удалось загрузить модель: ${e.message}")
            null
        }
    }

    /**
     * Загрузка модели из файла
     */
    private fun loadModelFromFile(file: File): MappedByteBuffer {
        val inputStream = FileInputStream(file)
        val fileChannel = inputStream.channel
        val modelBuffer = fileChannel.map(FileChannel.MapMode.READ_ONLY, 0, fileChannel.size())
        inputStream.close()
        return modelBuffer
    }

    /**
     * Создание опций интерпретатора с GPU поддержкой
     */
    private fun createInterpreterOptions(): Interpreter.Options {
        val options = Interpreter.Options()
        
        // Настройка количества потоков
        options.setNumThreads(4)
        
        // Включение XNNPACK для оптимизации на CPU
        options.setUseXNNPACK(true)
        
        // Попытка использовать GPU delegate
        try {
            val compatibilityList = CompatibilityList()
            if (compatibilityList.isDelegateSupportedOnThisDevice) {
                gpuDelegate = GpuDelegate()
                options.addDelegate(gpuDelegate)
                Log.i(TAG, "GPU delegate включен")
            } else {
                Log.d(TAG, "GPU delegate не поддерживается на этом устройстве")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Не удалось инициализировать GPU delegate: ${e.message}")
        }
        
        return options
    }

    /**
     * Загрузка меток классов
     */
    private fun loadLabels(): List<String> {
        return try {
            // Сначала пробуем загрузить ImageNet метки (1001 класс)
            val imageNetLabels = try {
                context.assets.open("labels_imagenet.txt").bufferedReader().use { reader ->
                    reader.readLines().filter { it.isNotBlank() }
                }
            } catch (e: Exception) {
                null
            }
            
            // Если есть ImageNet метки и их достаточно, используем их
            if (imageNetLabels != null && imageNetLabels.size >= 1000) {
                Log.d(TAG, "Используются ImageNet метки: ${imageNetLabels.size} классов")
                return imageNetLabels
            }
            
            // Иначе используем наши метки
            context.assets.open(LABELS_FILE).bufferedReader().use { reader ->
                reader.readLines().filter { it.isNotBlank() }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка загрузки меток: ${e.message}")
            ModelDownloader.getLabels(context)
        }
    }

    /**
     * Логирование информации о модели
     */
    private fun logModelInfo() {
        interpreter?.let { interp ->
            try {
                val inputTensor = interp.getInputTensor(0)
                val outputTensor = interp.getOutputTensor(0)
                
                Log.d(TAG, "Входной тензор: ${inputTensor.shape().contentToString()}, тип: ${inputTensor.dataType()}")
                Log.d(TAG, "Выходной тензор: ${outputTensor.shape().contentToString()}, тип: ${outputTensor.dataType()}")
                Log.d(TAG, "Количество меток: ${labels.size}")
                
                // Проверяем соответствие
                val outputSize = outputTensor.shape()[1]
                if (outputSize != labels.size) {
                    Log.w(TAG, "ВНИМАНИЕ: Размер выхода модели ($outputSize) не совпадает с количеством меток (${labels.size})")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Не удалось получить информацию о тензорах: ${e.message}")
            }
        }
    }

    /**
     * Классификация изображения с улучшенной обработкой
     */
    suspend fun classifyImage(bitmap: Bitmap): List<Pair<String, Float>> {
        // Проверяем кэш
        val cachedResult = ClassificationCache.get(bitmap)
        if (cachedResult != null) {
            Log.d(TAG, "Результат получен из кэша")
            return cachedResult
        }
        
        Log.d(TAG, "========================================")
        Log.d(TAG, "НАЧАЛО КЛАССИФИКАЦИИ")
        Log.d(TAG, "Размер изображения: ${bitmap.width}x${bitmap.height}")
        Log.d(TAG, "========================================")
        
        // Приоритет 1: Fruits360 (наша обученная модель на 78 классах)
        Log.d(TAG, "Проверка Fruits360Classifier...")
        if (fruits360Classifier.isReady()) {
            Log.d(TAG, "✓ Fruits360Classifier готов, используем его")
            try {
                val startTime = System.currentTimeMillis()
                val results = fruits360Classifier.classify(bitmap)
                val processingTime = System.currentTimeMillis() - startTime
                
                if (results.isNotEmpty()) {
                    Log.d(TAG, "✓✓✓ Fruits360: ${results.size} классов за ${processingTime}ms")
                    val formattedResults = results.map { it.label to it.confidence }
                    ClassificationCache.put(bitmap, formattedResults)
                    return formattedResults
                } else {
                    Log.w(TAG, "⚠ Fruits360 вернул пустой результат")
                }
            } catch (e: Exception) {
                Log.e(TAG, "❌ Ошибка Fruits360: ${e.message}", e)
            }
        } else {
            Log.w(TAG, "⚠ Fruits360Classifier НЕ готов")
        }
        
        // Приоритет 2: PyTorch YOLO (наша обученная модель с GPU)
        Log.d(TAG, "Проверка PyTorchYoloClassifier...")
        if (pyTorchYoloClassifier.isReady()) {
            try {
                val startTime = System.currentTimeMillis()
                val results = pyTorchYoloClassifier.classifyImage(bitmap)
                val processingTime = System.currentTimeMillis() - startTime
                
                if (results.isNotEmpty()) {
                    Log.d(TAG, "PyTorch YOLO: ${results.size} классов за ${processingTime}ms")
                    ClassificationCache.put(bitmap, results)
                    return results
                }
            } catch (e: Exception) {
                Log.e(TAG, "Ошибка PyTorch YOLO: ${e.message}", e)
            }
        }
        
        // Приоритет 3: YOLO Ingredients (TFLite версия)
        if (yoloIngredientsClassifier.isReady()) {
            try {
                val startTime = System.currentTimeMillis()
                val results = yoloIngredientsClassifier.classifyImage(bitmap)
                val processingTime = System.currentTimeMillis() - startTime
                
                if (results.isNotEmpty()) {
                    Log.d(TAG, "YOLO Ingredients: ${results.size} классов за ${processingTime}ms")
                    ClassificationCache.put(bitmap, results)
                    return results
                }
            } catch (e: Exception) {
                Log.e(TAG, "Ошибка YOLO Ingredients: ${e.message}", e)
            }
        }
        
        // Приоритет 4: ML Kit (fallback)
        val mlKitResults = try {
            mlKitClassifier.classifyImage(bitmap)
        } catch (e: Exception) {
            Log.w(TAG, "ML Kit недоступен: ${e.message}")
            emptyList()
        }
        
        if (mlKitResults.isNotEmpty()) {
            Log.d(TAG, "ML Kit нашел: ${mlKitResults.joinToString { "${it.first}(${(it.second*100).toInt()}%)" }}")
            ClassificationCache.put(bitmap, mlKitResults)
            return mlKitResults
        }
        
        // Приоритет 5: TensorFlow Lite модель
        if (isModelLoaded && interpreter != null) {
            try {
                val startTime = System.currentTimeMillis()
                
                val inputBuffer = preprocessImage(bitmap)
                val outputSize = interpreter?.getOutputTensor(0)?.shape()?.get(1) ?: labels.size
                val outputArray = Array(1) { FloatArray(outputSize) }

                interpreter?.run(inputBuffer, outputArray)

                val inferenceTime = System.currentTimeMillis() - startTime
                Log.d(TAG, "Время инференса TF Lite: ${inferenceTime}ms")

                val tfLiteResults = postprocessOutput(outputArray[0])
                
                if (tfLiteResults.isNotEmpty() && tfLiteResults.first().second > 0.3f) {
                    Log.d(TAG, "Используются результаты TF Lite")
                    ClassificationCache.put(bitmap, tfLiteResults)
                    return tfLiteResults
                }
            } catch (e: Exception) {
                Log.e(TAG, "Ошибка TF Lite: ${e.message}", e)
            }
        }
        
        // Приоритет 6: ML Kit как fallback
        if (mlKitResults.isNotEmpty()) {
            Log.d(TAG, "Используются результаты ML Kit как fallback")
            ClassificationCache.put(bitmap, mlKitResults)
            return mlKitResults
        }
        
        // Последний fallback - демо-режим
        Log.w(TAG, "Используется демо-режим")
        return MockClassifier.classifyImage(bitmap)
    }

    /**
     * Улучшенная предобработка изображения
     */
    private fun preprocessImage(bitmap: Bitmap): ByteBuffer {
        // Обрезка до квадрата
        val squareBitmap = ImageUtils.cropToSquare(bitmap)
        
        // Изменение размера
        val resizedBitmap = ImageUtils.resizeBitmap(squareBitmap, INPUT_SIZE, INPUT_SIZE)

        // Создание ByteBuffer
        val inputBuffer = ByteBuffer.allocateDirect(
            INPUT_SIZE * INPUT_SIZE * NUM_CHANNELS * NUM_BYTES_PER_CHANNEL
        ).apply {
            order(ByteOrder.nativeOrder())
        }

        // Заполнение буфера с нормализацией
        val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
        resizedBitmap.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)

        for (pixel in pixels) {
            val r = (pixel shr 16 and 0xFF)
            val g = (pixel shr 8 and 0xFF)
            val b = (pixel and 0xFF)

            // Нормализация в зависимости от модели
            if (USE_NORMALIZATION && IMAGE_MEAN != 0f) {
                // Нормализация с mean и std (например [-1, 1])
                inputBuffer.putFloat((r - IMAGE_MEAN) / IMAGE_STD)
                inputBuffer.putFloat((g - IMAGE_MEAN) / IMAGE_STD)
                inputBuffer.putFloat((b - IMAGE_MEAN) / IMAGE_STD)
            } else {
                // Простая нормализация в диапазон [0, 1]
                inputBuffer.putFloat(r / 255.0f)
                inputBuffer.putFloat(g / 255.0f)
                inputBuffer.putFloat(b / 255.0f)
            }
        }

        return inputBuffer
    }

    /**
     * Улучшенная постобработка результатов
     */
    private fun postprocessOutput(output: FloatArray): List<Pair<String, Float>> {
        // Применение softmax
        val probabilities = softmax(output)

        // Создание списка результатов
        val results = mutableListOf<Pair<String, Float>>()
        for (i in probabilities.indices) {
            if (i < labels.size && probabilities[i] >= CONFIDENCE_THRESHOLD) {
                results.add(Pair(labels[i], probabilities[i]))
            }
        }

        // Сортировка и выбор топ-K
        val topResults = results.sortedByDescending { it.second }.take(TOP_K_RESULTS)
        
        // Подробное логирование результатов
        Log.d(TAG, "=== Топ-${topResults.size} результатов ===")
        topResults.forEachIndexed { index, (label, confidence) ->
            Log.d(TAG, "${index + 1}. $label: ${(confidence * 100).toInt()}%")
        }
        
        // Логируем максимальную вероятность
        val maxProb = probabilities.maxOrNull() ?: 0f
        val maxIndex = probabilities.indexOfFirst { it == maxProb }
        Log.d(TAG, "Максимальная вероятность: ${(maxProb * 100).toInt()}% для индекса $maxIndex")
        if (maxIndex >= 0 && maxIndex < labels.size) {
            Log.d(TAG, "Метка с максимальной вероятностью: ${labels[maxIndex]}")
        }

        return topResults
    }

    /**
     * Функция softmax для нормализации выходных значений
     */
    private fun softmax(logits: FloatArray): FloatArray {
        val maxLogit = logits.maxOrNull() ?: 0f
        val expValues = logits.map { Math.exp((it - maxLogit).toDouble()).toFloat() }
        val sumExp = expValues.sum()
        return expValues.map { it / sumExp }.toFloatArray()
    }

    /**
     * Проверка готовности классификатора
     */
    fun isReady(): Boolean = isModelLoaded && interpreter != null

    /**
     * Освобождение ресурсов
     */
    fun close() {
        try {
            interpreter?.close()
            gpuDelegate?.close()
            mlKitClassifier.close()
            yoloIngredientsClassifier.close()
            pyTorchYoloClassifier.close()
            fruits360Classifier.close()
            interpreter = null
            gpuDelegate = null
            isModelLoaded = false
            Log.d(TAG, "Ресурсы освобождены")
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка при освобождении ресурсов: ${e.message}")
        }
    }
}
