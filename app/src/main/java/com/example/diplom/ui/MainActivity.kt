package com.example.diplom.ui

import android.Manifest
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import com.bumptech.glide.Glide
import com.example.diplom.databinding.ActivityMainBinding
import com.example.diplom.ml.ObjectDetector
import com.example.diplom.ml.DetectionModel

/**
 * Главная активность приложения для распознавания пищевых продуктов
 * Реализует функционал получения изображений с камеры и галереи
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var viewModel: MainViewModel
    private var selectedImageBitmap: Bitmap? = null
    private var selectedImageUri: Uri? = null
    private lateinit var prefs: SharedPreferences

    companion object {
        private const val PREF_MODEL_TYPE = "detection_model_type"
    }

    // Launcher для получения изображения с камеры
    private val takePictureLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        bitmap?.let {
            selectedImageBitmap = it
            displayImage(it)
        }
    }

    // Launcher для выбора изображения из галереи
    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            selectedImageUri = it  // Сохраняем URI
            try {
                val bitmap = MediaStore.Images.Media.getBitmap(contentResolver, it)
                // Корректируем ориентацию изображения
                val correctedBitmap = com.example.diplom.utils.ExifUtils.autoCorrectOrientation(
                    this, it, bitmap
                )
                selectedImageBitmap = correctedBitmap
                displayImage(correctedBitmap)
            } catch (e: Exception) {
                Toast.makeText(this, "Ошибка загрузки изображения", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Launcher для запроса разрешения на использование камеры
    private val requestCameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            openCamera()
        } else {
            Toast.makeText(this, "Необходимо разрешение на использование камеры", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Инициализация SharedPreferences
        prefs = getSharedPreferences("detection_prefs", Context.MODE_PRIVATE)

        // Инициализация ViewModel
        viewModel = ViewModelProvider(this)[MainViewModel::class.java]

        setupUI()
        observeViewModel()
        updateModelInfo()
    }

    /**
     * Настройка UI элементов и обработчиков событий
     */
    private fun setupUI() {
        // Кнопка "Сделать фото"
        binding.btnTakePhoto.setOnClickListener {
            checkCameraPermissionAndOpen()
        }

        // Кнопка "Выбрать из галереи"
        binding.btnPickImage.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        // Кнопка "Определить продукт" - запускаем детекцию
        binding.btnClassify.setOnClickListener {
            selectedImageUri?.let { uri ->
                // Запускаем DetectionActivity с URI вместо Bitmap
                val intent = Intent(this, DetectionActivity::class.java)
                intent.putExtra(DetectionActivity.EXTRA_IMAGE_URI, uri.toString())
                startActivity(intent)
            } ?: run {
                Toast.makeText(this, "Сначала выберите изображение", Toast.LENGTH_SHORT).show()
            }
        }
        
        // Кнопка выбора модели
        binding.btnSelectModel.setOnClickListener {
            showModelSelectionDialog()
        }
        
        // Нажатие на изображение для повторной классификации
        binding.ivSelectedImage.setOnClickListener {
            selectedImageBitmap?.let { bitmap ->
                viewModel.classifyImage(bitmap)
            }
        }
    }

    /**
     * Подписка на изменения в ViewModel
     */
    private fun observeViewModel() {
        // Наблюдение за результатом классификации
        viewModel.classificationResult.observe(this) { result ->
            binding.tvResult.text = result
        }

        // Наблюдение за состоянием загрузки
        viewModel.isLoading.observe(this) { isLoading ->
            binding.progressBar.visibility = if (isLoading) android.view.View.VISIBLE else android.view.View.GONE
            binding.btnClassify.isEnabled = !isLoading && selectedImageBitmap != null
        }

        // Наблюдение за ошибками
        viewModel.error.observe(this) { error ->
            error?.let {
                Toast.makeText(this, it, Toast.LENGTH_LONG).show()
            }
        }
    }

    /**
     * Проверка разрешения на использование камеры
     */
    private fun checkCameraPermissionAndOpen() {
        when {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED -> {
                openCamera()
            }
            else -> {
                requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    /**
     * Открытие камеры для съемки
     */
    private fun openCamera() {
        takePictureLauncher.launch(null)
    }

    /**
     * Отображение выбранного изображения
     */
    private fun displayImage(bitmap: Bitmap) {
        // Оптимизируем изображение перед отображением
        val optimizedBitmap = com.example.diplom.utils.ImageUtils.optimizeForProcessing(bitmap, 1024)
        
        Glide.with(this)
            .load(optimizedBitmap)
            .into(binding.ivSelectedImage)
        
        // Сохраняем оптимизированную версию
        selectedImageBitmap = optimizedBitmap
        
        // Скрываем плейсхолдер
        binding.layoutPlaceholder.visibility = android.view.View.GONE
        binding.ivSelectedImage.visibility = android.view.View.VISIBLE
        
        // Показываем карточку с результатом
        binding.cardResult.visibility = android.view.View.VISIBLE
        
        // Очистка предыдущего результата
        binding.tvResult.text = "Нажмите 'Распознать продукт' для анализа"
        
        // Включаем кнопку классификации
        binding.btnClassify.isEnabled = true
    }

    override fun onDestroy() {
        super.onDestroy()
        viewModel.cleanup()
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
        binding.tvSelectedModel.text = model.displayName
    }

    private fun showModelSelectionDialog() {
        val models = DetectionModel.values()
        val modelNames = models.map { it.displayName }.toTypedArray()
        val modelDescriptions = models.map { it.description }.toTypedArray()
        
        val currentModel = getSelectedModel()
        val currentIndex = models.indexOf(currentModel)
        
        // Создаём массив с названиями и описаниями
        val items = models.mapIndexed { index, model ->
            "${model.displayName}\n${model.description}"
        }.toTypedArray()
        
        AlertDialog.Builder(this)
            .setTitle("Выбор модели детекции")
            .setSingleChoiceItems(items, currentIndex) { dialog, which ->
                val selectedModel = models[which]
                prefs.edit().putString(PREF_MODEL_TYPE, selectedModel.name).apply()
                updateModelInfo()
                Toast.makeText(this, "Выбрана модель: ${selectedModel.displayName}", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
}
