package com.example.diplom.ml

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.gpu.CompatibilityList
import org.tensorflow.lite.gpu.GpuDelegate
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.max

/**
 * Классификатор на основе обученной YOLOv8 модели для распознавания ингредиентов
 * Модель обучена на 49 классах овощей и фруктов
 */
class YoloIngredientsClassifier(private val context: Context) {

    private var interpreter: Interpreter? = null
    private var labels: List<String> = emptyList()
    private var gpuDelegate: GpuDelegate? = null

    companion object {
        private const val TAG = "YoloIngredients"
        private const val MODEL_FILE = "yolo_ingredients.tflite"
        private const val LABELS_FILE = "yolo_labels.txt"
        private const val INPUT_SIZE = 640
        private const val CONFIDENCE_THRESHOLD = 0.5f // Повышен порог для лучшей фильтрации
        private const val NUM_DETECTIONS = 8400 // YOLOv8n output
    }

    suspend fun initialize() {
        try {
            Log.d(TAG, "Инициализация YOLO Ingredients Classifier")
            
            // Загрузка меток
            labels = loadLabels()
            Log.d(TAG, "Загружено ${labels.size} классов ингредиентов")
            
            // Загрузка модели
            val modelBuffer = loadModelFile()
            if (modelBuffer != null) {
                val options = createInterpreterOptions()
                interpreter = Interpreter(modelBuffer, options)
                logModelInfo()
                Log.i(TAG, "YOLO модель инициализирована успешно")
            } else {
                Log.e(TAG, "Не удалось загрузить модель")
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка инициализации: ${e.message}", e)
        }
    }

    private fun loadModelFile(): MappedByteBuffer? {
        return try {
            val assetFileDescriptor = context.assets.openFd(MODEL_FILE)
            val inputStream = FileInputStream(assetFileDescriptor.fileDescriptor)
            val fileChannel = inputStream.channel
            val startOffset = assetFileDescriptor.startOffset
            val declaredLength = assetFileDescriptor.declaredLength
            val buffer = fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength)
            assetFileDescriptor.close()
            Log.d(TAG, "Модель загружена: ${declaredLength / 1024 / 1024}MB")
            buffer
        } catch (e: Exception) {
            Log.e(TAG, "Не удалось загрузить модель: ${e.message}")
            null
        }
    }

    private fun createInterpreterOptions(): Interpreter.Options {
        val options = Interpreter.Options()
        options.setNumThreads(4)
        options.setUseXNNPACK(true)
        
        try {
            val compatibilityList = CompatibilityList()
            if (compatibilityList.isDelegateSupportedOnThisDevice) {
                gpuDelegate = GpuDelegate()
                options.addDelegate(gpuDelegate)
                Log.d(TAG, "GPU delegate включен")
            }
        } catch (e: Exception) {
            Log.w(TAG, "GPU delegate недоступен: ${e.message}")
        }
        
        return options
    }

