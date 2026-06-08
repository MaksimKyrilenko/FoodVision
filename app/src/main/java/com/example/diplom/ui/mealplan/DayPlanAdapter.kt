package com.example.diplom.ui.mealplan

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.diplom.R
import com.example.diplom.databinding.ItemMealBinding

/**
 * Адаптер для отображения приемов пищи (завтрак, обед, ужин) в плане на день
 */
class DayPlanAdapter(
    private val onMealClick: (MealItem) -> Unit
) : ListAdapter<MealItem, DayPlanAdapter.MealViewHolder>(MealDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MealViewHolder {
        val binding = ItemMealBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return MealViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MealViewHolder, position: Int) {
        holder.bind(getItem(position), onMealClick)
    }

    class MealViewHolder(
        private val binding: ItemMealBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(mealItem: MealItem, onMealClick: (MealItem) -> Unit) {
            binding.apply {
                // Тип приема пищи
                tvMealType.text = mealItem.mealType

                // Название блюда
                tvMealName.text = mealItem.meal.name

                // Описание
                tvMealDescription.text = mealItem.meal.description
                tvMealDescription.visibility = if (mealItem.meal.description.isNotBlank()) {
                    View.VISIBLE
                } else {
                    View.GONE
                }

                // Калории и время
                tvCalories.text = "${mealItem.meal.calories} ккал"
                tvCookTime.text = "${mealItem.meal.cookTime} мин"

                // Количество ингредиентов из холодильника
                val fridgeCount = mealItem.meal.fromFridge.size
                val totalCount = mealItem.meal.ingredients.size
                tvIngredientsInfo.text = "$fridgeCount/$totalCount из холодильника"

                // Иконка приема пищи
                val iconRes = when (mealItem.mealType) {
                    "Завтрак" -> R.drawable.emoji_food_beverage_24
                    "Обед" -> R.drawable.restaurant_24
                    "Ужин" -> R.drawable.ramen_dining_24
                    else -> R.drawable.ic_food
                }
                ivMealIcon.setImageResource(iconRes)
                ivMealIcon.imageTintList =
                    android.content.res.ColorStateList.valueOf(
                        root.context.getColor(R.color.accent_orange)
                    )

                // Клик по карточке
                root.setOnClickListener {
                    onMealClick(mealItem)
                }
            }
        }
    }

    class MealDiffCallback : DiffUtil.ItemCallback<MealItem>() {
        override fun areItemsTheSame(oldItem: MealItem, newItem: MealItem): Boolean {
            return oldItem.meal.name == newItem.meal.name &&
                    oldItem.mealType == newItem.mealType
        }

        override fun areContentsTheSame(oldItem: MealItem, newItem: MealItem): Boolean {
            return oldItem == newItem
        }
    }
}
