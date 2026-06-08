package com.example.diplom.ui.auth

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.diplom.R
import com.example.diplom.databinding.ItemOnboardingBinding

class OnboardingAdapter(private val activity: OnboardingActivity) : 
    RecyclerView.Adapter<OnboardingAdapter.OnboardingViewHolder>() {
    
    private val slides = listOf(
        OnboardingSlide(
            R.drawable.ic_camera,
            "Сфотографируй продукты",
            "Наведи камеру на продукты — мы их распознаем"
        ),
        OnboardingSlide(
            R.drawable.ic_fridge,
            "Получи рецепт",
            "Получи рецепт из того, что есть дома"
        ),
        OnboardingSlide(
            R.drawable.ic_recipe,
            "Делись рецептами",
            "Делись рецептами и находи новые"
        )
    )
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OnboardingViewHolder {
        val binding = ItemOnboardingBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return OnboardingViewHolder(binding)
    }
    
    override fun onBindViewHolder(holder: OnboardingViewHolder, position: Int) {
        holder.bind(slides[position])
    }
    
    override fun getItemCount() = slides.size
    
    class OnboardingViewHolder(private val binding: ItemOnboardingBinding) : 
        RecyclerView.ViewHolder(binding.root) {
        
        fun bind(slide: OnboardingSlide) {
            binding.ivIcon.setImageResource(slide.icon)
            binding.tvTitle.text = slide.title
            binding.tvDescription.text = slide.description
        }
    }
    
    data class OnboardingSlide(
        val icon: Int,
        val title: String,
        val description: String
    )
}
