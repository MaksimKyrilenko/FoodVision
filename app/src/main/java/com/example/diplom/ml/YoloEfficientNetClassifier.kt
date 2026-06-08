package com.example.diplom.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.util.Log
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.gpu.CompatibilityList
import org.tensorflow.lite.gpu.GpuDelegate
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.max
import kotlin.math.min

/**
 * Классификатор с архитектурой YOLOv8 + EfficientNet
 * YOLOv8 - детекция объектов на изображении
 * EfficientNet - классификация каждого обнаруженного объекта
 */
class YoloEfficientNetClassifier(private val context: Context) {

    private var yoloInterpreter: Interpreter? = null
    private var efficientNetInterpreter: Interpreter? = null
    private var labels: List<String> = emptyList()
    private var gpuDelegate: GpuDelegate? = null

    companion object {
        private const val TAG = "YoloEfficientNet"
        
        // YOLO параметры
        private const val YOLO_MODEL = "yolo_food.tflite"
        private const val YOLO_INPUT_SIZE = 640
        private const val YOLO_CONFIDENCE_THRESHOLD = 0.5f
        private const val YOLO_IOU_THRESHOLD = 0.45f
        
        // EfficientNet параметры
        private const val EFFICIENTNET_MODEL = "efficientnet_food.tflite"
        private const val EFFICIENTNET_INPUT_SIZE = 224
        private const val LABELS_FILE = "food_labels.txt"
    }

    /**
     * Инициализация обеих моделей
     */
    suspend fun initialize() {
        try {
            Log.d(TAG, "Инициализация YOLOv8 + EfficientNet")
            
            // Загрузка меток
            labels = loadLabels()
            Log.d(TAG, "Загружено ${labels.size} классов")
            
            // Инициализация YOLO
            val yoloBuffer = loadModelFile(YOLO_MODEL)
            if (yoloBuffer != null) {
                val yoloOptions = createInterpreterOptions()
                yoloInterpreter = Interpreter(yoloBuffer, yoloOptions)
                logYoloInfo()
                Log.i(TAG, "YOLO инициализирован")
            }
            
            // Инициализация EfficientNet
            val efficientNetBuffer = loadModelFile(EFFICIENTNET_MODEL)
            if (efficientNetBuffer != null) {
                val efficientNetOptions = createInterpreterOptions()
                efficientNetInterpreter = Interpreter(efficientNetBuffer, efficientNetOptions)
                logEfficientNetInfo()
                Log.i(TAG, "EfficientNet инициализирован")
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка инициализации: ${e.message}", e)
        }
    }

    /**
     * Загрузка файла модели
     */
    private fun loadModelFile(modelName: String): MappedByteBuffer? {
        return try {
            val assetFileDescriptor = context.assets.openFd(modelName)
            val inputStream = FileInputStream(assetFileDescriptor.fileDescriptor)
            val fileChannel = inputStream.channel
            val startOffset = assetFileDescriptor.startOffset
            val declaredLength = assetFileDescriptor.declaredLength
            val buffer = fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength)
            assetFileDescriptor.close()
            Log.d(TAG, "Модель $modelName загружена: ${declaredLength / 1024 / 1024}MB")
            buffer
        } catch (e: Exception) {
            Log.e(TAG, "Не удалось загрузить $modelName: ${e.message}")
            null
        }
    }

    /**
     * Создание опций интерпретатора
     */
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

