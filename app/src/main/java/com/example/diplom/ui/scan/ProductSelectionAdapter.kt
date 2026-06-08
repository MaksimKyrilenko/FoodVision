package com.example.diplom.ui.scan

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.diplom.databinding.ItemProductSelectionBinding
import com.example.diplom.ml.DetectionResult

/**
 * Адаптер для выбора продуктов для добавления в холодильник
 */
class ProductSelectionAdapter(
    private val products: List<DetectionResult>
) : RecyclerView.Adapter<ProductSelectionAdapter.ViewHolder>() {
    
    private val selectedProducts = mutableSetOf<Int>()
    
    init {
        // По умолчанию все продукты выбраны
        selectedProducts.addAll(products.indices)
    }
    
    fun getSelectedProducts(): List<DetectionResult> {
        return selectedProducts.map { products[it] }
    }
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemProductSelectionBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }
    
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(products[position], position)
    }
    
    override fun getItemCount() = products.size
    
    inner class ViewHolder(
        private val binding: ItemProductSelectionBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        
        fun bind(product: DetectionResult, position: Int) {
            binding.tvProductName.text = product.displayName
            binding.tvConfidence.text = "${(product.confidence * 100).toInt()}%"
            binding.checkbox.isChecked = selectedProducts.contains(position)
            
            binding.checkbox.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) {
                    selectedProducts.add(position)
                } else {
                    selectedProducts.remove(position)
                }
            }
            
            binding.root.setOnClickListener {
                binding.checkbox.isChecked = !binding.checkbox.isChecked
            }
        }
    }
}
