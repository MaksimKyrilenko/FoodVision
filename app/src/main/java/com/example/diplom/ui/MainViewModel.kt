package com.example.diplom.ui

import android.app.Application
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.diplom.ml.ImageClassifier
import com.example.diplom.ml.ModelDownloader
import com.example.diplom.utils.FoodTranslations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Улучшенный ViewModel для главного экрана
 * Управляет логикой классификации изображений и состоянием UI
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val imageClassifier: ImageClassifier = ImageClassifier(application)
    private val TAG = "MainViewModel"

    // LiveData для результата классификации
    private val _classificationResult = MutableLiveData<String>()
    val classificationResult: LiveData<String> = _classificationResult

    // LiveData для состояния загрузки
    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    // LiveData для ошибок
    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    // LiveData для статуса модели
    private val _modelStatus = MutableLiveData<ModelStatus>()
    val modelStatus: LiveData<ModelStatus> = _modelStatus

    // LiveData для прогресса загрузки
    private val _downloadProgress = MutableLiveData<Int>()
    val downloadProgress: LiveData<Int> = _downloadProgress

    sealed class ModelStatus {
        object NotLoaded : ModelStatus()
        object Downloading : ModelStatus()
        object Ready : ModelStatus()
        object DemoMode : ModelStatus()
        data class Error(val message: String) : ModelStatus()
    }

    init {
        initializeClassifier()
    }

    /**
     * Улучшенная инициализация классификатора
     */
    private fun initializeClassifier() {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _modelStatus.value = ModelStatus.NotLoaded
                
                Log.d(TAG, "Проверка наличия модели")
                
                if (!ModelDownloader.isModelAvailable(getApplication())) {
                    Log.i(TAG, "Модель не найдена, начинаем загрузку")
                    _modelStatus.value = ModelStatus.Downloading
                    _classificationResult.value = "Загрузка модели машинного обучения...\nЭто может занять несколько минут."
                    
                    val success = withContext(Dispatchers.IO) {
                        ModelDownloader.downloadModel(getApplication()) { progress ->
                            _downloadProgress.postValue(progress)
                            _classificationResult.postValue(
                                "Загрузка модели: $progress%\n" +
                                "Пожалуйста, подождите..."
                            )
                        }
                    }
                    
                    if (!success) {
                        Log.w(TAG, "Не удалось загрузить модель, работаем в демо-режиме")
                        _modelStatus.value = ModelStatus.DemoMode
                        _classificationResult.value = 
                            "⚠️ Демо-режим\n\n" +
                            "Не удалось загрузить модель машинного обучения.\n" +
                            "Приложение работает в демонстрационном режиме.\n\n" +
                            "Выберите изображение для анализа."
                    } else {
                        Log.i(TAG, "Модель успешно загружена")
                        _classificationResult.value = "Модель загружена! Инициализация..."
                    }
                }

                // Инициализируем классификатор
                Log.d(TAG, "Инициализация классификатора")
                withContext(Dispatchers.IO) {
                    imageClassifier.initialize()
                }
                
                if (imageClassifier.isReady()) {
                    _modelStatus.value = ModelStatus.Ready
                    _classificationResult.value = 
                        "✅ Модель готова к работе!\n\n" +
                        "Выберите изображение продукта для распознавания.\n\n" +
                        "💡 Советы:\n" +
                        "• Фотографируйте продукт крупным планом\n" +
                        "• Обеспечьте хорошее освещение\n" +
                        "• Избегайте размытых фото"
                    Log.i(TAG, "Классификатор готов к работе")
                } else {
                    _modelStatus.value = ModelStatus.DemoMode
                    _classificationResult.value = 
                        "⚠️ Демо-режим\n\n" +
                        "Приложение работает в демонстрационном режиме.\n" +
                        "Результаты будут приблизительными.\n\n" +
                        "Выберите изображение для анализа."
                    Log.w(TAG, "Работа в демо-режиме")
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "Ошибка инициализации: ${e.message}", e)
                _modelStatus.value = ModelStatus.Error(e.message ?: "Неизвестная ошибка")
                _classificationResult.value = 
                    "⚠️ Демо-режим\n\n" +
                    "Приложение работает в демонстрационном режиме.\n\n" +
                    "Выберите изображение для анализа."
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Улучшенная классификация изображения
     */
    fun classifyImage(bitmap: Bitmap) {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null
                _classificationResult.value = "Анализ изображения...\nПожалуйста, подождите."

                Log.d(TAG, "Начало классификации изображения ${bitmap.width}x${bitmap.height}")

                // Выполнение классификации в фоновом потоке
                val startTime = System.currentTimeMillis()
                val result = imageClassifier.classifyImage(bitmap)
                val processingTime = System.currentTimeMillis() - startTime

                Log.d(TAG, "Классификация завершена за ${processingTime}ms")

                // Форматирование результата
                val formattedResult = formatResult(result, processingTime)
                _classificationResult.value = formattedResult

            } catch (e: Exception) {
                Log.e(TAG, "Ошибка классификации: ${e.message}", e)
                _error.value = "Ошибка анализа: ${e.message}"
                _classificationResult.value = 
                    "❌ Ошибка анализа\n\n" +
                    "Не удалось обработать изображение.\n" +
                    "Попробуйте другое фото."
            } finally {
                _isLoading.value = false
            }
        }
    }

    /**
     * Минималистичное форматирование - только название продукта
     */
    private fun formatResult(results: List<Pair<String, Float>>, processingTime: Long): String {
        if (results.isEmpty()) {
            return "Продукт не определен"
        }

        // Берем только продукты с уверенностью > 60%
        val confident = results.filter { it.second >= 0.6f }
        
        if (confident.isEmpty()) {
            // Если нет уверенных результатов, берем топ-1
            val topResult = results.first()
            val translated = translateLabel(topResult.first)
            return if (translated.isEmpty()) "Продукт не определен" else translated
        }
        
        // Переводим и фильтруем пустые результаты (общие категории)
        val translatedResults = confident
            .map { translateLabel(it.first) }
            .filter { it.isNotEmpty() }
            .distinct()
        
        if (translatedResults.isEmpty()) {
            return "Продукт не определен"
        }
        
        // Если один продукт - просто название
        if (translatedResults.size == 1) {
            return translatedResults.first()
        }
        
        // Если несколько продуктов - список через запятую
        return translatedResults.take(3).joinToString(", ")
    }

    /**
     * Визуальный индикатор уверенности
     */
    private fun getConfidenceBar(confidence: Int): String {
        val filled = confidence / 20
        val empty = 5 - filled
        val bar = "█".repeat(filled) + "░".repeat(empty)
        
        val level = when {
            confidence >= 80 -> "Очень высокая"
            confidence >= 60 -> "Высокая"
            confidence >= 40 -> "Средняя"
            confidence >= 20 -> "Низкая"
            else -> "Очень низкая"
        }
        
        return "$bar $level"
    }

    /**
     * Перевод меток на русский язык
     */
    private fun translateLabel(label: String): String {
        return FoodTranslations.translate(label)
    }

    /**
     * Повторная попытка загрузки модели
     */
    fun retryModelDownload() {
        initializeClassifier()
    }

    /**
     * Очистка ресурсов
     */
    fun cleanup() {
        imageClassifier.close()
        com.example.diplom.ml.ClassificationCache.clear()
        Log.d(TAG, "ViewModel очищен")
    }

    override fun onCleared() {
        super.onCleared()
        cleanup()
    }
}

/**
 * Расширение для капитализации строки
 */
private fun String.capitalize(): String {
    return this.replaceFirstChar { 
        if (it.isLowerCase()) it.titlecase(Locale.getDefault()) 
        else it.toString() 
    }
}
