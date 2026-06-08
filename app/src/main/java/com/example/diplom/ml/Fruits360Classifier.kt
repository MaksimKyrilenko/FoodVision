package com.example.diplom.ml

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.File
import java.io.FileOutputStream
import java.nio.FloatBuffer

/**
 * Результат классификации
 */
data class ClassificationResult(
    val label: String,
    val confidence: Float,
    val displayName: String
)

/**
 * Интерфейс для классификаторов
 */
interface IClassifier {
    fun initialize(): Boolean
    fun classify(bitmap: Bitmap): List<ClassificationResult>
    fun close()
    fun isReady(): Boolean = false
}

/**
 * Классификатор на основе модели Fruits-360 (78 классов фруктов и овощей)
 * Обучена на датасете Fruits-360 с точностью 99.9%
 * Использует ONNX Runtime для inference
 */
class Fruits360Classifier(private val context: Context) : IClassifier {
    
    private var ortSession: OrtSession? = null
    private var ortEnv: OrtEnvironment? = null
    private var labels: List<String> = emptyList()
    
    companion object {
        private const val TAG = "Fruits360Classifier"
        private const val MODEL_NAME = "yolo_fruits360.onnx"
        private const val LABELS_NAME = "fruits_labels.txt"
        private const val INPUT_SIZE = 100  // Модель обучена на 100x100
    }
    
    override fun isReady(): Boolean = ortSession != null && labels.isNotEmpty()
    
    override fun initialize(): Boolean {
        return try {
            Log.d(TAG, "========================================")
            Log.d(TAG, "Инициализация Fruits360 классификатора...")
            Log.d(TAG, "========================================")
            
            // Инициализируем ONNX Runtime
            ortEnv = OrtEnvironment.getEnvironment()
            Log.d(TAG, "✓ ONNX Environment создан")
            
            // Загружаем модель
            val modelFile = assetFilePath(MODEL_NAME)
            Log.d(TAG, "Путь к модели: $modelFile")
            
            ortSession = ortEnv?.createSession(modelFile)
            Log.d(TAG, "✓ Модель загружена: $MODEL_NAME")
            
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
            
            // Логируем первые 10 классов для проверки
            Log.d(TAG, "Первые 10 классов: ${labels.take(10).joinToString(", ")}")
            
            // Проверяем наличие zucchini и peach
            val zucchiniIndex = labels.indexOf("zucchini")
            val peachIndex = labels.indexOf("peach")
            if (zucchiniIndex >= 0) {
                Log.d(TAG, "✓ zucchini найден на позиции $zucchiniIndex")
            } else {
                Log.w(TAG, "⚠ zucchini НЕ найден в списке классов!")
            }
            if (peachIndex >= 0) {
                Log.d(TAG, "✓ peach найден на позиции $peachIndex")
            }
            
            Log.d(TAG, "========================================")
            Log.d(TAG, "✓✓✓ FRUITS360 ГОТОВ К РАБОТЕ ✓✓✓")
            Log.d(TAG, "========================================")
            
            true
        } catch (e: Exception) {
            Log.e(TAG, "========================================")
            Log.e(TAG, "❌ ОШИБКА ИНИЦИАЛИЗАЦИИ FRUITS360")
            Log.e(TAG, "========================================")
            Log.e(TAG, "Ошибка: ${e.message}", e)
            Log.e(TAG, "Stack trace:", e)
            false
        }
    }
    
