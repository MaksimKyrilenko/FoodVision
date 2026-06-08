package com.example.diplom.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.diplom.R

/**
 * Экран истории анализов
 * Показывает список ранее распознанных продуктов
 */
class HistoryActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_history)

        // Настройка ActionBar
        supportActionBar?.apply {
            title = getString(R.string.history_screen_title)
            setDisplayHomeAsUpEnabled(true)
        }

        // TODO: Настроить RecyclerView
        // TODO: Загрузить данные истории
        // TODO: Настроить адаптер
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressed()
        return true
    }
}