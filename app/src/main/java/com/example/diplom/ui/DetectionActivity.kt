package com.example.diplom.ui

import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.diplom.R
import com.example.diplom.ml.DetectionModel
import com.example.diplom.ml.FruitsDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Activity для отображения результатов детекции с bounding boxes
 */
class DetectionActivity : AppCompatActivity() {
    
    private lateinit var imageView: ImageView
    private lateinit var overlayView: DetectionOverlayView
    private lateinit var tvResult: TextView
    private lateinit var tvModelInfo: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var btnBack: Button
    private lateinit var btnChangeModel: Button
    
    private var detector: FruitsDetector? = null
    private var imageBitmap: Bitmap? = null
    private lateinit var prefs: SharedPreferences
    
    companion object {
        private const val TAG = "DetectionActivity"
        private const val PREF_MODEL_TYPE = "detection_model_type"
        const val EXTRA_IMAGE_URI = "image_uri"
        @Deprecated("Use EXTRA_IMAGE_URI instead")
        const val EXTRA_IMAGE_BITMAP = "image_bitmap"
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detection)
        
        prefs = getSharedPreferences("detection_prefs", Context.MODE_PRIVATE)
        
        // Инициализация views
        imageView = findViewById(R.id.ivDetectionImage)
        overlayView = findViewById(R.id.overlayView)
        tvResult = findViewById(R.id.tvDetectionResult)
        tvModelInfo = findViewById(R.id.tvModelInfo)
        progressBar = findViewById(R.id.progressBar)
        btnBack = findViewById(R.id.btnBack)
        btnChangeModel = findViewById(R.id.btnChangeModel)
        
        btnBack.setOnClickListener {
            finish()
        }
        
        btnChangeModel.setOnClickListener {
            showModelSelectionDialog()
        }
        
        updateModelInfo()
        
        // Получаем изображение из URI
        val imageUriString = intent.getStringExtra(EXTRA_IMAGE_URI)
        if (imageUriString != null) {
            try {
                val imageUri = Uri.parse(imageUriString)
                imageBitmap = MediaStore.Images.Media.getBitmap(contentResolver, imageUri)
                // Корректируем ориентацию
                imageBitmap = com.example.diplom.utils.ExifUtils.autoCorrectOrientation(
                    this, imageUri, imageBitmap!!
                )
            } catch (e: Exception) {
                Log.e(TAG, "Ошибка загрузки изображения из URI", e)
                Toast.makeText(this, "Ошибка загрузки изображения", Toast.LENGTH_SHORT).show()
                finish()
                return
            }
        }
        
        if (imageBitmap == null) {
            Toast.makeText(this, "Ошибка: изображение не передано", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        
        // Отображаем изображение
        imageView.setImageBitmap(imageBitmap)
        
        // Инициализируем детектор и запускаем детекцию
        initializeAndDetect()
    }
    
    private fun initializeAndDetect() {
        lifecycleScope.launch {
            try {
                showLoading(true)
                tvResult.text = "Инициализация модели..."
                
                // Инициализация в фоновом потоке
                val modelType = getSelectedModel()
                val initialized = withContext(Dispatchers.IO) {
                    detector = FruitsDetector(this@DetectionActivity, modelType)
                    detector?.initialize() ?: false
                }
                
                if (!initialized) {
                    showError("Ошибка инициализации модели")
                    return@launch
                }
                
                tvResult.text = "Поиск объектов..."
                
                // Детекция в фоновом потоке
                val detections = withContext(Dispatchers.IO) {
                    imageBitmap?.let { detector?.detect(it) } ?: emptyList()
                }
                
                showLoading(false)
                
                if (detections.isEmpty()) {
                    tvResult.text = "Объекты не найдены\n\nПопробуйте:\n• Лучшее освещение\n• Более чёткое фото\n• Приблизить объекты"
                    overlayView.clear()
                } else {
                    // Отображаем боксы
                    imageBitmap?.let { bitmap ->
                        overlayView.setDetections(
                            detections,
                            bitmap.width.toFloat(),
                            bitmap.height.toFloat()
                        )
                    }
                    
                    // Формируем текст результата
                    val resultText = buildResultText(detections)
                    tvResult.text = resultText
                    
                    Log.d(TAG, "Детекция завершена: ${detections.size} объектов")
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "Ошибка детекции", e)
                showError("Ошибка: ${e.message}")
            }
        }
    }
    
    private fun buildResultText(detections: List<com.example.diplom.ml.DetectionResult>): String {
        val sb = StringBuilder()
        sb.append("Найдено объектов: ${detections.size}\n\n")
        
        // Группируем по классам
        val grouped = detections.groupBy { it.displayName }
        
        grouped.forEach { (name, items) ->
            val avgConfidence = items.map { it.confidence }.average()
            sb.append("• $name")
            if (items.size > 1) {
                sb.append(" (${items.size} шт.)")
            }
            sb.append(" — ${(avgConfidence * 100).toInt()}%\n")
        }
        
        return sb.toString()
    }
    
    private fun showLoading(isLoading: Boolean) {
        progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
    }
    
    private fun showError(message: String) {
        showLoading(false)
        tvResult.text = message
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        detector?.close()
        detector = null
    }
    
    private fun getSelectedModel(): DetectionModel {
        val modelName = prefs.getString(PREF_MODEL_TYPE, DetectionModel.YOLOV8N.name)
        return try {
            DetectionModel.valueOf(modelName ?: DetectionModel.YOLOV8N.name)
        } catch (e: Exception) {
            DetectionModel.YOLOV8N
        }
    }
    
    private fun updateModelInfo() {
        val model = getSelectedModel()
        tvModelInfo.text = "Модель: ${model.displayName}\n${model.description}"
    }
    
    private fun showModelSelectionDialog() {
        val models = DetectionModel.values()
        val modelNames = models.map { "${it.displayName}\n${it.description}" }.toTypedArray()
        val currentModel = getSelectedModel()
        val currentIndex = models.indexOf(currentModel)
        
        AlertDialog.Builder(this)
            .setTitle("Выбор модели детекции")
            .setSingleChoiceItems(modelNames, currentIndex) { dialog, which ->
                val selectedModel = models[which]
                prefs.edit().putString(PREF_MODEL_TYPE, selectedModel.name).apply()
                updateModelInfo()
                
                // Перезапускаем детекцию с новой моделью
                detector?.close()
                detector = null
                overlayView.clear()
                initializeAndDetect()
                
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
}
