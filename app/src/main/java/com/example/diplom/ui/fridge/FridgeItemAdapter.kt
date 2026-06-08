package com.example.diplom.ui.fridge

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.diplom.R
import com.example.diplom.data.local.entity.FridgeItemEntity
import com.example.diplom.databinding.ItemFridgeBinding

/**
 * Adapter для отображения ингредиентов в холодильнике
 */
class FridgeItemAdapter(
    private val onDelete: (FridgeItemEntity) -> Unit,
    private val onEdit: (FridgeItemEntity) -> Unit,
    private val onQuantityChange: (FridgeItemEntity, Float) -> Unit
) : ListAdapter<FridgeItemEntity, FridgeItemAdapter.ViewHolder>(DiffCallback()) {
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemFridgeBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding, onDelete, onEdit, onQuantityChange)
    }
    
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
    
    class ViewHolder(
        private val binding: ItemFridgeBinding,
        private val onDelete: (FridgeItemEntity) -> Unit,
        private val onEdit: (FridgeItemEntity) -> Unit,
        private val onQuantityChange: (FridgeItemEntity, Float) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {
        
        fun bind(item: FridgeItemEntity) {
            binding.apply {
                tvName.text = item.name
                
                // Форматируем количество
                val quantityText = if (item.quantity % 1 == 0f) {
                    "${item.quantity.toInt()} ${item.unit}"
                } else {
                    "${item.quantity} ${item.unit}"
                }
                tvQuantity.text = quantityText
                
                // Эмодзи для продукта
                tvEmoji.text = getEmojiForProduct(item.name)
                
                // Кнопка уменьшения
                btnDecrease.setOnClickListener {
                    if (item.quantity > 1) {
                        onQuantityChange(item, item.quantity - 1)
                    } else {
                        // Если количество 1, удаляем продукт
                        onDelete(item)
                    }
                }
                
                // Кнопка увеличения
                btnIncrease.setOnClickListener {
                    onQuantityChange(item, item.quantity + 1)
                }
                
                // Индикатор свежести
                if (item.expiresAt != null) {
                    val daysLeft = (item.expiresAt - System.currentTimeMillis()) / (24 * 60 * 60 * 1000)
                    when {
                        daysLeft <= 1 -> {
                            ivFreshness.setBackgroundResource(R.drawable.ic_freshness_red)
                            tvFreshnessLabel.text = "Просрочен"
                            tvFreshnessLabel.setTextColor(0xFFE53935.toInt())
                        }
                        daysLeft <= 3 -> {
                            ivFreshness.setBackgroundResource(R.drawable.ic_freshness_yellow)
                            tvFreshnessLabel.text = "Истекает"
                            tvFreshnessLabel.setTextColor(0xFFFFC107.toInt())
                        }
                        else -> {
                            ivFreshness.setBackgroundResource(R.drawable.ic_freshness_green)
                            tvFreshnessLabel.text = "Свежий"
                            tvFreshnessLabel.setTextColor(0xFF4CAF50.toInt())
                        }
                    }
                } else {
                    ivFreshness.setBackgroundResource(R.drawable.ic_freshness_green)
                    tvFreshnessLabel.text = "Свежий"
                    tvFreshnessLabel.setTextColor(0xFF4CAF50.toInt())
                }
                
                // Кнопка удаления
                btnDelete.setOnClickListener {
                    onDelete(item)
                }
                
                // Клик на элемент для редактирования
                root.setOnClickListener {
                    onEdit(item)
                }
            }
        }
        
        private fun getEmojiForProduct(name: String): String {
            return when {
                // Овощи
                name.contains("помидор", ignoreCase = true) -> "🍅"
                name.contains("огурец", ignoreCase = true) -> "🥒"
                name.contains("морковь", ignoreCase = true) -> "🥕"
                name.contains("картофель", ignoreCase = true) || name.contains("картошк", ignoreCase = true) -> "🥔"
                name.contains("лук", ignoreCase = true) -> "🧅"
                name.contains("перец", ignoreCase = true) -> "🌶️"
                name.contains("баклажан", ignoreCase = true) -> "🍆"
                name.contains("брокколи", ignoreCase = true) -> "🥦"
                name.contains("капуст", ignoreCase = true) -> "🥬"
                name.contains("салат", ignoreCase = true) && !name.contains("оливье", ignoreCase = true) -> "🥗"
                name.contains("кукуруз", ignoreCase = true) -> "🌽"
                name.contains("тыкв", ignoreCase = true) -> "🎃"
                name.contains("чеснок", ignoreCase = true) -> "🧄"
                name.contains("авокадо", ignoreCase = true) -> "🥑"
                name.contains("редис", ignoreCase = true) -> "🥕"
                name.contains("свекл", ignoreCase = true) -> "🥕"
                
                // Фрукты
                name.contains("яблок", ignoreCase = true) -> "🍎"
                name.contains("банан", ignoreCase = true) -> "🍌"
                name.contains("апельсин", ignoreCase = true) -> "🍊"
                name.contains("лимон", ignoreCase = true) -> "🍋"
                name.contains("клубник", ignoreCase = true) -> "🍓"
                name.contains("виноград", ignoreCase = true) -> "🍇"
                name.contains("арбуз", ignoreCase = true) -> "🍉"
                name.contains("груш", ignoreCase = true) -> "🍐"
                name.contains("персик", ignoreCase = true) -> "🍑"
                name.contains("вишн", ignoreCase = true) || name.contains("черешн", ignoreCase = true) -> "🍒"
                name.contains("ананас", ignoreCase = true) -> "🍍"
                name.contains("киви", ignoreCase = true) -> "🥝"
                name.contains("манго", ignoreCase = true) -> "🥭"
                name.contains("кокос", ignoreCase = true) -> "🥥"
                name.contains("малин", ignoreCase = true) -> "🫐"
                name.contains("черник", ignoreCase = true) -> "🫐"
                name.contains("слив", ignoreCase = true) -> "🍑"
                
                // Молочные продукты
                name.contains("молоко", ignoreCase = true) -> "🥛"
                name.contains("сыр", ignoreCase = true) -> "🧀"
                name.contains("масло", ignoreCase = true) && name.contains("сливочн", ignoreCase = true) -> "🧈"
                name.contains("йогурт", ignoreCase = true) -> "🥛"
                name.contains("сметан", ignoreCase = true) -> "🥛"
                name.contains("творог", ignoreCase = true) -> "🧀"
                name.contains("кефир", ignoreCase = true) -> "🥛"
                
                // Яйца и мясо
                name.contains("яйц", ignoreCase = true) -> "🥚"
                name.contains("мясо", ignoreCase = true) || name.contains("говяд", ignoreCase = true) -> "🥩"
                name.contains("свинин", ignoreCase = true) -> "🥓"
                name.contains("курица", ignoreCase = true) || name.contains("курин", ignoreCase = true) -> "🍗"
                name.contains("бекон", ignoreCase = true) -> "🥓"
                name.contains("колбас", ignoreCase = true) || name.contains("сосиск", ignoreCase = true) -> "🌭"
                name.contains("ветчин", ignoreCase = true) -> "🥓"
                
                // Рыба и морепродукты
                name.contains("рыб", ignoreCase = true) -> "🐟"
                name.contains("креветк", ignoreCase = true) -> "🦐"
                name.contains("краб", ignoreCase = true) -> "🦀"
                name.contains("лосось", ignoreCase = true) || name.contains("сёмг", ignoreCase = true) -> "🐟"
                name.contains("тунец", ignoreCase = true) -> "🐟"
                name.contains("кальмар", ignoreCase = true) -> "🦑"
                name.contains("мидии", ignoreCase = true) -> "🦪"
                
                // Хлеб и выпечка
                name.contains("хлеб", ignoreCase = true) -> "🍞"
                name.contains("батон", ignoreCase = true) -> "🥖"
                name.contains("булк", ignoreCase = true) -> "🥐"
                name.contains("круассан", ignoreCase = true) -> "🥐"
                name.contains("пирог", ignoreCase = true) -> "🥧"
                name.contains("торт", ignoreCase = true) -> "🎂"
                name.contains("печень", ignoreCase = true) -> "🍪"
                name.contains("пончик", ignoreCase = true) -> "🍩"
                name.contains("кекс", ignoreCase = true) -> "🧁"
                
                // Крупы и макароны
                name.contains("рис", ignoreCase = true) -> "🍚"
                name.contains("макарон", ignoreCase = true) || name.contains("паста", ignoreCase = true) -> "🍝"
                name.contains("спагетти", ignoreCase = true) -> "🍝"
                name.contains("гречк", ignoreCase = true) -> "🌾"
                name.contains("овсянк", ignoreCase = true) || name.contains("овёс", ignoreCase = true) -> "🥣"
                name.contains("мюсли", ignoreCase = true) -> "🥣"
                
                // Орехи и семена
                name.contains("орех", ignoreCase = true) || name.contains("арахис", ignoreCase = true) -> "🥜"
                name.contains("миндаль", ignoreCase = true) -> "🥜"
                name.contains("фундук", ignoreCase = true) -> "🌰"
                name.contains("каштан", ignoreCase = true) -> "🌰"
                
                // Сладости
                name.contains("шоколад", ignoreCase = true) -> "🍫"
                name.contains("конфет", ignoreCase = true) -> "🍬"
                name.contains("мёд", ignoreCase = true) || name.contains("мед", ignoreCase = true) -> "🍯"
                name.contains("варень", ignoreCase = true) || name.contains("джем", ignoreCase = true) -> "🍯"
                name.contains("мороженое", ignoreCase = true) -> "🍦"
                
                // Напитки
                name.contains("сок", ignoreCase = true) -> "🧃"
                name.contains("вода", ignoreCase = true) -> "💧"
                name.contains("чай", ignoreCase = true) -> "🍵"
                name.contains("кофе", ignoreCase = true) -> "☕"
                name.contains("вино", ignoreCase = true) -> "🍷"
                name.contains("пиво", ignoreCase = true) -> "🍺"
                
                // Специи и приправы
                name.contains("соль", ignoreCase = true) -> "🧂"
                name.contains("перец", ignoreCase = true) && name.contains("молот", ignoreCase = true) -> "🧂"
                name.contains("соус", ignoreCase = true) -> "🥫"
                name.contains("кетчуп", ignoreCase = true) -> "🥫"
                name.contains("майонез", ignoreCase = true) -> "🥫"
                name.contains("горчиц", ignoreCase = true) -> "🥫"
                
                // Консервы и готовые продукты
                name.contains("консерв", ignoreCase = true) -> "🥫"
                name.contains("тушёнк", ignoreCase = true) || name.contains("тушенк", ignoreCase = true) -> "🥫"
                name.contains("пицц", ignoreCase = true) -> "🍕"
                name.contains("бургер", ignoreCase = true) || name.contains("гамбургер", ignoreCase = true) -> "🍔"
                name.contains("сэндвич", ignoreCase = true) || name.contains("бутерброд", ignoreCase = true) -> "🥪"
                name.contains("тако", ignoreCase = true) -> "🌮"
                name.contains("буррито", ignoreCase = true) -> "🌯"
                name.contains("суши", ignoreCase = true) || name.contains("роллы", ignoreCase = true) -> "🍣"
                
                // Грибы
                name.contains("гриб", ignoreCase = true) || name.contains("шампиньон", ignoreCase = true) -> "🍄"
                
                // Бобовые
                name.contains("горох", ignoreCase = true) -> "🫛"
                name.contains("фасоль", ignoreCase = true) -> "🫘"
                name.contains("чечевиц", ignoreCase = true) -> "🫘"
                
                // Прочее
                name.contains("попкорн", ignoreCase = true) -> "🍿"
                name.contains("чипс", ignoreCase = true) -> "🥔"
                
                // По умолчанию
                else -> "🥘"
            }
        }
    }
    
    class DiffCallback : DiffUtil.ItemCallback<FridgeItemEntity>() {
        override fun areItemsTheSame(oldItem: FridgeItemEntity, newItem: FridgeItemEntity) =
            oldItem.id == newItem.id
        
        override fun areContentsTheSame(oldItem: FridgeItemEntity, newItem: FridgeItemEntity) =
            oldItem == newItem
    }
}
