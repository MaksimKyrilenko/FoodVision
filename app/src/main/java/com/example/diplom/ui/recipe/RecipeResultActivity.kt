package com.example.diplom.ui.recipe

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.example.diplom.R
import com.example.diplom.data.gigachat.Recipe
import com.example.diplom.data.local.AppDatabase
import com.example.diplom.data.repository.RecipeRepository
import com.example.diplom.databinding.ActivityRecipeResultBinding
import com.google.android.material.chip.Chip
import com.google.android.material.snackbar.Snackbar
import com.google.gson.Gson
import kotlinx.coroutines.launch

class RecipeResultActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityRecipeResultBinding
    private lateinit var recipe: Recipe
    private lateinit var recipeRepository: RecipeRepository
    private var isSaved = false
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRecipeResultBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // Инициализация репозитория
        val database = AppDatabase.getDatabase(this)
        recipeRepository = RecipeRepository(database.recipeDao())
        
        // Получаем рецепт из Intent
        val recipeJson = intent.getStringExtra("recipe_json")
        if (recipeJson == null) {
            finish()
            return
        }
        
        recipe = Gson().fromJson(recipeJson, Recipe::class.java)
        
        // Проверяем, откуда открыт рецепт
        val isFromFeed = intent.getBooleanExtra("is_from_feed", false)
        val isFromMealPlan = intent.getBooleanExtra("is_from_meal_plan", false)
        
        // Автоматически сохраняем рецепт только если он новый (не из главной и не из плана)
        if (!isFromFeed && !isFromMealPlan) {
            saveRecipeAutomatically()
        }
        
        setupToolbar()
        displayRecipe()
        setupButtons(isFromFeed, isFromMealPlan)
    }
    
    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
        binding.collapsingToolbar.title = ""
        binding.toolbar.title = ""
    }
    
    private fun displayRecipe() {
        binding.tvRecipeTitle.text = recipe.title

        // Описание
        binding.tvDescription.text = recipe.description
        
        // Загружаем изображение
        android.util.Log.d("RecipeResult", "Recipe imageUrl: ${recipe.imageUrl}")
        recipe.imageUrl?.let { url ->
            android.util.Log.d("RecipeResult", "Loading image from: $url")
            loadRecipeImage(url)
        } ?: run {
            android.util.Log.d("RecipeResult", "No imageUrl, using placeholder")
        }
        
        // Мета информация
        binding.tvCookTime.text = "${recipe.cookTime} мин"
        binding.tvServings.text = "${recipe.servings} порций"
        binding.tvCuisine.text = recipe.cuisine
        
        // Теги
        recipe.tags.forEach { tag ->
            val chip = Chip(this).apply {
                text = tag
                isClickable = false
                setChipBackgroundColorResource(R.color.chip_background)
                setTextColor(getColor(R.color.text_primary))
            }
            binding.chipGroupTags.addView(chip)
        }
        
        // Ингредиенты
        recipe.ingredients.forEach { ingredient ->
            val itemView = LayoutInflater.from(this)
                .inflate(R.layout.item_ingredient, binding.llIngredients, false)
            
            val icon = itemView.findViewById<ImageView>(R.id.ivIngredientIcon)
            val name = itemView.findViewById<TextView>(R.id.tvIngredientName)
            val amount = itemView.findViewById<TextView>(R.id.tvIngredientAmount)
            
            icon.setImageResource(
                if (ingredient.inFridge) R.drawable.ic_check_circle 
                else R.drawable.ic_circle_outline
            )
            icon.setColorFilter(
                getColor(if (ingredient.inFridge) R.color.accent else R.color.text_secondary)
            )
            
            name.text = ingredient.name
            amount.text = ingredient.amount
            
            binding.llIngredients.addView(itemView)
        }
        
        // Шаги
        recipe.steps.forEachIndexed { index, step ->
            val itemView = LayoutInflater.from(this)
                .inflate(R.layout.item_recipe_step, binding.llSteps, false)
            
            val stepNumber = itemView.findViewById<TextView>(R.id.tvStepNumber)
            val stepText = itemView.findViewById<TextView>(R.id.tvStepText)
            
            stepNumber.text = (index + 1).toString()
            stepText.text = step
            
            binding.llSteps.addView(itemView)
        }
    }
    
    private fun setupButtons(isFromFeed: Boolean, isFromMealPlan: Boolean = false) {
        // Скрываем кнопку сохранения
        binding.btnSaveRecipe.visibility = View.GONE
        
        // Скрываем кнопки если рецепт из ленты или из плана питания
        if (isFromFeed || isFromMealPlan) {
            binding.btnPublish.visibility = View.GONE
            binding.btnGenerateAnother.visibility = View.GONE
        } else {
            binding.btnPublish.visibility = View.VISIBLE
            binding.btnPublish.setOnClickListener {
                publishRecipe()
            }
            
            binding.btnGenerateAnother.visibility = View.VISIBLE
            binding.btnGenerateAnother.setOnClickListener {
                finish()
            }
        }
    }
    
    private fun publishRecipe() {
        // Показываем диалог для добавления подписи
        val dialogView = layoutInflater.inflate(R.layout.dialog_publish_post, null)
        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .create()
        
        // Настраиваем превью
        val ivPreview = dialogView.findViewById<ImageView>(R.id.ivRecipePreview)
        val tvTitle = dialogView.findViewById<TextView>(R.id.tvRecipeTitle)
        val tvDescription = dialogView.findViewById<TextView>(R.id.tvRecipeDescription)
        val etCaption = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.etCaption)
        val btnCancel = dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnCancel)
        val btnPublish = dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnPublish)
        
        tvTitle.text = recipe.title
        tvDescription.text = recipe.description
        
        recipe.imageUrl?.let { url ->
            Glide.with(this)
                .load(url)
                .placeholder(R.drawable.placeholder_food)
                .centerCrop()
                .into(ivPreview)
        }
        
        btnCancel.setOnClickListener {
            dialog.dismiss()
        }
        
        btnPublish.setOnClickListener {
            val caption = etCaption.text?.toString() ?: ""
            dialog.dismiss()
            publishRecipeToFeed(caption)
        }
        
        dialog.show()
    }
    
    private fun publishRecipeToFeed(caption: String) {
        lifecycleScope.launch {
            try {
                val database = AppDatabase.getDatabase(this@RecipeResultActivity)
                val postRepository = com.example.diplom.data.repository.PostRepository(
                    database.postDao(),
                    database.followDao(),
                    database.likeDao()
                )
                
                // Получаем данные текущего пользователя из SharedPreferences
                val sharedPref = getSharedPreferences("auth", 0)
                val currentUserId = sharedPref.getString("user_id", null) ?: "guest"
                
                // Получаем имя пользователя из профиля
                val profileRepository = com.example.diplom.data.repository.ProfileRepository()
                val profileResult = profileRepository.getCurrentProfile(currentUserId)
                val currentUserName = profileResult.getOrNull()?.name ?: "Пользователь"
                
                // Подготавливаем ингредиенты и шаги
                val ingredientsList = recipe.ingredients.map { "${it.name} - ${it.amount}" }
                val stepsList = recipe.steps
                
                val post = com.example.diplom.data.local.entity.PostEntity(
                    authorId = currentUserId,
                    authorName = currentUserName,
                    authorAvatar = null,
                    recipeId = 0,
                    recipeTitle = recipe.title,
                    recipeDescription = recipe.description,
                    recipeImageUrl = recipe.imageUrl,
                    recipeIngredients = com.google.gson.Gson().toJson(ingredientsList),
                    recipeSteps = com.google.gson.Gson().toJson(stepsList),
                    caption = caption.ifEmpty { "Попробуйте этот рецепт! 😋" },
                    likesCount = 0,
                    isLiked = false,
                    isFollowing = false
                )
                
                val result = postRepository.createPost(post, ingredientsList, stepsList)
                result.onSuccess {
                    Snackbar.make(binding.root, "Рецепт опубликован!", Snackbar.LENGTH_LONG)
                        .setAction("Посмотреть") {
                            // Переключаемся на вкладку ленты
                            finish()
                        }
                        .show()
                    
                    // Скрываем кнопку после публикации
                    binding.btnPublish.visibility = View.GONE
                }
                result.onFailure {
                    Snackbar.make(binding.root, "Ошибка публикации", Snackbar.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Snackbar.make(binding.root, "Ошибка: ${e.message}", Snackbar.LENGTH_SHORT).show()
            }
        }
    }
    
    private fun saveRecipeAutomatically() {
        lifecycleScope.launch {
            val result = recipeRepository.saveRecipe(recipe)
            if (result.isSuccess) {
                android.util.Log.d("RecipeResultActivity", "Recipe saved automatically")
            }
        }
    }
    
    private fun loadRecipeImage(imageUrl: String) {
        Glide.with(this)
            .load(imageUrl)
            .placeholder(R.drawable.placeholder_food)
            .error(R.drawable.placeholder_food)
            .transition(DrawableTransitionOptions.withCrossFade())
            .centerCrop()
            .into(binding.ivRecipeImage)
    }
}
