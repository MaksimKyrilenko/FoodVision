package com.example.diplom.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.util.Log
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.example.diplom.utils.FoodTranslations
import java.io.File
import java.io.FileOutputStream
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.min

/**
 * Тип модели детекции
 */
enum class DetectionModel(
    val modelFile: String,
    val displayName: String,
    val description: String
) {
    YOLOV8N(
        "yolo_fruits_detection.onnx",
        "YOLOv8n (Быстрая)",
        "Легкая модель, ~6 MB, 50-60 FPS, mAP50=0.449"
    ),
    YOLOV8S(
        "yolo_fruits_detection_s.onnx",
        "YOLOv8s (Точная)",
        "Точная модель, ~43 MB, 30-40 FPS, mAP50=0.461"
    ),
    YOLOV8S_ROBOFLOW(
        "yolo_fruits_detection_roboflow.onnx",
        "YOLOv8s Roboflow (Лучшая)",
        "Обучена на Roboflow датасете, ~43 MB, 30-40 FPS, mAP50=0.75-0.85"
    )
}

/**
 * Детектор фруктов и овощей на основе YOLOv8 Detection
 * Умеет находить несколько объектов на одном изображении
 * Поддерживает выбор между YOLOv8n (быстрая) и YOLOv8s (точная)
 */
