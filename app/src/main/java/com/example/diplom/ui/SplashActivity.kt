package com.example.diplom.ui

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.example.diplom.R
import com.example.diplom.ui.auth.SignInActivity

/**
 * Splash Screen - экран загрузки приложения
 */
class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        // Скрываем ActionBar
        supportActionBar?.hide()

        // Задержка 2 секунды для отображения splash screen
        Handler(Looper.getMainLooper()).postDelayed({
            // Проверяем авторизацию и переходим на нужный экран
            val sharedPref = getSharedPreferences("auth", 0)
            val userId = sharedPref.getString("user_id", null)
            
            val nextActivity = if (userId.isNullOrEmpty()) {
                SignInActivity::class.java
            } else {
                MainContainerActivity::class.java
            }
            
            startActivity(Intent(this, nextActivity))
            finish()
        }, 2000)
    }
}