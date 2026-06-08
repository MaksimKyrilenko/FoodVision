package com.example.diplom.ui.mealplan

import android.content.Intent
import android.view.LayoutInflater
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.diplom.data.gigachat.MealPlan
import com.example.diplom.databinding.BottomSheetShoppingListBinding
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class ShoppingListBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetShoppingListBinding? = null
    private val binding get() = _binding!!

    private val adapter = ShoppingListAdapter()

    override fun onCreateDialog(savedInstanceState: android.os.Bundle?) =
        BottomSheetDialog(requireContext(), com.google.android.material.R.style.ThemeOverlay_Material3_BottomSheetDialog)
            .also { dialog ->
                dialog.setOnShowListener {
                    val bottomSheet = dialog.findViewById<android.view.View>(
                        com.google.android.material.R.id.design_bottom_sheet
                    )
                    bottomSheet?.background = null
                }
            }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: android.view.ViewGroup?,
        savedInstanceState: android.os.Bundle?
    ): android.view.View {
        _binding = BottomSheetShoppingListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: android.view.View, savedInstanceState: android.os.Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val mealPlan = requireArguments().getString(ARG_MEAL_PLAN_JSON)?.let { json ->
            com.google.gson.Gson().fromJson(json, MealPlan::class.java)
        } ?: return dismiss()

        val categories = mealPlan.shoppingList?.categories
        val missing = mealPlan.missingIngredients
        val productCount = ShoppingListUi.totalProductCount(categories)

        binding.tvSheetSubtitle.text = when (productCount) {
            0 -> "Продукты появятся после формирования плана"
            else -> pluralProducts(productCount)
        }

        binding.rvShoppingList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvShoppingList.adapter = adapter
        adapter.submitList(ShoppingListUi.buildRows(categories, missing))

        val shareText = ShoppingListUi.formatShareText(categories, missing)

        binding.btnShareList.setOnClickListener {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
                putExtra(Intent.EXTRA_SUBJECT, "Список покупок")
            }
            startActivity(Intent.createChooser(sendIntent, "Поделиться списком"))
        }

        binding.btnCloseList.setOnClickListener { dismiss() }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun pluralProducts(count: Int): String {
        val mod10 = count % 10
        val mod100 = count % 100
        val word = when {
            mod100 in 11..14 -> "продуктов"
            mod10 == 1 -> "продукт"
            mod10 in 2..4 -> "продукта"
            else -> "продуктов"
        }
        return "$count $word на неделю"
    }

    companion object {
        private const val ARG_MEAL_PLAN_JSON = "meal_plan_json"

        fun newInstance(mealPlan: MealPlan): ShoppingListBottomSheet =
            ShoppingListBottomSheet().apply {
                arguments = android.os.Bundle().apply {
                    putString(ARG_MEAL_PLAN_JSON, com.google.gson.Gson().toJson(mealPlan))
                }
            }
    }
}