class FruitsDetector(
    private val context: Context,
    private val modelType: DetectionModel = DetectionModel.YOLOV8N
) {
    
    private var ortSession: OrtSession? = null
    private var ortEnv: OrtEnvironment? = null
    private var labels: List<String> = emptyList()
    
    companion object {
        private const val TAG = "FruitsDetector"
        private const val LABELS_NAME = "detection_labels.txt"
        private const val INPUT_SIZE = 640  // YOLOv8 detection стандарт
        private const val CONFIDENCE_THRESHOLD = 0.25f  // Снижен для лучшего recall
        private const val IOU_THRESHOLD = 0.45f  // Порог для NMS
    }
    
    fun isReady(): Boolean = ortSession != null && labels.isNotEmpty()
    
    fun initialize(): Boolean {
        return try {
            Log.d(TAG, "=".repeat(60))
            Log.d(TAG, "Инициализация Fruits Detector (${modelType.displayName})...")
            Log.d(TAG, "=".repeat(60))
            
            // ONNX Runtime
            ortEnv = OrtEnvironment.getEnvironment()
            Log.d(TAG, "✓ ONNX Environment создан")
            
            // Загружаем модель
            val modelFile = assetFilePath(modelType.modelFile)
            ortSession = ortEnv?.createSession(modelFile)
            Log.d(TAG, "✓ Модель загружена: ${modelType.modelFile}")
            
            // Логируем информацию о модели
            ortSession?.let { session ->
                val inputName = session.inputNames.iterator().next()
                val outputName = session.outputNames.iterator().next()
                Log.d(TAG, "Input: $inputName")
                Log.d(TAG, "Output: $outputName")
            }
            
            // Загружаем метки
            labels = context.assets.open(LABELS_NAME).bufferedReader().use { reader ->
                reader.readLines().filter { it.isNotBlank() }
            }
            Log.d(TAG, "✓ Загружено классов: ${labels.size}")
            Log.d(TAG, "Первые 10: ${labels.take(10).joinToString(", ")}")
            
            Log.d(TAG, "=".repeat(60))
            Log.d(TAG, "✓✓✓ DETECTOR ГОТОВ ✓✓✓")
            Log.d(TAG, "=".repeat(60))
            
            true
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка инициализации", e)
            false
        }
    }
    
    /**
     * Детекция объектов на изображении
     * @return Список найденных объектов с координатами
     */
    fun detect(bitmap: Bitmap): List<DetectionResult> {
        return try {
            Log.d(TAG, "=".repeat(60))
            Log.d(TAG, "ДЕТЕКЦИЯ")
            Log.d(TAG, "=".repeat(60))
            
            val currentSession = ortSession ?: run {
                Log.e(TAG, "❌ Модель не инициализирована")
                return emptyList()
            }
            
            val currentEnv = ortEnv ?: run {
                Log.e(TAG, "❌ ONNX Environment не инициализирован")
                return emptyList()
            }
            
            Log.d(TAG, "Размер изображения: ${bitmap.width}x${bitmap.height}")
            
            // Сохраняем оригинальные размеры для масштабирования координат
            val originalWidth = bitmap.width.toFloat()
            val originalHeight = bitmap.height.toFloat()
            
            // Изменяем размер с сохранением пропорций (letterbox)
            val letterboxResult = letterboxResize(bitmap, INPUT_SIZE)
            Log.d(TAG, "Изменён размер: ${INPUT_SIZE}x${INPUT_SIZE}, scale=${letterboxResult.scale}, pad=(${letterboxResult.padX}, ${letterboxResult.padY})")
            
            // Конвертируем в тензор
            val inputTensor = preprocessImage(letterboxResult.bitmap, currentEnv)
            
            // Inference
            val inputName = currentSession.inputNames.iterator().next()
            val outputs = currentSession.run(mapOf(inputName to inputTensor))
            Log.d(TAG, "Inference выполнен")
            
            // Парсим выход YOLOv8
            val detections = parseYoloOutput(
                outputs[0].value,
                originalWidth,
                originalHeight,
                letterboxResult.scale,
                letterboxResult.padX,
                letterboxResult.padY
            )
            
            Log.d(TAG, "Найдено объектов до NMS: ${detections.size}")
            
            // Применяем NMS (Non-Maximum Suppression)
            val filteredDetections = applyNMS(detections)
            
            Log.d(TAG, "=".repeat(60))
            Log.d(TAG, "Найдено объектов: ${filteredDetections.size}")
            filteredDetections.forEachIndexed { i, det ->
                Log.d(TAG, "  ${i + 1}. ${det.displayName}: ${(det.confidence * 100).toInt()}%")
            }
            Log.d(TAG, "=".repeat(60))
            
            // Закрываем ресурсы
            inputTensor.close()
            outputs.close()
            
            filteredDetections
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Ошибка детекции", e)
            emptyList()
        }
    }
    
    /**
     * Изменение размера с сохранением пропорций (letterbox)
     * Возвращает масштабированное изображение и параметры padding
     */
    private data class LetterboxResult(
        val bitmap: Bitmap,
        val scale: Float,
        val padX: Float,
        val padY: Float
    )
    
    private fun letterboxResize(bitmap: Bitmap, targetSize: Int): LetterboxResult {
        val scale = min(
            targetSize.toFloat() / bitmap.width,
            targetSize.toFloat() / bitmap.height
        )
        
        val newWidth = (bitmap.width * scale).toInt()
        val newHeight = (bitmap.height * scale).toInt()
        
        val scaled = Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
        
        // Создаём квадратное изображение с padding
        val result = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(result)
        canvas.drawColor(android.graphics.Color.rgb(114, 114, 114))  // Серый padding
        
        val padX = (targetSize - newWidth) / 2f
        val padY = (targetSize - newHeight) / 2f
        canvas.drawBitmap(scaled, padX, padY, null)
        
        return LetterboxResult(result, scale, padX, padY)
    }
    
    /**
     * Предобработка изображения для YOLOv8
     */
    private fun preprocessImage(bitmap: Bitmap, env: OrtEnvironment): OnnxTensor {
        val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
        bitmap.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
        
        // [1, 3, 640, 640] - CHW формат
        val buffer = FloatBuffer.allocate(1 * 3 * INPUT_SIZE * INPUT_SIZE)
        
        // Нормализация: pixel / 255.0
        for (c in 0..2) {
            for (y in 0 until INPUT_SIZE) {
                for (x in 0 until INPUT_SIZE) {
                    val pixel = pixels[y * INPUT_SIZE + x]
                    val value = when (c) {
                        0 -> (pixel shr 16 and 0xFF) / 255.0f  // R
                        1 -> (pixel shr 8 and 0xFF) / 255.0f   // G
                        else -> (pixel and 0xFF) / 255.0f      // B
                    }
                    buffer.put(value)
                }
            }
        }
        
        buffer.rewind()
        val shape = longArrayOf(1, 3, INPUT_SIZE.toLong(), INPUT_SIZE.toLong())
        return OnnxTensor.createTensor(env, buffer, shape)
    }
    
    /**
     * Парсинг выхода YOLOv8
     * ONNX формат: Array<FloatArray> где shape [1, num_classes + 4, num_boxes]
     * Первый индекс [0] - batch
     * Второй индекс [i] - feature (0-3: bbox, 4+: classes)
     * Третий индекс [j] - box number
     */
    private fun parseYoloOutput(
        output: Any,
        originalWidth: Float,
        originalHeight: Float,
        scale: Float,
        padX: Float,
        padY: Float
    ): List<DetectionResult> {
        val detections = mutableListOf<DetectionResult>()
        
        // Диагностика формата выхода
        Log.d(TAG, "Тип выхода: ${output.javaClass.name}")
        
        // ONNX возвращает [1, 67, 8400] как Array<Array<FloatArray>>
        // Нужно взять первый элемент (batch=0) чтобы получить [67, 8400]
        val outputArray = when (output) {
            is Array<*> -> {
                Log.d(TAG, "Выход - Array, размер: ${output.size}")
                if (output.isNotEmpty()) {
                    Log.d(TAG, "Первый элемент: ${output[0]?.javaClass?.name}")
                    
                    // Проверяем 3D массив [1, 67, 8400]
                    if (output[0] is Array<*>) {
                        val batch0 = output[0] as Array<*>
                        Log.d(TAG, "Batch 0 размер: ${batch0.size}")
                        if (batch0.isNotEmpty() && batch0[0] is FloatArray) {
                            Log.d(TAG, "Размер первого FloatArray: ${(batch0[0] as FloatArray).size}")
                            // Приводим к Array<FloatArray>
                            @Suppress("UNCHECKED_CAST")
                            batch0 as Array<FloatArray>
                        } else {
                            Log.e(TAG, "Неожиданный формат: batch[0] не FloatArray")
                            return emptyList()
                        }
                    } else if (output[0] is FloatArray) {
                        // Уже 2D массив [67, 8400]
                        Log.d(TAG, "Размер первого FloatArray: ${(output[0] as FloatArray).size}")
                        @Suppress("UNCHECKED_CAST")
                        output as Array<FloatArray>
                    } else {
                        Log.e(TAG, "Неожиданный формат выхода ONNX: элементы не FloatArray")
                        return emptyList()
                    }
                } else {
                    Log.e(TAG, "Пустой массив")
                    return emptyList()
                }
            }
            is FloatArray -> {
                Log.d(TAG, "Выход - FloatArray напрямую, размер: ${output.size}")
                // Возможно модель возвращает [1, 67, 8400] как одномерный массив
                // Нужно reshape
                Log.e(TAG, "FloatArray формат пока не поддерживается, нужен reshape")
                return emptyList()
            }
            else -> {
                Log.e(TAG, "Выход ONNX не является массивом, тип: ${output.javaClass.name}")
                return emptyList()
            }
        }
        
        val numClasses = labels.size
        val numFeatures = outputArray.size  // Должно быть 67 (4 + 63)
        val numBoxes = outputArray[0].size  // Должно быть 8400
        
        Log.d(TAG, "Парсинг: features=$numFeatures, boxes=$numBoxes, classes=$numClasses")
        
        if (numFeatures != numClasses + 4) {
            Log.e(TAG, "Несоответствие размерности: ожидалось ${numClasses + 4}, получено $numFeatures")
            return emptyList()
        }
        
        var candidatesCount = 0
        
        for (i in 0 until numBoxes) {
            // Координаты бокса (center x, center y, width, height)
            // Могут быть в пикселях [0, 640] или нормализованными [0, 1]
            var cx = outputArray[0][i]
            var cy = outputArray[1][i]
            var w = outputArray[2][i]
            var h = outputArray[3][i]
            
            // Если координаты нормализованы [0, 1], конвертируем в пиксели
            if (cx <= 1.0f && cy <= 1.0f && w <= 1.0f && h <= 1.0f) {
                cx *= INPUT_SIZE
                cy *= INPUT_SIZE
                w *= INPUT_SIZE
                h *= INPUT_SIZE
            }
            
            // Находим класс с максимальной вероятностью
            var maxConf = 0f
            var maxClassIdx = 0
            
            for (c in 0 until numClasses) {
                val conf = outputArray[4 + c][i]
                if (conf > maxConf) {
                    maxConf = conf
                    maxClassIdx = c
                }
            }
            
            // Логируем первые 10 боксов для отладки
            if (i < 10) {
                val isNormalized = outputArray[0][i] <= 1.0f && outputArray[1][i] <= 1.0f
                Log.d(TAG, "Box $i: normalized=$isNormalized, cx=$cx, cy=$cy, w=$w, h=$h, maxConf=$maxConf, class=${if (maxClassIdx < labels.size) labels[maxClassIdx] else maxClassIdx}")
            }
            
            // Фильтруем по порогу
            if (maxConf >= CONFIDENCE_THRESHOLD) {
                candidatesCount++
                // Преобразуем координаты из 640x640 обратно в оригинальные
                // 1. Убираем padding
                val x1_letterbox = cx - w / 2
                val y1_letterbox = cy - h / 2
                val x2_letterbox = cx + w / 2
                val y2_letterbox = cy + h / 2
                
                // 2. Убираем padding и масштабируем
                val x1 = max(0f, (x1_letterbox - padX) / scale)
                val y1 = max(0f, (y1_letterbox - padY) / scale)
                val x2 = min(originalWidth, (x2_letterbox - padX) / scale)
                val y2 = min(originalHeight, (y2_letterbox - padY) / scale)
                
                // Проверяем валидность бокса
                if (x2 > x1 && y2 > y1) {
                    val label = labels[maxClassIdx]
                    detections.add(
                        DetectionResult(
                            label = label,
                            confidence = maxConf,
                            box = RectF(x1, y1, x2, y2),
                            displayName = FoodTranslations.translate(label)
                        )
                    )
                }
            }
        }
        
        Log.d(TAG, "Кандидатов после фильтрации по confidence ($CONFIDENCE_THRESHOLD): $candidatesCount")
        
        return detections
    }
    
    /**
     * Non-Maximum Suppression - убирает дублирующиеся боксы
     */
    private fun applyNMS(detections: List<DetectionResult>): List<DetectionResult> {
        if (detections.isEmpty()) return emptyList()
        
        // Сортируем по уверенности
        val sorted = detections.sortedByDescending { it.confidence }.toMutableList()
        val result = mutableListOf<DetectionResult>()
        
        while (sorted.isNotEmpty()) {
            val best = sorted.removeAt(0)
            result.add(best)
            
            // Удаляем боксы с высоким IoU
            sorted.removeAll { other ->
                best.label == other.label && calculateIoU(best.box, other.box) > IOU_THRESHOLD
            }
        }
        
        return result
    }
    
    /**
     * Intersection over Union
     */
    private fun calculateIoU(box1: RectF, box2: RectF): Float {
        val intersectLeft = max(box1.left, box2.left)
        val intersectTop = max(box1.top, box2.top)
        val intersectRight = min(box1.right, box2.right)
        val intersectBottom = min(box1.bottom, box2.bottom)
        
        if (intersectRight < intersectLeft || intersectBottom < intersectTop) {
            return 0f
        }
        
        val intersectArea = (intersectRight - intersectLeft) * (intersectBottom - intersectTop)
        val box1Area = box1.width() * box1.height()
        val box2Area = box2.width() * box2.height()
        val unionArea = box1Area + box2Area - intersectArea
        
        return intersectArea / unionArea
    }
    
    fun close() {
        ortSession?.close()
        ortSession = null
        labels = emptyList()
        Log.d(TAG, "Детектор закрыт")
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
}
