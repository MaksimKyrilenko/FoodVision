package com.example.diplom.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.diplom.R

/**
 * Экран информации о приложении
 * Показывает описание, информацию о разработчике и версию
 */
class AboutActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_about)

        // Настройка ActionBar
        supportActionBar?.apply {
            title = getString(R.string.about_screen_title)
            setDisplayHomeAsUpEnabled(true)
        }

        // TODO: Настроить обработчики кнопок
        // TODO: Добавить анимации
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}