    override fun classify(bitmap: Bitmap): List<ClassificationResult> {
        return try {
            Log.d(TAG, "========================================")
            Log.d(TAG, "FRUITS360 КЛАССИФИКАЦИЯ")
            Log.d(TAG, "========================================")
            
            val currentSession = ortSession ?: run {
                Log.e(TAG, "❌ Модель не инициализирована")
                return emptyList()
            }
            
            val currentEnv = ortEnv ?: run {
                Log.e(TAG, "❌ ONNX Environment не инициализирован")
                return emptyList()
            }
            
            Log.d(TAG, "Размер изображения: ${bitmap.width}x${bitmap.height}")
            
            // Изменяем размер изображения
            val resizedBitmap = Bitmap.createScaledBitmap(bitmap, INPUT_SIZE, INPUT_SIZE, true)
            Log.d(TAG, "Изменён размер: ${INPUT_SIZE}x${INPUT_SIZE}")
            
            // Конвертируем в тензор
            val inputTensor = preprocessImage(resizedBitmap, currentEnv)
            Log.d(TAG, "Тензор создан")
            
            // Inference
            val inputName = currentSession.inputNames.iterator().next()
            val outputs = currentSession.run(mapOf(inputName to inputTensor))
            Log.d(TAG, "Inference выполнен")
            
            // Отладка типа выхода
            Log.d(TAG, "Output type: ${outputs[0].value?.javaClass?.name}")
            Log.d(TAG, "Output info: ${outputs[0].info}")
            
            // Получаем результат
            val outputValue = outputs[0].value
            Log.d(TAG, "Output value type: ${outputValue?.javaClass?.name}")
            
            val logits = when (outputValue) {
                is Array<*> -> {
                    Log.d(TAG, "Output is Array, size: ${(outputValue as Array<*>).size}")
                    val firstElement = outputValue[0]
                    Log.d(TAG, "First element type: ${firstElement?.javaClass?.name}")
                    when (firstElement) {
                        is FloatArray -> {
                            Log.d(TAG, "First element is FloatArray, size: ${firstElement.size}")
                            firstElement
                        }
                        else -> {
                            Log.e(TAG, "Unexpected first element type")
                            FloatArray(78) { 1f / 78f }
                        }
                    }
                }
                is FloatArray -> {
                    Log.d(TAG, "Output is FloatArray directly, size: ${outputValue.size}")
                    outputValue
                }
                else -> {
                    Log.e(TAG, "Unexpected output type: ${outputValue?.javaClass?.name}")
                    FloatArray(78) { 1f / 78f }
                }
            }
            
            // Логируем сырые логиты ДО softmax
            Log.d(TAG, "Raw logits (first 10): ${logits.take(10).joinToString(", ") { "%.4f".format(it) }}")
            Log.d(TAG, "Logits min: ${logits.minOrNull()}, max: ${logits.maxOrNull()}")
            Log.d(TAG, "Logits size: ${logits.size}")
            
            // Softmax уже применён внутри модели YOLO при экспорте в ONNX
            // Логиты - это уже вероятности (все между 0 и 1, сумма ≈ 1)
            val probabilities = logits.toList()
            
            Log.d(TAG, "Probabilities (first 10): ${probabilities.take(10).joinToString(", ") { "%.4f".format(it) }}")
            Log.d(TAG, "Probabilities sum: ${probabilities.sum()}")
            
            // Создаём результаты
            val results = labels.indices.map { i ->
                ClassificationResult(
                    label = labels[i],
                    confidence = probabilities[i],
                    displayName = translateLabel(labels[i])
                )
            }
            
            // Сортируем по уверенности
            val topResults = results.sortedByDescending { it.confidence }.take(5)
            
            // Логируем топ-5
            Log.d(TAG, "========================================")
            Log.d(TAG, "Топ-5 результатов FRUITS360:")
            Log.d(TAG, "========================================")
            topResults.forEachIndexed { index, result ->
                Log.d(TAG, "  ${index + 1}. ${result.label} (${result.displayName}): ${(result.confidence * 100).toInt()}%")
            }
            Log.d(TAG, "========================================")
            
            // Закрываем тензоры
            inputTensor.close()
            outputs.close()  // Правильный способ закрытия ONNX Runtime результата
            
            topResults
            
        } catch (e: Exception) {
            Log.e(TAG, "========================================")
            Log.e(TAG, "❌ ОШИБКА КЛАССИФИКАЦИИ FRUITS360")
            Log.e(TAG, "========================================")
            Log.e(TAG, "Ошибка: ${e.message}", e)
            Log.e(TAG, "Stack trace:", e)
            emptyList()
        }
    }
    
