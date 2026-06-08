package com.example.diplom.ml

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import org.pytorch.IValue
import org.pytorch.Module
import org.pytorch.Tensor
import org.pytorch.torchvision.TensorImageUtils
import java.io.File
import java.io.FileOutputStream
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * Классификатор на основе PyTorch Mobile с обученной YOLO моделью
 * Поддерживает детекцию нескольких объектов на одном изображении
 */
class PyTorchYoloClassifier(private val context: Context) {

    private var module: Module? = null
    private var labels: List<String> = emptyList()

    companion object {
        private const val TAG = "PyTorchYolo"
        private const val MODEL_FILE = "yolo_ingredients.pt"
        private const val LABELS_FILE = "yolo_labels.txt"
        private const val INPUT_SIZE = 640
        private const val CONFIDENCE_THRESHOLD = 0.7f  // Повышен для лучшей фильтрации
        private const val IOU_THRESHOLD = 0.45f
        
        // Нормализация для PyTorch (ImageNet mean/std)
        private val NORM_MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
        private val NORM_STD = floatArrayOf(0.229f, 0.224f, 0.225f)
    }

    suspend fun initialize() {
        try {
            Log.d(TAG, "Инициализация PyTorch YOLO классификатора")
            
            // Загрузка меток
            labels = loadLabels()
            Log.d(TAG, "Загружено ${labels.size} классов")
            
            // Загрузка модели
            val modelPath = assetFilePath(MODEL_FILE)
            module = Module.load(modelPath)
            
            Log.i(TAG, "PyTorch YOLO модель загружена успешно")
            
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка инициализации: ${e.message}", e)
            throw e
        }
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

    private fun assetFilePath(assetName: String): String {
        val file = File(context.filesDir, assetName)
        if (file.exists() && file.length() > 0) {
            return file.absolutePath
        }

        context.assets.open(assetName).use { inputStream ->
            FileOutputStream(file).use { outputStream ->
                val buffer = ByteArray(4 * 1024)
                var read: Int
                while (inputStream.read(buffer).also { read = it } != -1) {
                    outputStream.write(buffer, 0, read)
                }
                outputStream.flush()
            }
        }
        return file.absolutePath
    }

    suspend fun classifyImage(bitmap: Bitmap): List<Pair<String, Float>> {
        if (module == null) {
            Log.w(TAG, "Модель не загружена")
            return emptyList()
        }

        try {
            val startTime = System.currentTimeMillis()
            
            Log.d(TAG, "=== НАЧАЛО КЛАССИФИКАЦИИ ===")
            Log.d(TAG, "Размер изображения: ${bitmap.width}x${bitmap.height}")
            
            // Предобработка изображения
            val resizedBitmap = Bitmap.createScaledBitmap(bitmap, INPUT_SIZE, INPUT_SIZE, true)
            
            // Конвертация в тензор с нормализацией
            val inputTensor = TensorImageUtils.bitmapToFloat32Tensor(
                resizedBitmap,
                NORM_MEAN,
                NORM_STD
            )
            
            Log.d(TAG, "Тензор создан: ${inputTensor.shape().contentToString()}")
            
            // Инференс
            val outputTensor = module!!.forward(IValue.from(inputTensor)).toTensor()
            val outputs = outputTensor.dataAsFloatArray
            
            Log.d(TAG, "Выход модели: ${outputTensor.shape().contentToString()}")
            Log.d(TAG, "Размер выхода: ${outputs.size}")
            
            // Парсинг результатов YOLO
            val results = parseYoloOutput(outputs, outputTensor.shape())
            
            val inferenceTime = System.currentTimeMillis() - startTime
            Log.d(TAG, "=== КЛАССИФИКАЦИЯ ЗАВЕРШЕНА ===")
            Log.d(TAG, "Время: ${inferenceTime}ms, найдено объектов: ${results.size}")
            
            return results
            
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка классификации: ${e.message}", e)
            return emptyList()
        }
    }

    private fun parseYoloOutput(outputs: FloatArray, shape: LongArray): List<Pair<String, Float>> {
        // YOLO output format: [1, 53, 8400]
        // 53 = 4 (bbox: x, y, w, h) + 49 (class scores)
        // 8400 = number of predictions
        
        val numClasses = 49
        val numPredictions = 8400
        
        if (shape.size < 3) {
            Log.e(TAG, "Неверный формат выхода: ${shape.contentToString()}")
            return emptyList()
        }
        
        val detections = mutableListOf<Detection>()
        
        // Парсим каждую детекцию
        for (i in 0 until numPredictions) {
            // Координаты bbox
            val x = outputs[i]
            val y = outputs[numPredictions + i]
            val w = outputs[2 * numPredictions + i]
            val h = outputs[3 * numPredictions + i]
            
            // Находим класс с максимальной вероятностью
            var maxScore = Float.MIN_VALUE
            var maxClass = -1
            
            for (c in 0 until numClasses) {
                val score = outputs[(4 + c) * numPredictions + i]
                if (score > maxScore) {
                    maxScore = score
                    maxClass = c
                }
            }
            
            // Применяем sigmoid к score
            val confidence = sigmoid(maxScore)
            
            // Фильтрация по порогу уверенности
            if (confidence >= CONFIDENCE_THRESHOLD && maxClass >= 0 && maxClass < labels.size) {
                detections.add(Detection(
                    classId = maxClass,
                    confidence = confidence,
                    x = x,
                    y = y,
                    w = w,
                    h = h
                ))
            }
        }
        
        Log.d(TAG, "Найдено детекций до NMS: ${detections.size}")
        
        // Применяем Non-Maximum Suppression
        val filteredDetections = applyNMS(detections, IOU_THRESHOLD)
        
        Log.d(TAG, "Найдено детекций после NMS: ${filteredDetections.size}")
        
        // Группируем по классам и берем максимальную уверенность
        val resultMap = mutableMapOf<String, Float>()
        
        for (detection in filteredDetections) {
            val label = labels[detection.classId]
            val currentMax = resultMap[label] ?: 0f
            if (detection.confidence > currentMax) {
                resultMap[label] = detection.confidence
            }
        }
        
        // Сортируем по уверенности
        val results = resultMap.entries
            .map { it.key to it.value }
            .sortedByDescending { it.second }
            .take(10)
        
        // Логируем топ результаты
        results.take(5).forEachIndexed { index, (label, conf) ->
            Log.d(TAG, "Топ ${index + 1}: $label (${(conf * 100).toInt()}%)")
        }
        
        return results
    }

    private fun applyNMS(detections: List<Detection>, iouThreshold: Float): List<Detection> {
        if (detections.isEmpty()) return emptyList()
        
        // Сортируем по уверенности
        val sorted = detections.sortedByDescending { it.confidence }
        val keep = mutableListOf<Detection>()
        
        for (detection in sorted) {
            var shouldKeep = true
            
            for (kept in keep) {
                // Проверяем только детекции одного класса
                if (detection.classId == kept.classId) {
                    val iou = calculateIoU(detection, kept)
                    if (iou > iouThreshold) {
                        shouldKeep = false
                        break
                    }
                }
            }
            
            if (shouldKeep) {
                keep.add(detection)
            }
        }
        
        return keep
    }

    private fun calculateIoU(det1: Detection, det2: Detection): Float {
        // Конвертируем из center format (x, y, w, h) в corner format (x1, y1, x2, y2)
        val x1_1 = det1.x - det1.w / 2
        val y1_1 = det1.y - det1.h / 2
        val x2_1 = det1.x + det1.w / 2
        val y2_1 = det1.y + det1.h / 2
        
        val x1_2 = det2.x - det2.w / 2
        val y1_2 = det2.y - det2.h / 2
        val x2_2 = det2.x + det2.w / 2
        val y2_2 = det2.y + det2.h / 2
        
        // Вычисляем пересечение
        val xLeft = max(x1_1, x1_2)
        val yTop = max(y1_1, y1_2)
        val xRight = min(x2_1, x2_2)
        val yBottom = min(y2_1, y2_2)
        
        if (xRight < xLeft || yBottom < yTop) {
            return 0f
        }
        
        val intersectionArea = (xRight - xLeft) * (yBottom - yTop)
        
        // Вычисляем площади
        val area1 = det1.w * det1.h
        val area2 = det2.w * det2.h
        
        val unionArea = area1 + area2 - intersectionArea
        
        return if (unionArea > 0) intersectionArea / unionArea else 0f
    }

    private fun sigmoid(x: Float): Float {
        return (1.0f / (1.0f + exp(-x)))
    }

    fun isReady(): Boolean = module != null && labels.isNotEmpty()

    fun close() {
        module = null
        Log.d(TAG, "Ресурсы освобождены")
    }

    private data class Detection(
        val classId: Int,
        val confidence: Float,
        val x: Float,
        val y: Float,
        val w: Float,
        val h: Float
    )
}
