package com.example.diplom.ui.profile

import android.animation.ObjectAnimator
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.diplom.databinding.ActivityEditProfileBinding
import kotlinx.coroutines.launch

class EditProfileActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityEditProfileBinding
    private lateinit var viewModel: ProfileViewModel
    private var userId: String? = null
    private var initialName: String = ""
    private var initialBio: String = ""
    private var initialDietaryPreferences: List<String> = emptyList()
    private var initialAllergies: List<String> = emptyList()
    private var isInitialProfileApplied = false
    
    companion object {
        private const val TAG = "EditProfileActivity"
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "onCreate called")
        try {
            binding = ActivityEditProfileBinding.inflate(layoutInflater)
            setContentView(binding.root)
            Log.d(TAG, "View binding successful")
        } catch (e: Exception) {
            Log.e(TAG, "Error in onCreate", e)
            throw e
        }
        
        viewModel = ViewModelProvider(this)[ProfileViewModel::class.java]
        
        setupToolbar()
        setupInputs()
        observeViewModel()
        loadCurrentProfile()
        setupSaveButton()
        animateEntrance()
    }
    
    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }

    private fun setupInputs() {
        binding.etName.doAfterTextChanged { text ->
            binding.tvNameError.visibility = View.GONE
            // Update avatar initial as user types
            if (!text.isNullOrEmpty()) {
                binding.tvAvatarInitial.text = text.first().uppercase()
            }
        }
        
        binding.etBio.doAfterTextChanged { text ->
            // Update counter
            val length = text?.length ?: 0
            binding.tvBioCounter.text = "$length/150"
        }
        
        // Avatar click handlers
        binding.tvChangePhoto.setOnClickListener {
            animateAvatarClick()
            Toast.makeText(this, "Скоро: выбор фото профиля", Toast.LENGTH_SHORT).show()
        }
        
        binding.avatarContainer.setOnClickListener {
            animateAvatarClick()
            Toast.makeText(this, "Скоро: выбор фото профиля", Toast.LENGTH_SHORT).show()
        }
        
        // Load statistics
        loadStatistics()
    }
    
    private fun loadCurrentProfile() {
        val sharedPref = getSharedPreferences("auth", MODE_PRIVATE)
        userId = sharedPref.getString("user_id", null)
        if (userId.isNullOrEmpty()) {
            Toast.makeText(this, "Пользователь не найден. Войдите снова", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        viewModel.loadCurrentProfile(userId!!)
    }
    
    private fun setupSaveButton() {
        binding.btnSave.setOnClickListener {
            val name = binding.etName.text.toString().trim()
            val bio = binding.etBio.text.toString().trim()
            
            // Собираем выбранные диетические предпочтения
            val dietaryPreferences = mutableListOf<String>()
            if (binding.chipVegan.isChecked) dietaryPreferences.add("Веган")
            if (binding.chipVegetarian.isChecked) dietaryPreferences.add("Вегетарианец")
            if (binding.chipGlutenFree.isChecked) dietaryPreferences.add("Без глютена")
            if (binding.chipLactoseFree.isChecked) dietaryPreferences.add("Без лактозы")
            if (binding.chipKeto.isChecked) dietaryPreferences.add("Кето")
            if (binding.chipPaleo.isChecked) dietaryPreferences.add("Палео")
            
            // Собираем аллергии
            val allergies = mutableListOf<String>()
            if (binding.chipNuts.isChecked) allergies.add("Орехи")
            if (binding.chipSeafood.isChecked) allergies.add("Морепродукты")
            if (binding.chipEggs.isChecked) allergies.add("Яйца")
            if (binding.chipSoy.isChecked) allergies.add("Соя")
            if (binding.chipHoney.isChecked) allergies.add("Мёд")

            if (!validateInput(name)) {
                return@setOnClickListener
            }

            if (name == initialName && bio == initialBio && 
                dietaryPreferences == initialDietaryPreferences &&
                allergies == initialAllergies) {
                Toast.makeText(this, "Нет изменений для сохранения", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            animateSaveButton()
            val currentUserId = userId ?: return@setOnClickListener
            viewModel.updateProfile(currentUserId, name, bio, dietaryPreferences, allergies)
        }
    }

    private fun observeViewModel() {
        viewModel.profile.observe(this) { profile ->
            if (profile != null && !isInitialProfileApplied) {
                initialName = profile.name?.trim().orEmpty()
                initialBio = profile.bio?.trim().orEmpty()
                initialDietaryPreferences = profile.dietaryPreferences ?: emptyList()
                initialAllergies = profile.allergies ?: emptyList()
                
                setTextIfChanged(binding.etName, initialName)
                setTextIfChanged(binding.etBio, initialBio)
                
                // Update avatar initial
                if (initialName.isNotEmpty()) {
                    binding.tvAvatarInitial.text = initialName.first().uppercase()
                }
                
                // Update bio counter
                binding.tvBioCounter.text = "${initialBio.length}/150"
                
                // Устанавливаем диетические предпочтения
                binding.chipVegan.isChecked = initialDietaryPreferences.contains("Веган")
                binding.chipVegetarian.isChecked = initialDietaryPreferences.contains("Вегетарианец")
                binding.chipGlutenFree.isChecked = initialDietaryPreferences.contains("Без глютена")
                binding.chipLactoseFree.isChecked = initialDietaryPreferences.contains("Без лактозы")
                binding.chipKeto.isChecked = initialDietaryPreferences.contains("Кето")
                binding.chipPaleo.isChecked = initialDietaryPreferences.contains("Палео")
                
                // Устанавливаем аллергии
                binding.chipNuts.isChecked = initialAllergies.contains("Орехи")
                binding.chipSeafood.isChecked = initialAllergies.contains("Морепродукты")
                binding.chipEggs.isChecked = initialAllergies.contains("Яйца")
                binding.chipSoy.isChecked = initialAllergies.contains("Соя")
                binding.chipHoney.isChecked = initialAllergies.contains("Мёд")
                
                isInitialProfileApplied = true
            }
        }

        viewModel.isLoading.observe(this) { isLoading ->
            binding.btnSave.isEnabled = !isLoading
            binding.btnSave.text = if (isLoading) "Сохранение..." else "Сохранить"
            binding.etName.isEnabled = !isLoading
            binding.etBio.isEnabled = !isLoading
            binding.tvChangePhoto.isEnabled = !isLoading
        }

        viewModel.saveSuccess.observe(this) { success ->
            if (success) {
                showSuccessAnimation()
                Toast.makeText(this, "Профиль обновлён", Toast.LENGTH_SHORT).show()
                // Принудительно обновляем профиль при возврате
                setResult(RESULT_OK)
                // Delay finish to show animation
                binding.btnSave.postDelayed({
                    finish()
                }, 500)
            }
        }

        viewModel.error.observe(this) { error ->
            if (!error.isNullOrBlank()) {
                Toast.makeText(this, error, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun validateInput(name: String): Boolean {
        return when {
            name.isBlank() -> {
                binding.tvNameError.text = "Введите имя"
                binding.tvNameError.visibility = View.VISIBLE
                false
            }
            name.length < 2 -> {
                binding.tvNameError.text = "Имя должно быть не короче 2 символов"
                binding.tvNameError.visibility = View.VISIBLE
                false
            }
            else -> true
        }
    }

    private fun setTextIfChanged(editText: EditText, value: String) {
        if (editText.text?.toString() != value) {
            editText.setText(value)
        }
    }
    
    private fun animateEntrance() {
        // Animate avatar
        binding.avatarContainer.apply {
            alpha = 0f
            scaleX = 0.8f
            scaleY = 0.8f
            animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(400)
                .setInterpolator(AccelerateDecelerateInterpolator())
                .start()
        }
        
        // Animate change photo text
        binding.tvChangePhoto.apply {
            alpha = 0f
            translationY = 20f
            animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(400)
                .setStartDelay(100)
                .start()
        }
        
        // Animate save button
        binding.btnSave.apply {
            alpha = 0f
            translationY = 50f
            animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(400)
                .setStartDelay(200)
                .start()
        }
    }
    
    private fun animateAvatarClick() {
        binding.avatarContainer.animate()
            .scaleX(0.95f)
            .scaleY(0.95f)
            .setDuration(100)
            .withEndAction {
                binding.avatarContainer.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(100)
                    .start()
            }
            .start()
    }
    
    private fun animateSaveButton() {
        binding.btnSave.animate()
            .scaleX(0.95f)
            .scaleY(0.95f)
            .setDuration(100)
            .withEndAction {
                binding.btnSave.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(100)
                    .start()
            }
            .start()
    }
    
    private fun showSuccessAnimation() {
        binding.btnSave.animate()
            .scaleX(1.05f)
            .scaleY(1.05f)
            .setDuration(150)
            .withEndAction {
                binding.btnSave.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(0.8f)
                    .setDuration(150)
                    .start()
            }
            .start()
    }
    
    private fun loadStatistics() {
        lifecycleScope.launch {
            try {
                val database = com.example.diplom.data.local.AppDatabase.getDatabase(this@EditProfileActivity)
                
                // Количество рецептов
                database.recipeDao().getAllRecipes().collect { recipes ->
                    binding.tvRecipesCount.text = recipes.size.toString()
                }
                
                // Количество продуктов в холодильнике
                database.fridgeDao().getItemCount().collect { count ->
                    binding.tvProductsCount.text = count.toString()
                }
                
                // Количество сканирований (можно добавить счетчик в SharedPreferences)
                val sharedPref = getSharedPreferences("app_stats", MODE_PRIVATE)
                val scansCount = sharedPref.getInt("scans_count", 0)
                binding.tvScansCount.text = scansCount.toString()
            } catch (e: Exception) {
                Log.e(TAG, "Error loading statistics", e)
            }
        }
    }
}
