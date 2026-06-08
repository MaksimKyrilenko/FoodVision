package com.example.diplom.ui.feed

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.example.diplom.R
import com.example.diplom.data.local.entity.RecipeEntity
import com.example.diplom.databinding.ItemRecipeCardBinding
import com.google.android.material.chip.Chip
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class RecipeCardAdapter(
    private val onRecipeClick: (RecipeEntity) -> Unit,
    private val onFavoriteClick: (RecipeEntity) -> Unit,
    private val onPinClick: (RecipeEntity) -> Unit,
    private val onDeleteClick: (RecipeEntity) -> Unit,
    private val isSavedChecker: suspend (Int) -> Boolean
) : ListAdapter<RecipeEntity, RecipeCardAdapter.RecipeViewHolder>(RecipeDiffCallback()) {
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecipeViewHolder {
        val binding = ItemRecipeCardBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return RecipeViewHolder(binding)
    }
    
    override fun onBindViewHolder(holder: RecipeViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
    
    inner class RecipeViewHolder(
        private val binding: ItemRecipeCardBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        
        fun bind(recipe: RecipeEntity) {
            binding.apply {
                // Заголовок
                tvRecipeTitle.text = recipe.title
                
                // Время приготовления
                tvCookingTime.text = "${recipe.cookTime} мин"
                
                // Загружаем изображение
                android.util.Log.d("RecipeCard", "Recipe: ${recipe.title}, imageUrl: ${recipe.imageUrl}")
                if (recipe.imageUrl != null) {
                    ivRecipeImage.visibility = View.VISIBLE
                    android.util.Log.d("RecipeCard", "Loading image from: ${recipe.imageUrl}")
                    Glide.with(binding.root.context)
                        .load(recipe.imageUrl)
                        .placeholder(R.drawable.placeholder_food)
                        .error(R.drawable.placeholder_food)
                        .transition(DrawableTransitionOptions.withCrossFade())
                        .centerCrop()
                        .into(ivRecipeImage)
                } else {
                    android.util.Log.d("RecipeCard", "No imageUrl for recipe")
                    ivRecipeImage.visibility = View.GONE
                }
                
                // Скрываем автора (пока нет)
                cvAuthor.visibility = View.GONE
                
                // Теги
                chipGroupTags.removeAllViews()
                recipe.tags.take(3).forEach { tag ->
                    val chip = Chip(binding.root.context).apply {
                        text = tag
                        isClickable = false
                        setChipBackgroundColorResource(R.color.chip_background)
                        setTextColor(context.getColor(R.color.text_primary))
                        textSize = 12f
                    }
                    chipGroupTags.addView(chip)
                }
                
                // Добавляем чип с типом блюда
                val mealTypeChip = Chip(binding.root.context).apply {
                    text = recipe.mealType
                    isClickable = false
                    setChipBackgroundColorResource(R.color.primary_accent_light)
                    setTextColor(context.getColor(android.R.color.white))
                    textSize = 12f
                }
                chipGroupTags.addView(mealTypeChip, 0)
                
                // Проверяем, сохранен ли рецепт (асинхронно)
                CoroutineScope(Dispatchers.Main).launch {
                    val isSaved = isSavedChecker(recipe.id)
                    ivBookmark.setImageResource(
                        if (isSaved) R.drawable.ic_bookmark_filled
                        else R.drawable.ic_bookmark
                    )
                }
                
                // Иконка закрепления
                ivPin.setImageResource(
                    if (recipe.isPinned) R.drawable.ic_pin_filled
                    else R.drawable.ic_pin
                )
                ivPin.alpha = if (recipe.isPinned) 1.0f else 0.6f
                
                // Клики
                root.setOnClickListener {
                    onRecipeClick(recipe)
                }
                
                ivBookmark.setOnClickListener {
                    onFavoriteClick(recipe)
                }
                
                ivPin.setOnClickListener {
                    onPinClick(recipe)
                }
                
                ivDelete.setOnClickListener {
                    onDeleteClick(recipe)
                }
            }
        }
    }
    
    class RecipeDiffCallback : DiffUtil.ItemCallback<RecipeEntity>() {
        override fun areItemsTheSame(oldItem: RecipeEntity, newItem: RecipeEntity): Boolean {
            return oldItem.id == newItem.id
        }
        
        override fun areContentsTheSame(oldItem: RecipeEntity, newItem: RecipeEntity): Boolean {
            return oldItem == newItem
        }
    }
}
