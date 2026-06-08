package com.example.diplom.ui.recipes

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.diplom.data.local.entity.FridgeItemEntity
import com.example.diplom.databinding.ItemIngredientSelectionBinding

class IngredientSelectionAdapter : 
    ListAdapter<FridgeItemEntity, IngredientSelectionAdapter.ViewHolder>(DiffCallback()) {
    
    private val selectedItemNames = mutableSetOf<String>()
    
    init {
        // По умолчанию все продукты выбраны
        setHasStableIds(true)
    }
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemIngredientSelectionBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }
    
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
    
    override fun getItemId(position: Int): Long {
        return getItem(position).id.toLong()
    }
    
    fun getSelectedIngredients(): List<FridgeItemEntity> {
        return currentList.filter { selectedItemNames.contains(it.name) }
    }
    
    fun selectAll() {
        selectedItemNames.clear()
        selectedItemNames.addAll(currentList.map { it.name })
        notifyDataSetChanged()
    }
    
    override fun submitList(list: List<FridgeItemEntity>?) {
        super.submitList(list)
        // НЕ выбираем автоматически - пользователь сам выберет нужные
    }
    
    inner class ViewHolder(
        private val binding: ItemIngredientSelectionBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        
        fun bind(item: FridgeItemEntity) {
            binding.apply {
                checkboxIngredient.text = item.name
                checkboxIngredient.isChecked = selectedItemNames.contains(item.name)
                
                tvQuantity.text = "${item.quantity.toInt()} ${item.unit}"
                
                checkboxIngredient.setOnCheckedChangeListener { _, isChecked ->
                    if (isChecked) {
                        selectedItemNames.add(item.name)
                    } else {
                        selectedItemNames.remove(item.name)
                    }
                }
                
                root.setOnClickListener {
                    checkboxIngredient.isChecked = !checkboxIngredient.isChecked
                }
            }
        }
    }
    
    class DiffCallback : DiffUtil.ItemCallback<FridgeItemEntity>() {
        override fun areItemsTheSame(oldItem: FridgeItemEntity, newItem: FridgeItemEntity): Boolean {
            return oldItem.id == newItem.id
        }
        
        override fun areContentsTheSame(oldItem: FridgeItemEntity, newItem: FridgeItemEntity): Boolean {
            return oldItem == newItem
        }
    }
}
