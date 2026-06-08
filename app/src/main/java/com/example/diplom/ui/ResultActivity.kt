package com.example.diplom.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.diplom.R

/**
 * Экран результата распознавания
 * Показывает результаты анализа изображения пищевого продукта
 */
class ResultActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_result)

        // Настройка ActionBar
        supportActionBar?.apply {
            title = getString(R.string.result_screen_title)
            setDisplayHomeAsUpEnabled(true)
        }

        // TODO: Получить данные из Intent
        // TODO: Отобразить результаты распознавания
        // TODO: Настроить кнопки навигации
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}