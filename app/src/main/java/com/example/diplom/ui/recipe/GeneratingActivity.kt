package com.example.diplom.ui.recipe

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.example.diplom.databinding.ActivityGeneratingBinding

class GeneratingActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityGeneratingBinding
    private val handler = Handler(Looper.getMainLooper())
    private var currentMessageIndex = 0
    
    private val messages = listOf(
        "Придумываю рецепт...",
        "Подбираю ингредиенты...",
        "Считаю калории...",
        "Почти готово..."
    )
    
    private val messageRunnable = object : Runnable {
        override fun run() {
            currentMessageIndex = (currentMessageIndex + 1) % messages.size
            binding.tvGeneratingStatus.text = messages[currentMessageIndex]
            handler.postDelayed(this, 2000)
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGeneratingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        binding.btnCancel.setOnClickListener {
            finish()
        }
        
        // Запускаем анимацию текста
        handler.postDelayed(messageRunnable, 2000)
    }
    
    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(messageRunnable)
    }
}
