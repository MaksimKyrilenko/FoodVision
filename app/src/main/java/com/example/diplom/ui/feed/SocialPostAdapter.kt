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
import com.example.diplom.data.local.entity.PostEntity
import com.example.diplom.databinding.ItemSocialPostBinding

class SocialPostAdapter(
    private val onPostClick: (PostEntity) -> Unit,
    private val onLikeClick: (PostEntity) -> Unit,
    private val onAuthorClick: (PostEntity) -> Unit,
    private val onFollowClick: (PostEntity) -> Unit,
    private val currentUserId: String
) : ListAdapter<PostEntity, SocialPostAdapter.PostViewHolder>(PostDiffCallback()) {
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PostViewHolder {
        val binding = ItemSocialPostBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return PostViewHolder(binding)
    }
    
    override fun onBindViewHolder(holder: PostViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
    
    inner class PostViewHolder(
        private val binding: ItemSocialPostBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        
        fun bind(post: PostEntity) {
            binding.apply {
                // Автор
                tvAuthorName.text = post.authorName
                
                // Аватар автора
                if (post.authorAvatar != null) {
                    Glide.with(binding.root.context)
                        .load(post.authorAvatar)
                        .placeholder(R.drawable.ic_person)
                        .circleCrop()
                        .into(ivAuthorAvatar)
                } else {
                    ivAuthorAvatar.setImageResource(R.drawable.ic_person)
                }
                
                // Кнопка подписки (скрываем для своих постов)
                if (post.authorId == currentUserId) {
                    btnFollow.visibility = View.GONE
                } else {
                    btnFollow.visibility = View.VISIBLE
                    // Обновляем текст и стиль кнопки в зависимости от статуса подписки
                    if (post.isFollowing) {
                        btnFollow.text = "Отписаться"
                        btnFollow.setBackgroundColor(binding.root.context.getColor(android.R.color.transparent))
                        btnFollow.setTextColor(binding.root.context.getColor(R.color.text_secondary))
                    } else {
                        btnFollow.text = "Подписаться"
                        btnFollow.setBackgroundColor(binding.root.context.getColor(R.color.primary_accent))
                        btnFollow.setTextColor(binding.root.context.getColor(android.R.color.white))
                    }
                }
                
                // Текст поста (caption)
                if (post.caption.isNotEmpty()) {
                    tvCaption.visibility = View.VISIBLE
                    tvCaption.text = post.caption
                } else {
                    tvCaption.visibility = View.GONE
                }
                
                // Карточка рецепта
                tvRecipeTitle.text = post.recipeTitle
                tvRecipeDescription.text = post.recipeDescription
                
                // Изображение рецепта
                if (post.recipeImageUrl != null) {
                    ivRecipeImage.visibility = View.VISIBLE
                    Glide.with(binding.root.context)
                        .load(post.recipeImageUrl)
                        .placeholder(R.drawable.placeholder_food)
                        .error(R.drawable.placeholder_food)
                        .transition(DrawableTransitionOptions.withCrossFade())
                        .centerCrop()
                        .into(ivRecipeImage)
                } else {
                    ivRecipeImage.visibility = View.GONE
                }
                
                // Лайки
                tvLikesCount.text = "${post.likesCount} ${getLikesText(post.likesCount)}"
                ivLike.setImageResource(
                    if (post.isLiked) R.drawable.ic_heart_filled
                    else R.drawable.ic_heart
                )
                
                // Время
                tvTime.text = getTimeAgo(post.createdAt)
                
                // Клики
                // Клик на карточку рецепта открывает рецепт
                cvRecipeCard.setOnClickListener {
                    onPostClick(post)
                }
                
                ivLike.setOnClickListener {
                    onLikeClick(post)
                }
                
                tvLikesCount.setOnClickListener {
                    onLikeClick(post)
                }
                
                ivAuthorAvatar.setOnClickListener {
                    onAuthorClick(post)
                }
                
                tvAuthorName.setOnClickListener {
                    onAuthorClick(post)
                }
                
                btnFollow.setOnClickListener {
                    onFollowClick(post)
                }
            }
        }
        
        private fun getLikesText(count: Int): String {
            return when {
                count % 10 == 1 && count % 100 != 11 -> "лайк"
                count % 10 in 2..4 && count % 100 !in 12..14 -> "лайка"
                else -> "лайков"
            }
        }
        
        private fun getTimeAgo(timestamp: Long): String {
            val now = System.currentTimeMillis()
            val diff = now - timestamp
            
            val seconds = diff / 1000
            val minutes = seconds / 60
            val hours = minutes / 60
            val days = hours / 24
            
            return when {
                days > 0 -> "$days ${getDaysText(days.toInt())} назад"
                hours > 0 -> "$hours ${getHoursText(hours.toInt())} назад"
                minutes > 0 -> "$minutes ${getMinutesText(minutes.toInt())} назад"
                else -> "только что"
            }
        }
        
        private fun getDaysText(count: Int): String {
            return when {
                count % 10 == 1 && count % 100 != 11 -> "день"
                count % 10 in 2..4 && count % 100 !in 12..14 -> "дня"
                else -> "дней"
            }
        }
        
        private fun getHoursText(count: Int): String {
            return when {
                count % 10 == 1 && count % 100 != 11 -> "час"
                count % 10 in 2..4 && count % 100 !in 12..14 -> "часа"
                else -> "часов"
            }
        }
        
        private fun getMinutesText(count: Int): String {
            return when {
                count % 10 == 1 && count % 100 != 11 -> "минуту"
                count % 10 in 2..4 && count % 100 !in 12..14 -> "минуты"
                else -> "минут"
            }
        }
    }
    
    class PostDiffCallback : DiffUtil.ItemCallback<PostEntity>() {
        override fun areItemsTheSame(oldItem: PostEntity, newItem: PostEntity): Boolean {
            return oldItem.id == newItem.id
        }
        
        override fun areContentsTheSame(oldItem: PostEntity, newItem: PostEntity): Boolean {
            return oldItem == newItem
        }
    }
}
