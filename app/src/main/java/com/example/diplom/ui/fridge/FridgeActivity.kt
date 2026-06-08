package com.example.diplom.ui.fridge

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.diplom.R
import com.example.diplom.databinding.ActivityFridgeBinding
import com.example.diplom.data.local.entity.FridgeItemEntity
import com.example.diplom.ui.scan.ScanFragment
import com.example.diplom.ui.scan.BarcodeScanActivity

/**
 * Activity для управления холодильником
 */
class FridgeActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityFridgeBinding
    private lateinit var viewModel: FridgeViewModel
    private lateinit var sharedViewModel: FridgeSharedViewModel
    private lateinit var adapter: FridgeItemAdapter
    
    private var selectedCategory: String = "Все"
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFridgeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        viewModel = ViewModelProvider(this)[FridgeViewModel::class.java]
        sharedViewModel = ViewModelProvider(this)[FridgeSharedViewModel::class.java]
        
        setupUI()
        observeViewModel()
    }
    
    private fun setupUI() {
        // Toolbar back button
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Холодильник"
        
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
        
        // Adapter
        adapter = FridgeItemAdapter(
            onDelete = { item -> viewModel.deleteItem(item) },
            onEdit = { item -> editItem(item) },
            onQuantityChange = { item, newQuantity ->
                val updated = item.copy(quantity = newQuantity)
                viewModel.updateItem(updated)
            }
        )
        
        binding.rvFridgeItems.apply {
            layoutManager = LinearLayoutManager(this@FridgeActivity)
            adapter = this@FridgeActivity.adapter
        }
        
        // Добавляем свайп для удаления
        val itemTouchHelper = androidx.recyclerview.widget.ItemTouchHelper(
            object : androidx.recyclerview.widget.ItemTouchHelper.SimpleCallback(
                0,
                androidx.recyclerview.widget.ItemTouchHelper.LEFT or androidx.recyclerview.widget.ItemTouchHelper.RIGHT
            ) {
                override fun onMove(
                    recyclerView: androidx.recyclerview.widget.RecyclerView,
                    viewHolder: androidx.recyclerview.widget.RecyclerView.ViewHolder,
                    target: androidx.recyclerview.widget.RecyclerView.ViewHolder
                ): Boolean = false
                
                override fun onSwiped(viewHolder: androidx.recyclerview.widget.RecyclerView.ViewHolder, direction: Int) {
                    val position = viewHolder.adapterPosition
                    val item = adapter.currentList[position]
                    
                    // Удаляем элемент
                    viewModel.deleteItem(item)
                    
                    // Показываем Snackbar с возможностью отмены
                    com.google.android.material.snackbar.Snackbar.make(
                        binding.root,
                        "${item.name} удалён",
                        com.google.android.material.snackbar.Snackbar.LENGTH_LONG
                    ).setAction("Отменить") {
                        viewModel.addItem(item)
                    }.show()
                }
            }
        )
        itemTouchHelper.attachToRecyclerView(binding.rvFridgeItems)
        
        // Кнопки добавления
        binding.btnAddByDetection.setOnClickListener {
            // Переключаемся на вкладку сканирования
            val intent = Intent(this, com.example.diplom.ui.MainContainerActivity::class.java)
            intent.putExtra("navigate_to_scan", true)
            startActivity(intent)
            finish()
        }
        
        binding.btnAddByBarcode.setOnClickListener {
            startActivity(Intent(this, BarcodeScanActivity::class.java))
        }
        
        binding.btnAddManual.setOnClickListener {
            showAddManualDialog()
        }
        
        // Кнопка в пустом состоянии
        binding.btnEmptyScan.setOnClickListener {
            // Переключаемся на вкладку сканирования
            val intent = Intent(this, com.example.diplom.ui.MainContainerActivity::class.java)
            intent.putExtra("navigate_to_scan", true)
            startActivity(intent)
            finish()
        }
        
        // Поиск
        binding.etSearch.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterItems(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        
        // Категории
        setupCategoryChips()
    }
    
    private fun setupCategoryChips() {
        val chips = listOf(
            binding.chipAll to "Все",
            binding.chipVegetables to "Овощи и фрукты",
            binding.chipMeat to "Мясо и рыба",
            binding.chipDairy to "Молочное",
            binding.chipGrains to "Крупы",
            binding.chipOther to "Прочее"
        )
        
        chips.forEach { (chip, category) ->
            chip.setOnClickListener {
                selectCategory(category, chips)
            }
        }
    }
    
    private fun selectCategory(category: String, chips: List<Pair<TextView, String>>) {
        selectedCategory = category
        
        chips.forEach { (chip, cat) ->
            if (cat == category) {
                chip.setBackgroundResource(R.drawable.bg_chip_active)
                chip.setTextColor(ContextCompat.getColor(this, android.R.color.white))
            } else {
                chip.setBackgroundResource(R.drawable.bg_chip_inactive)
                chip.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
            }
        }
        
        filterItems(binding.etSearch.text.toString())
    }
    
    private fun filterItems(query: String) {
        viewModel.allItems.observe(this) { items ->
            val filtered = items.filter { item ->
                val matchesCategory = selectedCategory == "Все" || item.category == selectedCategory
                val matchesQuery = query.isEmpty() || item.name.contains(query, ignoreCase = true)
                matchesCategory && matchesQuery
            }
            adapter.submitList(filtered)
            updateEmptyState(filtered.isEmpty())
        }
    }
    
    private fun observeViewModel() {
        // Все ингредиенты
        viewModel.allItems.observe(this) { items ->
            filterItems(binding.etSearch.text.toString())
        }
        
        // Загрузка
        viewModel.isLoading.observe(this) { isLoading ->
            binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        }
        
        // Ошибки
        viewModel.error.observe(this) { error ->
            if (error != null) {
                Toast.makeText(this, error, Toast.LENGTH_SHORT).show()
            }
        }
        
        // Успешное добавление
        viewModel.addSuccess.observe(this) { success ->
            if (success) {
                Toast.makeText(this, "Ингредиент добавлен", Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    private fun updateEmptyState(isEmpty: Boolean) {
        if (isEmpty) {
            binding.emptyState.visibility = View.VISIBLE
            binding.rvFridgeItems.visibility = View.GONE
        } else {
            binding.emptyState.visibility = View.GONE
            binding.rvFridgeItems.visibility = View.VISIBLE
        }
    }
    
    private fun editItem(item: FridgeItemEntity) {
        // TODO: Открыть диалог редактирования
        Toast.makeText(this, "Редактирование: ${item.name}", Toast.LENGTH_SHORT).show()
    }
    
    private fun showAddManualDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_add_product_manual, null)
        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .create()
        
        dialog.window?.setBackgroundDrawableResource(android.R.drawable.screen_background_light)
        
        val etProductName = dialogView.findViewById<android.widget.EditText>(R.id.etProductName)
        val etQuantity = dialogView.findViewById<android.widget.EditText>(R.id.etQuantity)
        val spinnerUnit = dialogView.findViewById<android.widget.Spinner>(R.id.spinnerUnit)
        val spinnerCategory = dialogView.findViewById<android.widget.Spinner>(R.id.spinnerCategory)
        val btnCancel = dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnCancel)
        val btnAdd = dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnAdd)
        
        // Единицы измерения
        val units = arrayOf("шт", "кг", "г", "л", "мл", "упак")
        val unitAdapter = android.widget.ArrayAdapter(this, android.R.layout.simple_spinner_item, units)
        unitAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerUnit.adapter = unitAdapter
        
        // Категории
        val categories = arrayOf("Овощи и фрукты", "Мясо и рыба", "Молочное", "Крупы", "Прочее")
        val categoryAdapter = android.widget.ArrayAdapter(this, android.R.layout.simple_spinner_item, categories)
        categoryAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerCategory.adapter = categoryAdapter
        
        btnCancel.setOnClickListener {
            dialog.dismiss()
        }
        
        btnAdd.setOnClickListener {
            val name = etProductName.text.toString().trim()
            val quantityStr = etQuantity.text.toString().trim()
            val unit = spinnerUnit.selectedItem.toString()
            val category = spinnerCategory.selectedItem.toString()
            
            if (name.isEmpty()) {
                etProductName.error = "Введите название"
                return@setOnClickListener
            }
            
            if (quantityStr.isEmpty()) {
                etQuantity.error = "Введите количество"
                return@setOnClickListener
            }
            
            val quantity = quantityStr.toFloatOrNull() ?: 1f
            
            // Получаем userId
            val sharedPref = getSharedPreferences("auth", MODE_PRIVATE)
            val userId = sharedPref.getString("user_id", null)
            
            if (userId.isNullOrEmpty()) {
                Toast.makeText(this, "Ошибка: пользователь не найден", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            // Создаём новый элемент
            val newItem = FridgeItemEntity(
                id = 0, // Room автоматически сгенерирует ID
                name = name,
                quantity = quantity,
                unit = unit,
                category = category,
                expiresAt = null,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                isRunningLow = false,
                calories = 0f,
                protein = 0f,
                fat = 0f,
                carbs = 0f,
                supabaseId = null,
                isSynced = false
            )
            
            viewModel.addItem(newItem)
            dialog.dismiss()
            Toast.makeText(this, "$name добавлен в холодильник", Toast.LENGTH_SHORT).show()
        }
        
        dialog.show()
    }
}
