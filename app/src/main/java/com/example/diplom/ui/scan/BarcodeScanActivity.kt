package com.example.diplom.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.diplom.data.local.AppDatabase
import com.example.diplom.data.local.entity.FridgeItemEntity
import com.example.diplom.data.local.entity.IngredientCategory
import com.example.diplom.data.repository.FridgeRepository
import com.example.diplom.databinding.ActivityBarcodeScanBinding
import com.google.android.material.snackbar.Snackbar
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Activity для сканирования штрихкодов и добавления продуктов в холодильник
 */
class BarcodeScanActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityBarcodeScanBinding
    private lateinit var cameraExecutor: ExecutorService
    private lateinit var fridgeRepository: FridgeRepository
    
    private var isProcessing = false
    
    companion object {
        private const val TAG = "BarcodeScanActivity"
        private const val OPEN_FOOD_FACTS_API = "https://world.openfoodfacts.org/api/v0/product/"
    }
    
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            startCamera()
        } else {
            Snackbar.make(binding.root, "Требуется разрешение на камеру", Snackbar.LENGTH_LONG).show()
            finish()
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBarcodeScanBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // Инициализируем репозиторий
        val database = AppDatabase.getDatabase(this)
        fridgeRepository = FridgeRepository(database.fridgeDao())
        
        cameraExecutor = Executors.newSingleThreadExecutor()
        
        setupUI()
        checkCameraPermission()
    }
    
    private fun setupUI() {
        binding.btnClose.setOnClickListener {
            finish()
        }
    }
    
    private fun checkCameraPermission() {
        when {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED -> {
                startCamera()
            }
            else -> {
                requestPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }
    
    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            
            val preview = Preview.Builder()
                .build()
                .also {
                    it.setSurfaceProvider(binding.previewView.surfaceProvider)
                }
            
            val imageAnalyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also {
                    it.setAnalyzer(cameraExecutor, BarcodeAnalyzer())
                }
            
            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            
            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this,
                    cameraSelector,
                    preview,
                    imageAnalyzer
                )
            } catch (e: Exception) {
                Log.e(TAG, "Ошибка запуска камеры", e)
            }
            
        }, ContextCompat.getMainExecutor(this))
    }
    
    private inner class BarcodeAnalyzer : ImageAnalysis.Analyzer {
        private val scanner = BarcodeScanning.getClient()
        
        @androidx.camera.core.ExperimentalGetImage
        override fun analyze(imageProxy: ImageProxy) {
            val mediaImage = imageProxy.image
            if (mediaImage != null && !isProcessing) {
                val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                
                scanner.process(image)
                    .addOnSuccessListener { barcodes ->
                        for (barcode in barcodes) {
                            barcode.rawValue?.let { code ->
                                isProcessing = true
                                processBarcode(code)
                            }
                        }
                    }
                    .addOnCompleteListener {
                        imageProxy.close()
                    }
            } else {
                imageProxy.close()
            }
        }
    }
    
    private fun processBarcode(barcode: String) {
        Log.d(TAG, "Штрихкод найден: $barcode")
        
        runOnUiThread {
            binding.progressBar.visibility = View.VISIBLE
            binding.tvStatus.text = "Поиск продукта..."
        }
        
        lifecycleScope.launch {
            try {
                val product = fetchProductInfo(barcode)
                
                if (product != null) {
                    addProductToFridge(product)
                    runOnUiThread {
                        binding.progressBar.visibility = View.GONE
                        binding.tvStatus.text = "Продукт добавлен: ${product.name}"
                        Snackbar.make(binding.root, "✓ ${product.name} добавлен в холодильник", Snackbar.LENGTH_LONG).show()
                    }
                    
                    // Задержка перед следующим сканированием
                    kotlinx.coroutines.delay(2000)
                    isProcessing = false
                    runOnUiThread {
                        binding.tvStatus.text = "Наведите камеру на штрихкод"
                    }
                } else {
                    runOnUiThread {
                        binding.progressBar.visibility = View.GONE
                        binding.tvStatus.text = "Продукт не найден в базе"
                        Snackbar.make(binding.root, "Продукт не найден", Snackbar.LENGTH_SHORT).show()
                    }
                    kotlinx.coroutines.delay(2000)
                    isProcessing = false
                    runOnUiThread {
                        binding.tvStatus.text = "Наведите камеру на штрихкод"
                    }
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "Ошибка обработки штрихкода", e)
                runOnUiThread {
                    binding.progressBar.visibility = View.GONE
                    binding.tvStatus.text = "Ошибка: ${e.message}"
                }
                kotlinx.coroutines.delay(2000)
                isProcessing = false
                runOnUiThread {
                    binding.tvStatus.text = "Наведите камеру на штрихкод"
                }
            }
        }
    }
    
    private suspend fun fetchProductInfo(barcode: String): ProductInfo? = withContext(Dispatchers.IO) {
        try {
            val url = URL("$OPEN_FOOD_FACTS_API$barcode.json")
            val response = url.readText()
            val json = JSONObject(response)
            
            if (json.getInt("status") == 1) {
                val product = json.getJSONObject("product")
                
                ProductInfo(
                    name = product.optString("product_name", "Неизвестный продукт"),
                    category = product.optString("categories", ""),
                    calories = product.optJSONObject("nutriments")?.optDouble("energy-kcal_100g", 0.0)?.toFloat() ?: 0f,
                    protein = product.optJSONObject("nutriments")?.optDouble("proteins_100g", 0.0)?.toFloat() ?: 0f,
                    carbs = product.optJSONObject("nutriments")?.optDouble("carbohydrates_100g", 0.0)?.toFloat() ?: 0f,
                    fat = product.optJSONObject("nutriments")?.optDouble("fat_100g", 0.0)?.toFloat() ?: 0f
                )
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Ошибка запроса к Open Food Facts", e)
            null
        }
    }
    
    private suspend fun addProductToFridge(product: ProductInfo) {
        val item = FridgeItemEntity(
            name = product.name,
            category = determineCategoryFromOpenFoodFacts(product.category),
            quantity = 1f,
            unit = "шт",
            calories = product.calories,
            protein = product.protein,
            carbs = product.carbs,
            fat = product.fat
        )
        
        fridgeRepository.addItem(item)
    }
    
    private fun determineCategoryFromOpenFoodFacts(category: String): String {
        return when {
            category.contains("dairy", ignoreCase = true) ||
            category.contains("milk", ignoreCase = true) ||
            category.contains("cheese", ignoreCase = true) ||
            category.contains("yogurt", ignoreCase = true) -> IngredientCategory.DAIRY.displayName
            
            category.contains("meat", ignoreCase = true) ||
            category.contains("fish", ignoreCase = true) ||
            category.contains("seafood", ignoreCase = true) -> IngredientCategory.MEAT.displayName
            
            category.contains("vegetable", ignoreCase = true) ||
            category.contains("fruit", ignoreCase = true) -> IngredientCategory.VEGETABLES.displayName
            
            category.contains("grain", ignoreCase = true) ||
            category.contains("cereal", ignoreCase = true) ||
            category.contains("pasta", ignoreCase = true) -> IngredientCategory.GRAINS.displayName
            
            else -> IngredientCategory.OTHER.displayName
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }
    
    data class ProductInfo(
        val name: String,
        val category: String,
        val calories: Float,
        val protein: Float,
        val carbs: Float,
        val fat: Float
    )
}
