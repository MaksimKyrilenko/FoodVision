package com.example.diplom.ui.fridge

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.diplom.ui.DetectionActivity

/**
 * Activity для добавления ингредиентов через детекцию YOLO
 */
class AddByDetectionActivity : AppCompatActivity() {
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Запускаем DetectionActivity
        val intent = Intent(this, DetectionActivity::class.java)
        intent.putExtra("mode", "add_to_fridge")  // Режим добавления в холодильник
        startActivity(intent)
        finish()
    }
}