    /**
     * Загрузка меток классов
     */
    private fun loadLabels(): List<String> {
        return try {
            context.assets.open(LABELS_FILE).bufferedReader().use { reader ->
                reader.readLines().filter { it.isNotBlank() }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка загрузки меток: ${e.message}")
            // Дефолтные метки (50 классов Food-101)
            listOf(
                "apple_pie", "baby_back_ribs", "baklava", "beef_carpaccio", "beef_tartare",
                "beet_salad", "beignets", "bibimbap", "bread_pudding", "breakfast_burrito",
                "bruschetta", "caesar_salad", "cannoli", "caprese_salad", "carrot_cake",
                "ceviche", "cheesecake", "cheese_plate", "chicken_curry", "chicken_quesadilla",
                "chicken_wings", "chocolate_cake", "chocolate_mousse", "churros", "clam_chowder",
                "club_sandwich", "crab_cakes", "creme_brulee", "croque_madame", "cup_cakes",
                "deviled_eggs", "donuts", "dumplings", "edamame", "eggs_benedict",
                "escargots", "falafel", "filet_mignon", "fish_and_chips", "foie_gras",
                "french_fries", "french_onion_soup", "french_toast", "fried_calamari", "fried_rice",
                "frozen_yogurt", "garlic_bread", "gnocchi", "greek_salad", "grilled_cheese_sandwich"
            )
        }
    }

    /**
     * Логирование информации о YOLO
     */
    private fun logYoloInfo() {
        yoloInterpreter?.let { interp ->
            try {
                val inputTensor = interp.getInputTensor(0)
                val outputTensor = interp.getOutputTensor(0)
                Log.d(TAG, "YOLO вход: ${inputTensor.shape().contentToString()}")
                Log.d(TAG, "YOLO выход: ${outputTensor.shape().contentToString()}")
            } catch (e: Exception) {
                Log.w(TAG, "Не удалось получить информацию о YOLO: ${e.message}")
            }
        }
    }

    /**
     * Логирование информации о EfficientNet
     */
    private fun logEfficientNetInfo() {
        efficientNetInterpreter?.let { interp ->
            try {
                val inputTensor = interp.getInputTensor(0)
                val outputTensor = interp.getOutputTensor(0)
                Log.d(TAG, "EfficientNet вход: ${inputTensor.shape().contentToString()}")
                Log.d(TAG, "EfficientNet выход: ${outputTensor.shape().contentToString()}")
            } catch (e: Exception) {
                Log.w(TAG, "Не удалось получить информацию о EfficientNet: ${e.message}")
            }
        }
    }

    /**
     * Основной метод классификации
     * Пайплайн: YOLO детекция → обрезка → EfficientNet классификация
     */
    suspend fun classifyImage(bitmap: Bitmap): List<Pair<String, Float>> {
        if (yoloInterpreter == null || efficientNetInterpreter == null) {
            Log.w(TAG, "Модели не загружены")
            return emptyList()
        }

        try {
            val startTime = System.currentTimeMillis()
            
            // Шаг 1: YOLO детекция
            val detections = detectObjects(bitmap)
            Log.d(TAG, "YOLO обнаружил ${detections.size} объектов")
            
            if (detections.isEmpty()) {
                Log.d(TAG, "Объекты не обнаружены")
                return emptyList()
            }
            
            // Шаг 2: Классификация каждого обнаруженного объекта
            val results = mutableListOf<Pair<String, Float>>()
            
            for ((index, detection) in detections.withIndex()) {
                val croppedBitmap = cropBitmap(bitmap, detection.bbox)
                val classification = classifyObject(croppedBitmap)
                
                if (classification != null) {
                    results.add(classification)
                    Log.d(TAG, "Объект $index: ${classification.first} (${(classification.second * 100).toInt()}%)")
                }
            }
            
            val totalTime = System.currentTimeMillis() - startTime
            Log.d(TAG, "Полная обработка: ${totalTime}ms")
            
            // Группировка и сортировка результатов
            return results
                .groupBy { it.first }
                .map { (label, items) -> label to items.maxOf { it.second } }
                .sortedByDescending { it.second }
            
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка классификации: ${e.message}", e)
            return emptyList()
        }
    }

    /**
     * Детекция объектов с помощью YOLO
     */
    private fun detectObjects(bitmap: Bitmap): List<Detection> {
        val inputBuffer = preprocessForYolo(bitmap)
        
        // Выходной тензор YOLO: [1, num_detections, 5 + num_classes]
        // 5 = x, y, w, h, confidence
        val outputArray = Array(1) { Array(25200) { FloatArray(5 + labels.size) } }
        
        yoloInterpreter?.run(inputBuffer, outputArray)
        
        return parseYoloOutput(outputArray[0], bitmap.width, bitmap.height)
    }

    /**
     * Предобработка изображения для YOLO
     */
    private fun preprocessForYolo(bitmap: Bitmap): ByteBuffer {
        val resizedBitmap = Bitmap.createScaledBitmap(bitmap, YOLO_INPUT_SIZE, YOLO_INPUT_SIZE, true)
        
        val inputBuffer = ByteBuffer.allocateDirect(
            YOLO_INPUT_SIZE * YOLO_INPUT_SIZE * 3 * 4
        ).apply {
            order(ByteOrder.nativeOrder())
        }
        
        val pixels = IntArray(YOLO_INPUT_SIZE * YOLO_INPUT_SIZE)
        resizedBitmap.getPixels(pixels, 0, YOLO_INPUT_SIZE, 0, 0, YOLO_INPUT_SIZE, YOLO_INPUT_SIZE)
        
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

    /**
     * Парсинг выхода YOLO
     */
    private fun parseYoloOutput(output: Array<FloatArray>, imgWidth: Int, imgHeight: Int): List<Detection> {
        val detections = mutableListOf<Detection>()
        
        for (detection in output) {
            val confidence = detection[4]
            
            if (confidence >= YOLO_CONFIDENCE_THRESHOLD) {
                val x = detection[0]
                val y = detection[1]
                val w = detection[2]
                val h = detection[3]
                
                // Преобразование координат
                val left = ((x - w / 2) * imgWidth).coerceIn(0f, imgWidth.toFloat())
                val top = ((y - h / 2) * imgHeight).coerceIn(0f, imgHeight.toFloat())
                val right = ((x + w / 2) * imgWidth).coerceIn(0f, imgWidth.toFloat())
                val bottom = ((y + h / 2) * imgHeight).coerceIn(0f, imgHeight.toFloat())
                
                val bbox = RectF(left, top, right, bottom)
                detections.add(Detection(bbox, confidence))
            }
        }
        
        // Non-Maximum Suppression
        return applyNMS(detections)
    }

    /**
     * Non-Maximum Suppression
     */
    private fun applyNMS(detections: List<Detection>): List<Detection> {
        val sorted = detections.sortedByDescending { it.confidence }
        val selected = mutableListOf<Detection>()
        
        for (detection in sorted) {
            var shouldSelect = true
            
            for (selectedDetection in selected) {
                val iou = calculateIoU(detection.bbox, selectedDetection.bbox)
                if (iou > YOLO_IOU_THRESHOLD) {
                    shouldSelect = false
                    break
                }
            }
            
            if (shouldSelect) {
                selected.add(detection)
            }
        }
        
        return selected
    }

    /**
     * Вычисление IoU (Intersection over Union)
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
        val box1Area = (box1.right - box1.left) * (box1.bottom - box1.top)
        val box2Area = (box2.right - box2.left) * (box2.bottom - box2.top)
        val unionArea = box1Area + box2Area - intersectArea
        
        return intersectArea / unionArea
    }

    /**
     * Обрезка изображения по bbox
     */
    private fun cropBitmap(bitmap: Bitmap, bbox: RectF): Bitmap {
        val x = bbox.left.toInt().coerceIn(0, bitmap.width - 1)
        val y = bbox.top.toInt().coerceIn(0, bitmap.height - 1)
        val width = (bbox.width().toInt()).coerceIn(1, bitmap.width - x)
        val height = (bbox.height().toInt()).coerceIn(1, bitmap.height - y)
        
        return Bitmap.createBitmap(bitmap, x, y, width, height)
    }

    /**
     * Классификация объекта с помощью EfficientNet
     */
    private fun classifyObject(bitmap: Bitmap): Pair<String, Float>? {
        val inputBuffer = preprocessForEfficientNet(bitmap)
        
        val outputArray = Array(1) { FloatArray(labels.size) }
        efficientNetInterpreter?.run(inputBuffer, outputArray)
        
        val probabilities = softmax(outputArray[0])
        val maxIndex = probabilities.indices.maxByOrNull { probabilities[it] } ?: return null
        val maxProb = probabilities[maxIndex]
        
        return if (maxProb >= 0.3f && maxIndex < labels.size) {
            labels[maxIndex] to maxProb
        } else {
            null
        }
    }

    /**
     * Предобработка для EfficientNet
     */
    private fun preprocessForEfficientNet(bitmap: Bitmap): ByteBuffer {
        val resizedBitmap = Bitmap.createScaledBitmap(
            bitmap, 
            EFFICIENTNET_INPUT_SIZE, 
            EFFICIENTNET_INPUT_SIZE, 
            true
        )
        
        val inputBuffer = ByteBuffer.allocateDirect(
            EFFICIENTNET_INPUT_SIZE * EFFICIENTNET_INPUT_SIZE * 3 * 4
        ).apply {
            order(ByteOrder.nativeOrder())
        }
        
        val pixels = IntArray(EFFICIENTNET_INPUT_SIZE * EFFICIENTNET_INPUT_SIZE)
        resizedBitmap.getPixels(
            pixels, 0, EFFICIENTNET_INPUT_SIZE, 
            0, 0, EFFICIENTNET_INPUT_SIZE, EFFICIENTNET_INPUT_SIZE
        )
        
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

    /**
     * Softmax функция
     */
    private fun softmax(logits: FloatArray): FloatArray {
        val maxLogit = logits.maxOrNull() ?: 0f
        val expValues = logits.map { Math.exp((it - maxLogit).toDouble()).toFloat() }
        val sumExp = expValues.sum()
        return expValues.map { it / sumExp }.toFloatArray()
    }

    /**
     * Проверка готовности
     */
    fun isReady(): Boolean = yoloInterpreter != null && efficientNetInterpreter != null

    /**
     * Освобождение ресурсов
     */
    fun close() {
        yoloInterpreter?.close()
        efficientNetInterpreter?.close()
        gpuDelegate?.close()
        yoloInterpreter = null
        efficientNetInterpreter = null
        gpuDelegate = null
        Log.d(TAG, "Ресурсы освобождены")
    }

    /**
     * Класс для хранения детекции
     */
    data class Detection(
        val bbox: RectF,
        val confidence: Float
    )
}