    private fun loadLabels(): List<String> {
        return try {
            context.assets.open(LABELS_FILE).bufferedReader().use { reader ->
                reader.readLines().filter { it.isNotBlank() }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка загрузки меток: ${e.message}")
            emptyList()
        }
    }

    private fun logModelInfo() {
        interpreter?.let { interp ->
            try {
                val inputTensor = interp.getInputTensor(0)
                val outputTensor = interp.getOutputTensor(0)
                Log.d(TAG, "=== ИНФОРМАЦИЯ О МОДЕЛИ ===")
                Log.d(TAG, "Вход: ${inputTensor.shape().contentToString()}, тип: ${inputTensor.dataType()}")
                Log.d(TAG, "Выход: ${outputTensor.shape().contentToString()}, тип: ${outputTensor.dataType()}")
                Log.d(TAG, "Количество классов: ${labels.size}")
                Log.d(TAG, "Первые 5 классов: ${labels.take(5)}")
            } catch (e: Exception) {
                Log.w(TAG, "Не удалось получить информацию о модели: ${e.message}")
            }
        }
    }

    suspend fun classifyImage(bitmap: Bitmap): List<Pair<String, Float>> {
        if (interpreter == null) {
            Log.w(TAG, "Модель не загружена")
            return emptyList()
        }

        try {
            val startTime = System.currentTimeMillis()
            
            Log.d(TAG, "=== НАЧАЛО КЛАССИФИКАЦИИ ===")
            Log.d(TAG, "Размер изображения: ${bitmap.width}x${bitmap.height}")
            
            // Предобработка изображения
            val inputBuffer = preprocessImage(bitmap)
            Log.d(TAG, "Предобработка завершена, размер буфера: ${inputBuffer.capacity()} bytes")
            
            // Выход YOLO: [1, 53, 8400]
            // 53 = 4 (bbox) + 49 (классы)
            val outputArray = Array(1) { Array(53) { FloatArray(NUM_DETECTIONS) } }
            
            // Инференс
            interpreter?.run(inputBuffer, outputArray)
            Log.d(TAG, "Инференс завершен")
            
            // Проверяем первые значения выхода
            Log.d(TAG, "Первые значения выхода:")
            for (i in 0 until min(5, outputArray[0].size)) {
                val values = outputArray[0][i].take(5).joinToString(", ") { "%.3f".format(it) }
                Log.d(TAG, "  output[0][$i][0..4] = [$values]")
            }
            
            // Парсинг результатов
            val results = parseOutput(outputArray[0])
            
            val inferenceTime = System.currentTimeMillis() - startTime
            Log.d(TAG, "=== КЛАССИФИКАЦИЯ ЗАВЕРШЕНА ===")
            Log.d(TAG, "Время: ${inferenceTime}ms, найдено классов: ${results.size}")
            
            return results
            
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка классификации: ${e.message}", e)
            return emptyList()
        }
    }

    private fun preprocessImage(bitmap: Bitmap): ByteBuffer {
        val resizedBitmap = Bitmap.createScaledBitmap(bitmap, INPUT_SIZE, INPUT_SIZE, true)
        
        val inputBuffer = ByteBuffer.allocateDirect(INPUT_SIZE * INPUT_SIZE * 3 * 4).apply {
            order(ByteOrder.nativeOrder())
        }
        
        val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
        resizedBitmap.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
        
        // Нормализация [0, 255] -> [0, 1]
        for (pixel in pixels) {
            val r = (pixel shr 16 and 0xFF) / 255.0f
            val g = (pixel shr 8 and 0xFF) / 255.0f
            val b = (pixel and 0xFF) / 255.0f
            
            inputBuffer.putFloat(r)
            inputBuffer.putFloat(g)
            inputBuffer.putFloat(b)
        }
        
        return inputBuffer
    }

    private fun parseOutput(output: Array<FloatArray>): List<Pair<String, Float>> {
        val detections = mutableMapOf<String, Float>()
        
        // YOLOv8 output format: [53, 8400]
        // output[0..3] = bbox coordinates (x, y, w, h)
        // output[4..52] = class logits (49 classes)
        
        Log.d(TAG, "Парсинг выхода: ${output.size} x ${output[0].size}")
        
        // Логируем статистику логитов для первых 100 детекций
        var minLogit = Float.MAX_VALUE
        var maxLogit = Float.MIN_VALUE
        var sumLogit = 0f
        var count = 0
        
        for (i in 0 until min(100, NUM_DETECTIONS)) {
            for (c in 0 until 49) {
                val logit = output[4 + c][i]
                minLogit = min(minLogit, logit)
                maxLogit = max(maxLogit, logit)
                sumLogit += logit
                count++
            }
        }
        
        val avgLogit = sumLogit / count
        Log.d(TAG, "Статистика логитов (первые 100 детекций):")
        Log.d(TAG, "  Min: $minLogit, Max: $maxLogit, Avg: $avgLogit")
        
        for (i in 0 until NUM_DETECTIONS) {
            // Получаем координаты bbox
            val x = output[0][i]
            val y = output[1][i]
            val w = output[2][i]
            val h = output[3][i]
            
            // Находим класс с максимальным ЛОГИТОМ (не вероятностью)
            var maxLogit = Float.MIN_VALUE
            var maxClass = -1
            
            for (c in 0 until 49) {
                val logit = output[4 + c][i]
                if (logit > maxLogit) {
                    maxLogit = logit
                    maxClass = c
                }
            }
            
            // Применяем sigmoid только для финального результата
            val maxProb = sigmoid(maxLogit)
            
            // Логируем первые несколько детекций для отладки
            if (i < 10) {
                Log.d(TAG, "Детекция $i: класс=$maxClass, logit=$maxLogit, prob=$maxProb, bbox=($x,$y,$w,$h)")
                if (maxClass >= 0 && maxClass < labels.size) {
                    Log.d(TAG, "  -> ${labels[maxClass]}")
                }
            }
            
            // Фильтрация по порогу уверенности (понижаем порог для отладки)
            if (maxProb >= 0.3f && maxClass >= 0 && maxClass < labels.size) {
                val label = labels[maxClass]
                // Сохраняем максимальную вероятность для каждого класса
                val currentMax = detections[label] ?: 0f
                if (maxProb > currentMax) {
                    detections[label] = maxProb
                }
            }
        }
        
        Log.d(TAG, "Найдено уникальных классов: ${detections.size}")
        
        // Сортировка по уверенности
        val results = detections.entries
            .map { it.key to it.value }
            .sortedByDescending { it.second }
            .take(10) // Топ-10 результатов
        
        // Логируем топ результаты
        results.take(5).forEachIndexed { index, (label, conf) ->
            Log.d(TAG, "Топ ${index + 1}: $label (${(conf * 100).toInt()}%)")
        }
        
        return results
    }
    
    /**
     * Sigmoid функция для нормализации логитов
     */
    private fun sigmoid(x: Float): Float {
        return (1.0f / (1.0f + exp(-x)))
    }

    fun isReady(): Boolean = interpreter != null && labels.isNotEmpty()

    fun close() {
        interpreter?.close()
        gpuDelegate?.close()
        interpreter = null
        gpuDelegate = null
        Log.d(TAG, "Ресурсы освобождены")
    }
}