    /**
     * Предобработка изображения
     * YOLO использует простую нормализацию: pixel / 255.0
     */
    private fun preprocessImage(bitmap: Bitmap, env: OrtEnvironment): OnnxTensor {
        val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
        bitmap.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
        
        // Создаём FloatBuffer для тензора [1, 3, 100, 100]
        val buffer = FloatBuffer.allocate(1 * 3 * INPUT_SIZE * INPUT_SIZE)
        
        // Заполняем буфер с YOLO нормализацией (CHW формат)
        // YOLO: просто делим на 255, без вычитания mean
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
        
        // Логируем первые несколько значений для отладки
        val firstValues = FloatArray(10)
        buffer.get(firstValues)
        buffer.rewind()
        Log.d(TAG, "Первые 10 значений тензора: ${firstValues.joinToString(", ") { "%.3f".format(it) }}")
        Log.d(TAG, "Диапазон: [${firstValues.minOrNull()}, ${firstValues.maxOrNull()}]")
        
        // Создаём тензор
        val shape = longArrayOf(1, 3, INPUT_SIZE.toLong(), INPUT_SIZE.toLong())
        return OnnxTensor.createTensor(env, buffer, shape)
    }
    
    override fun close() {
        ortSession?.close()
        ortSession = null
        labels = emptyList()
        Log.d(TAG, "Классификатор закрыт")
    }
    
    /**
     * Переводит английское название на русский
     */
    private fun translateLabel(label: String): String {
        return when (label.lowercase()) {
            "apple" -> "Яблоко"
            "banana" -> "Банан"
            "orange" -> "Апельсин"
            "lemon" -> "Лимон"
            "pear" -> "Груша"
            "peach" -> "Персик"
            "cherry" -> "Вишня"
            "strawberry" -> "Клубника"
            "grape" -> "Виноград"
            "watermelon" -> "Арбуз"
            "kiwi" -> "Киви"
            "mango" -> "Манго"
            "pineapple" -> "Ананас"
            "pomegranate" -> "Гранат"
            "raspberry" -> "Малина"
            "blueberry" -> "Черника"
            "blackberry" -> "Ежевика"
            "cucumber" -> "Огурец"
            "tomato" -> "Помидор"
            "potato" -> "Картофель"
            "carrot" -> "Морковь"
            "onion" -> "Лук"
            "pepper" -> "Перец"
            "zucchini" -> "Кабачок"
            "eggplant" -> "Баклажан"
            "cabbage" -> "Капуста"
            "cauliflower" -> "Цветная капуста"
            "corn" -> "Кукуруза"
            "avocado" -> "Авокадо"
            "grapefruit" -> "Грейпфрут"
            "mandarine" -> "Мандарин"
            "clementine" -> "Клементин"
            "limes" -> "Лайм"
            "apricot" -> "Абрикос"
            "plum" -> "Слива"
            "nectarine" -> "Нектарин"
            "melon" -> "Дыня"
            "cantaloupe" -> "Канталупа"
            "papaya" -> "Папайя"
            "guava" -> "Гуава"
            "kaki" -> "Хурма"
            "fig" -> "Инжир"
            "dates" -> "Финики"
            "pomelo" -> "Помело"
            "quince" -> "Айва"
            "physalis" -> "Физалис"
            "carambola" -> "Карамбола"
            "pitahaya" -> "Питайя"
            "lychee" -> "Личи"
            "rambutan" -> "Рамбутан"
            "mangostan" -> "Мангостин"
            "passion" -> "Маракуйя"
            "maracuja" -> "Маракуйя"
            "cherimoya" -> "Черимойя"
            "granadilla" -> "Гранадилла"
            "tamarillo" -> "Тамарилло"
            "kumquats" -> "Кумкват"
            "tangelo" -> "Танжело"
            "gooseberry" -> "Крыжовник"
            "redcurrant" -> "Красная смородина"
            "huckleberry" -> "Черника"
            "mulberry" -> "Шелковица"
            "beetroot" -> "Свекла"
            "ginger" -> "Имбирь"
            "kohlrabi" -> "Кольраби"
            "pepino" -> "Пепино"
            "cactus" -> "Кактус"
            "bean" -> "Фасоль"
            "almonds" -> "Миндаль"
            "hazelnut" -> "Фундук"
            "walnut" -> "Грецкий орех"
            "chestnut" -> "Каштан"
            "pistachio" -> "Фисташки"
            "peanut" -> "Арахис"
            "nut" -> "Орех"
            "cocos" -> "Кокос"
            "caju" -> "Кешью"
            "salak" -> "Салак"
            else -> label.replaceFirstChar { it.uppercase() }
        }
    }
    
    /**
     * Копирует файл из assets во внутреннее хранилище
     */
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
