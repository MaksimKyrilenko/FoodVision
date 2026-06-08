package com.example.diplom.ui.scan

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.diplom.databinding.ItemDetectedProductBinding
import com.example.diplom.ml.DetectionResult

data class GroupedProduct(
    val name: String,
    val count: Int,
    val maxConfidence: Float,
    val emoji: String,
    var isSelected: Boolean = true
)

class DetectedProductAdapter(
    private val products: List<GroupedProduct>
) : RecyclerView.Adapter<DetectedProductAdapter.ViewHolder>() {

    inner class ViewHolder(private val binding: ItemDetectedProductBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(product: GroupedProduct) {
            binding.tvEmoji.text = product.emoji
            binding.tvProductName.text = product.name
            binding.tvConfidence.text = "${(product.maxConfidence * 100).toInt()}%"
            binding.tvCount.text = if (product.count > 1) "×${product.count}" else ""
            binding.checkbox.isChecked = product.isSelected
            
            binding.checkbox.setOnCheckedChangeListener { _, isChecked ->
                product.isSelected = isChecked
            }
            
            binding.root.setOnClickListener {
                binding.checkbox.isChecked = !binding.checkbox.isChecked
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemDetectedProductBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(products[position])
    }

    override fun getItemCount() = products.size

    fun getSelectedProducts(): List<GroupedProduct> {
        return products.filter { it.isSelected }
    }
}
