package com.example.diplom.ui.scan

import android.Manifest
import android.util.Log
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.diplom.data.local.AppDatabase
import com.example.diplom.data.local.entity.FridgeItemEntity
import com.example.diplom.data.local.entity.IngredientCategory
import com.example.diplom.data.repository.FridgeRepository
import com.example.diplom.databinding.DialogAddToFridgeBinding
import com.example.diplom.databinding.FragmentScanBinding
import com.example.diplom.ml.DetectionModel
import com.example.diplom.ml.DetectionResult
import com.example.diplom.ml.FruitsDetector
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class ScanFragment : Fragment() {
    
    private var _binding: FragmentScanBinding? = null
    private val binding get() = _binding!!
    
    private var selectedModel = DetectionModel.YOLOV8N
    private var detector: FruitsDetector? = null
    private var currentImageUri: Uri? = null
    private var currentResults: List<DetectionResult> = emptyList()
    private var isInitialized = false // Флаг для предотвращения повторной инициализации
    private var detectedProductAdapter: DetectedProductAdapter? = null
    
    private lateinit var fridgeRepository: FridgeRepository
    
    private val requestCameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            takePhoto()
        } else {
            Snackbar.make(binding.root, "Требуется разрешение на камеру", Snackbar.LENGTH_SHORT).show()
        }
    }
    
    private val takePictureLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && currentImageUri != null) {
            processImage(currentImageUri!!)
        }
    }
    
    private val selectImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { processImage(it) }
    }
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentScanBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        // Инициализируем репозиторий
        val database = AppDatabase.getDatabase(requireContext())
        fridgeRepository = FridgeRepository(database.fridgeDao())
        
        setupModelSelection()
        setupButtons()
        
        // Инициализируем детектор только один раз
        if (!isInitialized) {
            initializeDetector()
            isInitialized = true
        }
    }
    
    private fun setupModelSelection() {
        // YOLOv8n выбрана по умолчанию
        updateModelSelection()
        
        binding.cardYolov8n.setOnClickListener {
            selectedModel = DetectionModel.YOLOV8N
            updateModelSelection()
            reinitializeDetector()
        }
        
        binding.cardYolov8s.setOnClickListener {
            selectedModel = DetectionModel.YOLOV8S
            updateModelSelection()
            reinitializeDetector()
        }
    }
    
    private fun updateModelSelection() {
        val context = requireContext()
        val accentColor = ContextCompat.getColor(context, com.example.diplom.R.color.primary_accent)
        val dividerColor = ContextCompat.getColor(context, com.example.diplom.R.color.divider)
        val textSecondaryColor = ContextCompat.getColor(context, com.example.diplom.R.color.text_secondary)
        val selectedBackgroundColor = ContextCompat.getColor(context, com.example.diplom.R.color.gray_50)
        val surfaceColor = ContextCompat.getColor(context, com.example.diplom.R.color.surface)
        
        // Обновляем карточку Быстрой модели
        val isFastSelected = selectedModel == DetectionModel.YOLOV8N
        binding.cardYolov8n.strokeWidth = if (isFastSelected) 2 else 1
        binding.cardYolov8n.strokeColor = if (isFastSelected) accentColor else dividerColor
        binding.cardYolov8n.setCardBackgroundColor(if (isFastSelected) selectedBackgroundColor else surfaceColor)
        binding.radioYolov8n.isChecked = isFastSelected
        
        // Обновляем карточку Точной модели
        val isAccurateSelected = selectedModel == DetectionModel.YOLOV8S
        binding.cardYolov8s.strokeWidth = if (isAccurateSelected) 2 else 1
        binding.cardYolov8s.strokeColor = if (isAccurateSelected) accentColor else dividerColor
        binding.cardYolov8s.setCardBackgroundColor(if (isAccurateSelected) selectedBackgroundColor else surfaceColor)
        binding.radioYolov8s.isChecked = isAccurateSelected
    }
    
    private fun setupButtons() {
        // Главное действие: Камера
        binding.cardCameraAction.setOnClickListener {
            checkCameraPermission()
        }
        
        // Вторичное действие: Галерея
        binding.cardGalleryAction.setOnClickListener {
            selectImageLauncher.launch("image/*")
        }
        
        // Вторичное действие: Штрихкод
        binding.cardBarcodeAction.setOnClickListener {
            val intent = android.content.Intent(requireContext(), BarcodeScanActivity::class.java)
            startActivity(intent)
        }
        
        // Кнопка добавления в холодильник
        binding.btnAddToFridge.setOnClickListener {
            detectedProductAdapter?.let { adapter ->
                val selectedProducts = adapter.getSelectedProducts()
                if (selectedProducts.isNotEmpty()) {
                    addSelectedToFridge(selectedProducts)
                } else {
                    Snackbar.make(binding.root, "Выберите хотя бы один продукт", Snackbar.LENGTH_SHORT).show()
                }
            }
        }
    }
    
    private fun initializeDetector() {
        // Убираем индикатор загрузки
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                detector = FruitsDetector(requireContext(), selectedModel)
                detector?.initialize()
            }
        }
    }
    
    private fun reinitializeDetector() {
        detector?.close()
        isInitialized = false
        initializeDetector()
        isInitialized = true
        // Очищаем результаты и показываем empty state
        binding.cardImagePreview.visibility = View.GONE
        binding.cardResults.visibility = View.GONE
        binding.btnAddToFridge.visibility = View.GONE
        binding.cardEmptyState.visibility = View.VISIBLE
        binding.overlayView.clear()
    }
    
    private fun checkCameraPermission() {
        when {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED -> {
                takePhoto()
            }
            else -> {
                requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }
    
    private fun takePhoto() {
        val photoFile = File(requireContext().cacheDir, "scan_${System.currentTimeMillis()}.jpg")
        currentImageUri = FileProvider.getUriForFile(
            requireContext(),
            "${requireContext().packageName}.fileprovider",
            photoFile
        )
        takePictureLauncher.launch(currentImageUri)
    }
    
    private fun processImage(uri: Uri) {
        // Скрываем empty state и показываем превью
        binding.cardEmptyState.visibility = View.GONE
        binding.cardImagePreview.visibility = View.VISIBLE
        binding.cardResults.visibility = View.GONE
        binding.btnAddToFridge.visibility = View.GONE
        binding.overlayView.clear()
        
        lifecycleScope.launch {
            try {
                val bitmap = withContext(Dispatchers.IO) {
                    requireContext().contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
                
                if (bitmap == null) {
                    showError("Не удалось загрузить изображение")
                    return@launch
                }
                
                // Показываем превью
                binding.ivPreview.setImageBitmap(bitmap)
                
                // Распознаём
                val results = withContext(Dispatchers.IO) {
                    detector?.detect(bitmap) ?: emptyList()
                }
                
                // Сохраняем результаты
                currentResults = results
                
                // Отображаем bounding boxes
                binding.overlayView.setDetections(
                    results,
                    bitmap.width.toFloat(),
                    bitmap.height.toFloat()
                )
                
                displayResults(results)
                
                // Показываем кнопку добавления, если есть результаты
                if (results.isNotEmpty()) {
                    binding.btnAddToFridge.visibility = View.VISIBLE
                }
                
            } catch (e: Exception) {
                showError("Ошибка обработки: ${e.message}")
            }
        }
    }
    
    private fun displayResults(results: List<DetectionResult>) {
        if (results.isEmpty()) {
            binding.cardResults.visibility = View.VISIBLE
            binding.rvDetectedProducts.visibility = View.GONE
            return
        }
        
        binding.cardResults.visibility = View.VISIBLE
        
        // Группируем продукты по названию
        val groupedProducts = results
            .groupBy { it.displayName }
            .map { (name, detections) ->
                GroupedProduct(
                    name = name,
                    count = detections.size,
                    maxConfidence = detections.maxOf { it.confidence },
                    emoji = getEmojiForProduct(name),
                    isSelected = true
                )
            }
            .sortedByDescending { it.maxConfidence }
        
        // Настраиваем RecyclerView
        detectedProductAdapter = DetectedProductAdapter(groupedProducts)
        binding.rvDetectedProducts.apply {
            layoutManager = androidx.recyclerview.widget.LinearLayoutManager(requireContext())
            adapter = detectedProductAdapter
            visibility = View.VISIBLE
        }
    }
    
    private fun getEmojiForProduct(productName: String): String {
        val lowerName = productName.lowercase()
        return when {
            // Фрукты
            lowerName.contains("apple") || lowerName.contains("яблок") -> "🍎"
            lowerName.contains("banana") || lowerName.contains("банан") -> "🍌"
            lowerName.contains("orange") || lowerName.contains("апельсин") -> "🍊"
            lowerName.contains("lemon") || lowerName.contains("лимон") -> "🍋"
            lowerName.contains("lime") || lowerName.contains("лайм") -> "🍋"
            lowerName.contains("pear") || lowerName.contains("груш") -> "🍐"
            lowerName.contains("peach") || lowerName.contains("персик") -> "🍑"
            lowerName.contains("cherry") || lowerName.contains("вишн") || lowerName.contains("черешн") -> "🍒"
            lowerName.contains("strawberry") || lowerName.contains("клубник") || lowerName.contains("земляник") -> "🍓"
            lowerName.contains("grape") || lowerName.contains("виноград") -> "🍇"
            lowerName.contains("watermelon") || lowerName.contains("арбуз") -> "🍉"
            lowerName.contains("melon") || lowerName.contains("дын") -> "🍈"
            lowerName.contains("pineapple") || lowerName.contains("ананас") -> "🍍"
            lowerName.contains("kiwi") || lowerName.contains("киви") -> "🥝"
            lowerName.contains("avocado") || lowerName.contains("авокадо") -> "🥑"
            lowerName.contains("mango") || lowerName.contains("манго") -> "🥭"
            lowerName.contains("coconut") || lowerName.contains("кокос") -> "🥥"
            lowerName.contains("papaya") || lowerName.contains("папай") -> "🍈"
            lowerName.contains("apricot") || lowerName.contains("абрикос") -> "🍑"
            lowerName.contains("blueberry") || lowerName.contains("черник") || lowerName.contains("голубик") -> "🫐"
            lowerName.contains("blackberry") || lowerName.contains("ежевик") -> "🫐"
            lowerName.contains("raspberry") || lowerName.contains("малин") -> "🍇"
            lowerName.contains("fig") || lowerName.contains("инжир") -> "🍇"
            lowerName.contains("date") || lowerName.contains("финик") -> "🍇"
            lowerName.contains("prune") || lowerName.contains("чернослив") -> "🍇"
            lowerName.contains("persimmon") || lowerName.contains("хурм") -> "🍊"
            lowerName.contains("mandarin") || lowerName.contains("мандарин") -> "🍊"
            lowerName.contains("clementine") || lowerName.contains("клементин") -> "🍊"
            
            // Овощи
            lowerName.contains("tomato") || lowerName.contains("помидор") -> "🍅"
            lowerName.contains("carrot") || lowerName.contains("морков") -> "🥕"
            lowerName.contains("potato") || lowerName.contains("картофел") || lowerName.contains("картошк") -> "🥔"
            lowerName.contains("cucumber") || lowerName.contains("огурец") -> "🥒"
            lowerName.contains("pepper") || lowerName.contains("перец") || lowerName.contains("capsicum") -> "🫑"
            lowerName.contains("garlic") || lowerName.contains("чеснок") -> "🧄"
            lowerName.contains("onion") || lowerName.contains("лук") -> "🧅"
            lowerName.contains("eggplant") || lowerName.contains("баклажан") || lowerName.contains("aubergine") -> "🍆"
            lowerName.contains("broccoli") || lowerName.contains("брокколи") -> "🥦"
            lowerName.contains("corn") || lowerName.contains("кукуруз") || lowerName.contains("маис") -> "🌽"
            lowerName.contains("lettuce") || lowerName.contains("салат") -> "🥬"
            lowerName.contains("cabbage") || lowerName.contains("капуст") -> "🥬"
            lowerName.contains("cauliflower") || lowerName.contains("цветн") -> "🥦"
            lowerName.contains("celery") || lowerName.contains("сельдерей") -> "🥬"
            lowerName.contains("asparagus") || lowerName.contains("спарж") -> "🥬"
            lowerName.contains("bean") || lowerName.contains("фасол") -> "🫘"
            lowerName.contains("pea") || lowerName.contains("горох") || lowerName.contains("горош") -> "🫛"
            lowerName.contains("mushroom") || lowerName.contains("гриб") -> "🍄"
            lowerName.contains("pumpkin") || lowerName.contains("тыкв") -> "🎃"
            lowerName.contains("zucchini") || lowerName.contains("кабачок") || lowerName.contains("цуккини") -> "🥒"
            lowerName.contains("radish") || lowerName.contains("редис") || lowerName.contains("редьк") -> "🥕"
            lowerName.contains("turnip") || lowerName.contains("репа") -> "🥕"
            lowerName.contains("sweet potato") || lowerName.contains("батат") -> "🍠"
            lowerName.contains("ginger") || lowerName.contains("имбир") -> "🫚"
            lowerName.contains("chili") || lowerName.contains("чили") || lowerName.contains("перчик") -> "🌶️"
            lowerName.contains("brussels") || lowerName.contains("брюссель") -> "🥬"
            lowerName.contains("artichoke") || lowerName.contains("артишок") -> "🥬"
            lowerName.contains("chickpea") || lowerName.contains("нут") -> "🫘"
            lowerName.contains("tofu") || lowerName.contains("тофу") -> "🧈"
            lowerName.contains("pickle") || lowerName.contains("огурчик") || lowerName.contains("соленый") -> "🥒"
            lowerName.contains("gourd") || lowerName.contains("тыкв") -> "🎃"
            
            // Орехи
            lowerName.contains("almond") || lowerName.contains("миндал") -> "🥜"
            
            // По умолчанию
            else -> "🥬"
        }
    }
    
    private fun showAddToFridgeDialog() {
        if (currentResults.isEmpty()) return
        
        val dialogBinding = DialogAddToFridgeBinding.inflate(layoutInflater)
        val adapter = ProductSelectionAdapter(currentResults)
        dialogBinding.rvProducts.adapter = adapter
        
        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogBinding.root)
            .create()
        
        dialogBinding.btnCancel.setOnClickListener {
            dialog.dismiss()
        }
        
        dialogBinding.btnAdd.setOnClickListener {
            val selectedProducts = adapter.getSelectedProducts()
            if (selectedProducts.isEmpty()) {
                Snackbar.make(binding.root, "Выберите хотя бы один продукт", Snackbar.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            addToFridge(selectedProducts)
            dialog.dismiss()
        }
        
        dialog.show()
    }
    
    private fun addToFridgeAutomatically(products: List<DetectionResult>) {
        lifecycleScope.launch {
            try {
                // Группируем одинаковые продукты и считаем количество
                val groupedProducts = products.groupBy { it.displayName }
                
                // Для каждого уникального продукта проверяем, есть ли он уже в холодильнике
                withContext(Dispatchers.IO) {
                    val db = AppDatabase.getDatabase(requireContext())
                    
                    groupedProducts.forEach { (productName, detections) ->
                        val count = detections.size
                        
                        // Проверяем, есть ли уже такой продукт
                        val existingItems = db.fridgeDao().getAllItems()
                        var existingItem: FridgeItemEntity? = null
                        
                        existingItems.collect { items ->
                            existingItem = items.firstOrNull { it.name == productName }
                        }
                        
                        if (existingItem != null) {
                            // Увеличиваем количество существующего продукта
                            val updated = existingItem!!.copy(
                                quantity = existingItem!!.quantity + count
                            )
                            db.fridgeDao().updateItem(updated)
                        } else {
                            // Добавляем новый продукт
                            val newItem = FridgeItemEntity(
                                name = productName,
                                category = determineCategoryFromLabel(detections.first().label),
                                quantity = count.toFloat(),
                                unit = "шт"
                            )
                            db.fridgeDao().insertItem(newItem)
                        }
                    }
                    
                    // Инвалидируем глобальный кеш после добавления
                    com.example.diplom.ui.fridge.FridgeSharedViewModel.invalidateCache()
                }
                
                withContext(Dispatchers.Main) {
                    Snackbar.make(
                        binding.root,
                        "✓ Добавлено ${groupedProducts.size} ${getProductWord(groupedProducts.size)} в холодильник",
                        Snackbar.LENGTH_LONG
                    ).setAction("Открыть") {
                        val intent = android.content.Intent(requireContext(), com.example.diplom.ui.fridge.FridgeActivity::class.java)
                        startActivity(intent)
                    }.show()
                    
                    // Скрываем кнопку после добавления
                    binding.btnAddToFridge.visibility = View.GONE
                }
                
            } catch (e: Exception) {
                showError("Ошибка добавления: ${e.message}")
            }
        }
    }
    
    private fun addSelectedToFridge(selectedProducts: List<GroupedProduct>) {
        Log.d("ScanFragment", "=== Добавление ${selectedProducts.size} продуктов ===")
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val db = AppDatabase.getDatabase(requireContext())
                    val dao = db.fridgeDao()
                    
                    // Проверяем что в БД перед добавлением
                    val beforeCount = dao.getAllItemsOnce().size
                    Log.d("ScanFragment", "Продуктов в БД до добавления: $beforeCount")
                    
                    selectedProducts.forEach { product ->
                        Log.d("ScanFragment", "Добавляю: ${product.name} x${product.count}")
                        // Получаем текущий список продуктов
                        val currentItems = dao.getAllItems().first()
                        val existingItem = currentItems.firstOrNull { it.name == product.name }
                        
                        if (existingItem != null) {
                            // Увеличиваем количество существующего продукта
                            val updated = existingItem.copy(
                                quantity = existingItem.quantity + product.count
                            )
                            dao.updateItem(updated)
                        } else {
                            // Добавляем новый продукт
                            val newItem = FridgeItemEntity(
                                name = product.name,
                                category = determineCategoryFromLabel(product.name),
                                quantity = product.count.toFloat(),
                                unit = "шт"
                            )
                            dao.insertItem(newItem)
                        }
                    }
                    
                    // Проверяем что в БД после добавления
                    val afterCount = dao.getAllItemsOnce().size
                    val afterItems = dao.getAllItemsOnce().map { it.name }
                    Log.d("ScanFragment", "Продуктов в БД после добавления: $afterCount")
                    Log.d("ScanFragment", "Список: $afterItems")
                    
                    // Инвалидируем кэш FridgeSharedViewModel чтобы другие экраны увидели изменения
                    com.example.diplom.ui.fridge.FridgeSharedViewModel.invalidateCache()
                    Log.d("ScanFragment", "Кэш инвалидирован после добавления")
                }
                
                // Открываем холодильник
                withContext(Dispatchers.Main) {
                    if (isAdded && context != null) {
                        val intent = android.content.Intent(requireContext(), com.example.diplom.ui.fridge.FridgeActivity::class.java)
                        startActivity(intent)
                    }
                }
                
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    if (isAdded && context != null) {
                        Snackbar.make(
                            binding.root,
                            "Ошибка добавления: ${e.message}",
                            Snackbar.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }
    
    private fun addToFridgeAndOpen(products: List<DetectionResult>) {
        lifecycleScope.launch {
            try {
                // Группируем одинаковые продукты и считаем количество
                val groupedProducts = products.groupBy { it.displayName }
                
                // Для каждого уникального продукта проверяем, есть ли он уже в холодильнике
                withContext(Dispatchers.IO) {
                    val db = AppDatabase.getDatabase(requireContext())
                    val dao = db.fridgeDao()
                    
                    groupedProducts.forEach { (productName, detections) ->
                        val count = detections.size
                        
                        // Получаем текущий список продуктов (берём первое значение из Flow)
                        val currentItems = dao.getAllItems().first()
                        val existingItem = currentItems.firstOrNull { it.name == productName }
                        
                        if (existingItem != null) {
                            // Увеличиваем количество существующего продукта
                            val updated = existingItem.copy(
                                quantity = existingItem.quantity + count
                            )
                            dao.updateItem(updated)
                        } else {
                            // Добавляем новый продукт
                            val newItem = FridgeItemEntity(
                                name = productName,
                                category = determineCategoryFromLabel(detections.first().label),
                                quantity = count.toFloat(),
                                unit = "шт"
                            )
                            dao.insertItem(newItem)
                        }
                    }
                    
                    // Проверяем что в БД после добавления
                    val afterCount = dao.getAllItemsOnce().size
                    val afterItems = dao.getAllItemsOnce().map { it.name }
                    Log.d("ScanFragment", "Продуктов в БД после добавления: $afterCount")
                    Log.d("ScanFragment", "Список: $afterItems")
                    
                    // Инвалидируем кэш FridgeSharedViewModel чтобы другие экраны увидели изменения
                    com.example.diplom.ui.fridge.FridgeSharedViewModel.invalidateCache()
                    Log.d("ScanFragment", "Кэш инвалидирован после добавления")
                }
                
                // Сразу открываем холодильник
                withContext(Dispatchers.Main) {
                    if (isAdded && context != null) {
                        val intent = android.content.Intent(requireContext(), com.example.diplom.ui.fridge.FridgeActivity::class.java)
                        startActivity(intent)
                    }
                }
                
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    if (isAdded && context != null) {
                        android.widget.Toast.makeText(
                            requireContext(),
                            "Ошибка добавления: ${e.message}",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }
    
    private fun addToFridge(products: List<DetectionResult>) {
        lifecycleScope.launch {
            try {
                val items = products.map { product ->
                    FridgeItemEntity(
                        name = product.displayName,
                        category = determineCategoryFromLabel(product.label),
                        quantity = 1f,
                        unit = "шт"
                    )
                }
                
                fridgeRepository.addItems(items)
                
                Snackbar.make(
                    binding.root,
                    "Добавлено ${items.size} ${getProductWord(items.size)} в холодильник",
                    Snackbar.LENGTH_LONG
                ).show()
                
            } catch (e: Exception) {
                showError("Ошибка добавления: ${e.message}")
            }
        }
    }
    
    private fun determineCategoryFromLabel(label: String): String {
        // Простая логика определения категории по названию
        return when {
            label.contains("tomato", ignoreCase = true) ||
            label.contains("apple", ignoreCase = true) ||
            label.contains("banana", ignoreCase = true) ||
            label.contains("orange", ignoreCase = true) ||
            label.contains("carrot", ignoreCase = true) ||
            label.contains("potato", ignoreCase = true) -> IngredientCategory.VEGETABLES.displayName
            
            else -> IngredientCategory.OTHER.displayName
        }
    }
    
    private fun getProductWord(count: Int): String {
        return when {
            count % 10 == 1 && count % 100 != 11 -> "продукт"
            count % 10 in 2..4 && count % 100 !in 12..14 -> "продукта"
            else -> "продуктов"
        }
    }
    
    private fun showLoading(show: Boolean) {
        // Убираем изменение состояния кнопок при загрузке
        // Кнопки остаются активными всегда
    }
    
    private fun showError(message: String) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        detector?.close()
        _binding = null
    }
}
