package com.example.diplom.ui.auth

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.example.diplom.databinding.ActivityDietSetupBinding
import com.example.diplom.ui.MainContainerActivity
import com.example.diplom.ui.profile.ProfileViewModel
import com.google.android.material.chip.Chip
import com.google.android.material.snackbar.Snackbar

class DietSetupActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityDietSetupBinding
    private lateinit var viewModel: ProfileViewModel
    
    private val dietOptions = listOf(
        "Вегетарианство", "Веганство", "Безглютеновая", 
        "Безлактозная", "Кето", "Палео", "Низкоуглеводная"
    )
    
    private val allergyOptions = listOf(
        "Орехи", "Молоко", "Яйца", "Рыба", "Морепродукты",
        "Соя", "Пшеница", "Глютен", "Кунжут"
    )
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDietSetupBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        viewModel = ViewModelProvider(this)[ProfileViewModel::class.java]
        
        supportActionBar?.hide()
        
        setupChips()
        
        binding.btnSave.setOnClickListener {
            savePreferences()
        }
        
        binding.btnSkip.setOnClickListener {
            navigateToMain()
        }
    }
    
    private fun setupChips() {
        dietOptions.forEach { diet ->
            val chip = Chip(this).apply {
                text = diet
                isCheckable = true
            }
            binding.chipGroupDiet.addView(chip)
        }
        
        allergyOptions.forEach { allergy ->
            val chip = Chip(this).apply {
                text = allergy
                isCheckable = true
            }
            binding.chipGroupAllergies.addView(chip)
        }
    }
    
    private fun savePreferences() {
        val selectedDiets = mutableListOf<String>()
        val selectedAllergies = mutableListOf<String>()
        
        for (i in 0 until binding.chipGroupDiet.childCount) {
            val chip = binding.chipGroupDiet.getChildAt(i) as Chip
            if (chip.isChecked) selectedDiets.add(chip.text.toString())
        }
        
        for (i in 0 until binding.chipGroupAllergies.childCount) {
            val chip = binding.chipGroupAllergies.getChildAt(i) as Chip
            if (chip.isChecked) selectedAllergies.add(chip.text.toString())
        }
        
        val sharedPref = getSharedPreferences("auth", 0)
        val userId = sharedPref.getString("user_id", "") ?: ""
        val name = sharedPref.getString("user_name", "") ?: ""
        
        binding.btnSave.isEnabled = false
        viewModel.updateProfile(userId, name, "", selectedDiets, selectedAllergies)
        
        viewModel.isLoading.observe(this) { isLoading ->
            binding.btnSave.isEnabled = !isLoading
        }
        
        viewModel.error.observe(this) { error ->
            if (error != null) {
                Snackbar.make(binding.root, error, Snackbar.LENGTH_SHORT).show()
            }
        }
        
        viewModel.saveSuccess.observe(this) { success ->
            if (success) {
                navigateToMain()
            }
        }
    }
    
    private fun navigateToMain() {
        startActivity(Intent(this, MainContainerActivity::class.java))
        finish()
    }
}
