package com.example.diplom.ui.fridge

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.diplom.databinding.ActivityAddByBarcodeBinding

/**
 * Activity для добавления ингредиентов через штрихкод
 * Использует ML Kit Barcode Scanner
 */
class AddByBarcodeActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityAddByBarcodeBinding
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddByBarcodeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // TODO: Интегрировать ML Kit Barcode Scanner
        Toast.makeText(this, "Сканирование штрихкода (в разработке)", Toast.LENGTH_SHORT).show()
    }
}
