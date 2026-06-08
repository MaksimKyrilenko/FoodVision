package com.example.diplom.ui.profile

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.example.diplom.R
import com.example.diplom.data.local.entity.SavedRecipeEntity
import com.example.diplom.databinding.ItemRecipeCardBinding
import com.google.android.material.chip.Chip

class SavedRecipeAdapter(
    private val onRecipeClick: (SavedRecipeEntity) -> Unit,
    private val onDeleteClick: (SavedRecipeEntity) -> Unit
) : ListAdapter<SavedRecipeEntity, SavedRecipeAdapter.SavedRecipeViewHolder>(SavedRecipeDiffCallback()) {
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SavedRecipeViewHolder {
        val binding = ItemRecipeCardBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return SavedRecipeViewHolder(binding)
    }
    
    override fun onBindViewHolder(holder: SavedRecipeViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
    
    inner class SavedRecipeViewHolder(
        private val binding: ItemRecipeCardBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        
        fun bind(recipe: SavedRecipeEntity) {
            binding.apply {
                tvRecipeTitle.text = recipe.title
                
                if (recipe.cookingTime != null) {
                    tvCookingTime.text = "${recipe.cookingTime} мин"
                } else {
                    tvCookingTime.visibility = View.GONE
                }
                
                // Загружаем изображение
                if (recipe.imageUrl != null) {
                    ivRecipeImage.visibility = View.VISIBLE
                    Glide.with(binding.root.context)
                        .load(recipe.imageUrl)
                        .placeholder(R.drawable.placeholder_food)
                        .error(R.drawable.placeholder_food)
                        .transition(DrawableTransitionOptions.withCrossFade())
                        .centerCrop()
                        .into(ivRecipeImage)
                } else {
                    ivRecipeImage.visibility = View.GONE
                }
                
                cvAuthor.visibility = View.GONE
                
                chipGroupTags.removeAllViews()
                
                if (recipe.difficulty != null) {
                    val difficultyChip = Chip(binding.root.context).apply {
                        text = recipe.difficulty
                        isClickable = false
                        setChipBackgroundColorResource(R.color.chip_background)
                        setTextColor(context.getColor(R.color.text_primary))
                        textSize = 12f
                    }
                    chipGroupTags.addView(difficultyChip)
                }
                
                // Скрываем кнопки закрепления и избранного
                ivPin.visibility = View.GONE
                ivBookmark.visibility = View.GONE
                
                // Показываем только кнопку удаления
                ivDelete.visibility = View.VISIBLE
                
                root.setOnClickListener {
                    onRecipeClick(recipe)
                }
                
                ivDelete.setOnClickListener {
                    onDeleteClick(recipe)
                }
            }
        }
    }
    
    class SavedRecipeDiffCallback : DiffUtil.ItemCallback<SavedRecipeEntity>() {
        override fun areItemsTheSame(oldItem: SavedRecipeEntity, newItem: SavedRecipeEntity): Boolean {
            return oldItem.id == newItem.id
        }
        
        override fun areContentsTheSame(oldItem: SavedRecipeEntity, newItem: SavedRecipeEntity): Boolean {
            return oldItem == newItem
        }
    }
}
