package com.example.diplom.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.example.diplom.data.models.Allergen
import com.example.diplom.data.models.DietaryPreference
import com.example.diplom.databinding.ActivityProfileSetupBinding
import com.example.diplom.ui.MainActivity
import com.example.diplom.ui.profile.ProfileViewModel

/**
 * Activity для настройки профиля после регистрации
 */
class ProfileSetupActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityProfileSetupBinding
    private lateinit var viewModel: ProfileViewModel
    
    private val selectedDietaryPreferences = mutableSetOf<String>()
    private val selectedAllergies = mutableSetOf<String>()
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfileSetupBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        viewModel = ViewModelProvider(this)[ProfileViewModel::class.java]
        
        // Получаем userId из SharedPreferences
        val sharedPref = getSharedPreferences("auth", 0)
        val userId = sharedPref.getString("user_id", null)
        
        if (userId == null) {
            // Если userId не найден, возвращаемся на главный экран
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
        
        setupUI(userId)
        observeViewModel()
    }
    
    private fun setupUI(userId: String) {
        // Добавляем чекбоксы для диетических предпочтений
        DietaryPreference.values().forEach { preference ->
            val checkbox = CheckBox(this).apply {
                text = preference.displayName
                setOnCheckedChangeListener { _, isChecked ->
                    if (isChecked) {
                        selectedDietaryPreferences.add(preference.name)
                    } else {
                        selectedDietaryPreferences.remove(preference.name)
                    }
                }
            }
            binding.dietaryPreferencesContainer.addView(checkbox)
        }
        
        // Добавляем чекбоксы для аллергий
        Allergen.values().forEach { allergen ->
            val checkbox = CheckBox(this).apply {
                text = allergen.displayName
                setOnCheckedChangeListener { _, isChecked ->
                    if (isChecked) {
                        selectedAllergies.add(allergen.name)
                    } else {
                        selectedAllergies.remove(allergen.name)
                    }
                }
            }
            binding.allergiesContainer.addView(checkbox)
        }
        
        binding.btnSave.setOnClickListener {
            val name = binding.etName.text.toString()
            val bio = binding.etBio.text.toString()
            
            viewModel.updateProfile(
                userId = userId,
                name = name,
                bio = bio,
                dietaryPreferences = selectedDietaryPreferences.toList(),
                allergies = selectedAllergies.toList()
            )
        }
    }
    
    private fun observeViewModel() {
        viewModel.isLoading.observe(this) { isLoading ->
            binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
            binding.btnSave.isEnabled = !isLoading
        }
        
        viewModel.error.observe(this) { error ->
            if (error != null) {
                Toast.makeText(this, error, Toast.LENGTH_SHORT).show()
            }
        }
        
        viewModel.saveSuccess.observe(this) { success ->
            if (success) {
                Toast.makeText(this, "Профиль сохранён", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, DietSetupActivity::class.java))
                finish()
            }
        }
    }
}
