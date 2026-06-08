package com.example.diplom.ui.mealplan

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.diplom.R
import com.example.diplom.databinding.ItemShoppingCategoryBinding
import com.example.diplom.databinding.ItemShoppingMissingHeaderBinding
import com.example.diplom.databinding.ItemShoppingMissingProductBinding
import com.example.diplom.databinding.ItemShoppingProductBinding

sealed class ShoppingListRow {
    data class Category(
        val name: String,
        val itemCount: Int
    ) : ShoppingListRow()

    data class Product(
        val name: String,
        val amount: String,
        val urgent: Boolean
    ) : ShoppingListRow()

    data class MissingHeader(val count: Int) : ShoppingListRow()

    data class MissingProduct(
        val name: String,
        val amount: String,
        val reason: String
    ) : ShoppingListRow()

    data object Empty : ShoppingListRow()
}

object ShoppingListUi {

    fun buildRows(
        categories: List<com.example.diplom.data.gigachat.ShoppingCategory>?,
        missing: List<com.example.diplom.data.gigachat.MissingIngredient>
    ): List<ShoppingListRow> {
        val rows = mutableListOf<ShoppingListRow>()
        if (categories.isNullOrEmpty()) {
            rows.add(ShoppingListRow.Empty)
        } else {
            categories.forEach { category ->
                rows.add(
                    ShoppingListRow.Category(
                        name = category.name,
                        itemCount = category.items.size
                    )
                )
                category.items.forEach { item ->
                    rows.add(
                        ShoppingListRow.Product(
                            name = item.name,
                            amount = item.amount,
                            urgent = item.urgent
                        )
                    )
                }
            }
        }
        if (missing.isNotEmpty()) {
            rows.add(ShoppingListRow.MissingHeader(missing.size))
            missing.forEach { item ->
                rows.add(
                    ShoppingListRow.MissingProduct(
                        name = item.name,
                        amount = item.amount,
                        reason = item.reason
                    )
                )
            }
        }
        return rows
    }

    fun formatShareText(
        categories: List<com.example.diplom.data.gigachat.ShoppingCategory>?,
        missing: List<com.example.diplom.data.gigachat.MissingIngredient>
    ): String = buildString {
        appendLine("Список покупок")
        appendLine()
        if (categories.isNullOrEmpty()) {
            appendLine("(Список покупок не сформирован)")
        } else {
            categories.forEach { category ->
                appendLine("${category.name}:")
                category.items.forEach { item ->
                    val urgent = if (item.urgent) " !" else ""
                    appendLine("  • ${item.name} — ${item.amount}$urgent")
                }
                appendLine()
            }
        }
        if (missing.isNotEmpty()) {
            appendLine("Не хватает в холодильнике:")
            missing.forEach { item ->
                appendLine("  • ${item.name} (${item.amount}) — ${item.reason}")
            }
        }
    }

    fun totalProductCount(categories: List<com.example.diplom.data.gigachat.ShoppingCategory>?): Int =
        categories?.sumOf { it.items.size } ?: 0
}

class ShoppingListAdapter :
    ListAdapter<ShoppingListRow, RecyclerView.ViewHolder>(ShoppingListDiffCallback()) {

    companion object {
        private const val TYPE_CATEGORY = 0
        private const val TYPE_PRODUCT = 1
        private const val TYPE_MISSING_HEADER = 2
        private const val TYPE_MISSING_PRODUCT = 3
        private const val TYPE_EMPTY = 4
    }

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is ShoppingListRow.Category -> TYPE_CATEGORY
        is ShoppingListRow.Product -> TYPE_PRODUCT
        is ShoppingListRow.MissingHeader -> TYPE_MISSING_HEADER
        is ShoppingListRow.MissingProduct -> TYPE_MISSING_PRODUCT
        ShoppingListRow.Empty -> TYPE_EMPTY
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_CATEGORY -> CategoryViewHolder(
                ItemShoppingCategoryBinding.inflate(inflater, parent, false)
            )
            TYPE_PRODUCT -> ProductViewHolder(
                ItemShoppingProductBinding.inflate(inflater, parent, false)
            )
            TYPE_MISSING_HEADER -> MissingHeaderViewHolder(
                ItemShoppingMissingHeaderBinding.inflate(inflater, parent, false)
            )
            TYPE_MISSING_PRODUCT -> MissingProductViewHolder(
                ItemShoppingMissingProductBinding.inflate(inflater, parent, false)
            )
            else -> EmptyViewHolder(
                inflater.inflate(R.layout.item_shopping_empty, parent, false)
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is ShoppingListRow.Category -> (holder as CategoryViewHolder).bind(row)
            is ShoppingListRow.Product -> (holder as ProductViewHolder).bind(row)
            is ShoppingListRow.MissingHeader -> (holder as MissingHeaderViewHolder).bind(row)
            is ShoppingListRow.MissingProduct -> (holder as MissingProductViewHolder).bind(row)
            ShoppingListRow.Empty -> Unit
        }
    }

    private class CategoryViewHolder(
        private val binding: ItemShoppingCategoryBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(row: ShoppingListRow.Category) {
            binding.tvCategoryName.text = row.name
            binding.tvCategoryCount.text = row.itemCount.toString()
            // Иконка больше не используется - заменена на простой индикатор
        }
    }

    private class ProductViewHolder(
        private val binding: ItemShoppingProductBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(row: ShoppingListRow.Product) {
            binding.tvProductName.text = row.name
            binding.tvProductAmount.text = row.amount
            binding.ivUrgent.visibility = if (row.urgent) View.VISIBLE else View.GONE
        }
    }

    private class MissingHeaderViewHolder(
        private val binding: ItemShoppingMissingHeaderBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(row: ShoppingListRow.MissingHeader) {
            binding.tvMissingHeader.text =
                "Не хватает в холодильнике (${row.count})"
        }
    }

    private class MissingProductViewHolder(
        private val binding: ItemShoppingMissingProductBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(row: ShoppingListRow.MissingProduct) {
            binding.tvMissingName.text = "${row.name} — ${row.amount}"
            binding.tvMissingReason.text = row.reason
        }
    }

    private class EmptyViewHolder(view: View) : RecyclerView.ViewHolder(view)

    private class ShoppingListDiffCallback : DiffUtil.ItemCallback<ShoppingListRow>() {
        override fun areItemsTheSame(oldItem: ShoppingListRow, newItem: ShoppingListRow): Boolean =
            oldItem == newItem

        override fun areContentsTheSame(oldItem: ShoppingListRow, newItem: ShoppingListRow): Boolean =
            oldItem == newItem
    }
}
