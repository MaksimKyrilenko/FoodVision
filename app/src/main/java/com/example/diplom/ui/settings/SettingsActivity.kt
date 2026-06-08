package com.example.diplom.ui.settings

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.lifecycleScope
import com.example.diplom.data.local.AppDatabase
import com.example.diplom.databinding.ActivitySettingsBinding
import com.example.diplom.ui.auth.SignInActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class SettingsActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivitySettingsBinding
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setupToolbar()
        setupSettings()
        setupVersion()
    }
    
    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }
    
    private fun setupSettings() {
        val sharedPref = getSharedPreferences("app_settings", MODE_PRIVATE)
        
        // Тёмная тема
        val isDarkMode = sharedPref.getBoolean("dark_mode", false)
        binding.switchDarkMode.isChecked = isDarkMode
        
        binding.layoutDarkMode.setOnClickListener {
            binding.switchDarkMode.toggle()
        }
        
        binding.switchDarkMode.setOnCheckedChangeListener { _, isChecked ->
            sharedPref.edit().putBoolean("dark_mode", isChecked).apply()
            
            if (isChecked) {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            } else {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            }
        }
        
        // Уведомления
        val notificationsEnabled = sharedPref.getBoolean("notifications", true)
        binding.switchNotifications.isChecked = notificationsEnabled
        
        binding.layoutNotifications.setOnClickListener {
            binding.switchNotifications.toggle()
        }
        
        binding.switchNotifications.setOnCheckedChangeListener { _, isChecked ->
            sharedPref.edit().putBoolean("notifications", isChecked).apply()
            
            val message = if (isChecked) {
                "Уведомления включены"
            } else {
                "Уведомления отключены"
            }
            Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT).show()
        }
        
        // Уведомления о сроке годности
        val expiryNotificationsEnabled = sharedPref.getBoolean("expiry_notifications", true)
        binding.switchExpiryNotifications.isChecked = expiryNotificationsEnabled
        
        binding.layoutExpiryNotifications.setOnClickListener {
            binding.switchExpiryNotifications.toggle()
        }
        
        binding.switchExpiryNotifications.setOnCheckedChangeListener { _, isChecked ->
            sharedPref.edit().putBoolean("expiry_notifications", isChecked).apply()
            
            val message = if (isChecked) {
                "Напоминания о продуктах включены"
            } else {
                "Напоминания о продуктах отключены"
            }
            Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT).show()
        }
        
        // Автодобавление продуктов
        val autoAddEnabled = sharedPref.getBoolean("auto_add_products", false)
        binding.switchAutoAdd.isChecked = autoAddEnabled
        
        binding.layoutAutoAdd.setOnClickListener {
            binding.switchAutoAdd.toggle()
        }
        
        binding.switchAutoAdd.setOnCheckedChangeListener { _, isChecked ->
            sharedPref.edit().putBoolean("auto_add_products", isChecked).apply()
            
            val message = if (isChecked) {
                "Продукты будут добавляться автоматически"
            } else {
                "Требуется подтверждение при добавлении"
            }
            Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT).show()
        }
        
        // Очистить холодильник
        binding.layoutClearFridge.setOnClickListener {
            showClearFridgeDialog()
        }
        
        // Версия приложения
        binding.layoutVersion.setOnClickListener {
            // Easter egg: 5 кликов для показа дополнительной информации
        }
        
        // Политика конфиденциальности
        binding.layoutPrivacy.setOnClickListener {
            showPrivacyPolicy()
        }
        
        // Выход
        binding.layoutLogout.setOnClickListener {
            showLogoutDialog()
        }
    }
    
    private fun setupVersion() {
        try {
            val packageInfo = packageManager.getPackageInfo(packageName, 0)
            binding.tvVersion.text = packageInfo.versionName
        } catch (e: PackageManager.NameNotFoundException) {
            binding.tvVersion.text = "1.0.0"
        }
    }
    
    private fun showClearFridgeDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Очистить холодильник")
            .setMessage("Вы уверены, что хотите удалить все продукты из холодильника? Это действие нельзя отменить.")
            .setPositiveButton("Удалить") { _, _ ->
                clearFridge()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
    
    private fun clearFridge() {
        lifecycleScope.launch {
            try {
                val database = AppDatabase.getDatabase(this@SettingsActivity)
                database.fridgeDao().clearFridge()
                
                // Инвалидируем кеш
                com.example.diplom.ui.fridge.FridgeSharedViewModel.invalidateCache()
                
                Snackbar.make(
                    binding.root,
                    "Холодильник очищен",
                    Snackbar.LENGTH_LONG
                ).show()
            } catch (e: Exception) {
                Snackbar.make(
                    binding.root,
                    "Ошибка очистки: ${e.message}",
                    Snackbar.LENGTH_SHORT
                ).show()
            }
        }
    }
    
    private fun showPrivacyPolicy() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Политика конфиденциальности")
            .setMessage("Мы заботимся о вашей конфиденциальности. Все данные хранятся локально на вашем устройстве и в защищенной облачной базе данных Supabase.\n\nМы не передаем ваши данные третьим лицам и не используем их в рекламных целях.")
            .setPositiveButton("Понятно", null)
            .setNeutralButton("Подробнее") { _, _ ->
                // Открыть полную политику конфиденциальности
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://your-privacy-policy-url.com"))
                    startActivity(intent)
                } catch (e: Exception) {
                    Snackbar.make(binding.root, "Не удалось открыть ссылку", Snackbar.LENGTH_SHORT).show()
                }
            }
            .show()
    }
    
    private fun showLogoutDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Выход")
            .setMessage("Вы уверены, что хотите выйти из аккаунта?")
            .setPositiveButton("Выйти") { _, _ ->
                logout()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
    
    private fun logout() {
        // Очищаем данные авторизации
        val authPref = getSharedPreferences("auth", MODE_PRIVATE)
        authPref.edit().clear().apply()
        
        // Переходим на экран входа
        val intent = Intent(this, SignInActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}
