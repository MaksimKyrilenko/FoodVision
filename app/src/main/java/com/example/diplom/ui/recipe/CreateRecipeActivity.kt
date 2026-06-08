package com.example.diplom.ui.recipe

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.diplom.R
import com.example.diplom.data.local.AppDatabase
import com.example.diplom.data.local.entity.PostEntity
import com.example.diplom.data.repository.PostRepository
import com.example.diplom.databinding.ActivityCreateRecipeBinding
import com.google.android.material.chip.Chip
import com.google.android.material.snackbar.Snackbar
import com.google.gson.Gson
import kotlinx.coroutines.launch

class CreateRecipeActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityCreateRecipeBinding
    private var selectedImageUrl: String? = null
    private var isFromCreatePost = false
    private val ingredientViews = mutableListOf<View>()
    private val stepViews = mutableListOf<View>()
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCreateRecipeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        isFromCreatePost = intent.getBooleanExtra("from_create_post", false)
        
        setupToolbar()
        setupImagePicker()
        setupIngredients()
        setupSteps()
        setupPublishButton()
        
        // Добавляем первый ингредиент и шаг по умолчанию
        addIngredientField()
        addStepField()
    }
    
    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }
    
    private fun setupImagePicker() {
        binding.cvImagePicker.setOnClickListener {
            // Если есть название рецепта, используем его для поиска
            val recipeTitle = binding.etTitle.text?.toString()?.trim()
            if (!recipeTitle.isNullOrEmpty()) {
                loadContextualFoodImage(recipeTitle)
            } else {
                Snackbar.make(
                    binding.root, 
                    "Сначала введите название рецепта для подбора подходящего изображения", 
                    Snackbar.LENGTH_SHORT
                ).show()
            }
        }
    }
    
    private fun loadContextualFoodImage(recipeTitle: String) {
        lifecycleScope.launch {
            try {
                // Используем Foodish API - быстрый и надежный
                val foodishResponse = com.example.diplom.data.foodish.FoodishClient.api.getRandomFoodImage()
                selectedImageUrl = foodishResponse.image
                
                binding.ivRecipeImage.visibility = View.VISIBLE
                binding.layoutAddPhoto.visibility = View.GONE
                
                Glide.with(this@CreateRecipeActivity)
                    .load(selectedImageUrl)
                    .placeholder(R.drawable.placeholder_food)
                    .centerCrop()
                    .into(binding.ivRecipeImage)
                
            } catch (e: Exception) {
                Snackbar.make(binding.root, "Ошибка загрузки изображения: ${e.message}", Snackbar.LENGTH_SHORT).show()
            }
        }
    }
    
    /**
     * Формирует поисковый запрос для Unsplash
     */
    private fun buildFoodSearchQuery(recipeTitle: String): String {
        val dishTypes = mapOf(
            "салат" to "salad",
            "суп" to "soup",
            "борщ" to "soup",
            "каша" to "oatmeal breakfast",
            "пюре" to "mashed",
            "смузи" to "smoothie bowl",
            "коктейль" to "drink",
            "напиток" to "drink",
            "десерт" to "dessert",
            "торт" to "cake dessert",
            "пирог" to "pie",
            "блины" to "pancakes",
            "оладьи" to "pancakes",
            "сырники" to "pancakes",
            "запеканка" to "casserole",
            "рагу" to "stew",
            "жаркое" to "roast",
            "котлеты" to "meatballs",
            "шашлык" to "kebab grill",
            "плов" to "rice pilaf",
            "паста" to "pasta",
            "спагетти" to "pasta spaghetti",
            "пицца" to "pizza",
            "бургер" to "burger",
            "сэндвич" to "sandwich",
            "тост" to "toast",
            "омлет" to "omelette",
            "яичница" to "eggs breakfast"
        )
        
        val ingredients = mapOf(
            "помидор" to "tomato",
            "помидоры" to "tomato",
            "томатный" to "tomato",
            "огурец" to "cucumber",
            "картофель" to "potato",
            "картошка" to "potato",
            "морковь" to "carrot",
            "капуста" to "cabbage",
            "лук" to "onion",
            "луковый" to "onion",
            "чеснок" to "garlic",
            "перец" to "pepper",
            "баклажан" to "eggplant",
            "кабачок" to "zucchini",
            "тыква" to "pumpkin",
            "свекла" to "beet",
            "курица" to "chicken",
            "куриный" to "chicken",
            "говядина" to "beef",
            "свинина" to "pork",
            "рыба" to "fish",
            "лосось" to "salmon",
            "креветки" to "shrimp",
            "яйцо" to "egg",
            "яйца" to "egg",
            "яблоко" to "apple",
            "яблочный" to "apple",
            "банан" to "banana",
            "лимон" to "lemon",
            "лимонный" to "lemon",
            "апельсин" to "orange",
            "клубника" to "strawberry",
            "малина" to "raspberry",
            "черника" to "blueberry",
            "шоколад" to "chocolate",
            "шоколадный" to "chocolate",
            "сыр" to "cheese",
            "сырный" to "cheese",
            "грибы" to "mushroom",
            "грибной" to "mushroom",
            "мед" to "honey",
            "орехи" to "nuts",
            "ореховый" to "nuts"
        )
        
        val words = recipeTitle.lowercase().split(" ", "-")
        val translatedParts = mutableListOf<String>()
        
        // Ищем тип блюда
        var foundDish = false
        for (word in words) {
            if (!foundDish) {
                dishTypes[word]?.let { 
                    translatedParts.add(it)
                    foundDish = true
                }
            }
        }
        
        // Ищем ингредиенты (максимум 1 для более точного поиска)
        var ingredientCount = 0
        for (word in words) {
            if (ingredientCount >= 1) break
            ingredients[word]?.let {
                translatedParts.add(it)
                ingredientCount++
            }
        }
        
        // Формируем финальный запрос - ВСЕГДА с едой
        return if (translatedParts.isNotEmpty()) {
            translatedParts.joinToString(" ")
        } else {
            "meal dish"
        }
    }
    
    private fun setupIngredients() {
        binding.btnAddIngredient.setOnClickListener {
            addIngredientField()
        }
    }
    
    private fun addIngredientField() {
        val ingredientView = LayoutInflater.from(this)
            .inflate(R.layout.item_ingredient_input, binding.llIngredients, false)
        
        val deleteButton = ingredientView.findViewById<View>(R.id.ivDelete)
        deleteButton.setOnClickListener {
            binding.llIngredients.removeView(ingredientView)
            ingredientViews.remove(ingredientView)
        }
        
        binding.llIngredients.addView(ingredientView)
        ingredientViews.add(ingredientView)
    }
    
    private fun setupSteps() {
        binding.btnAddStep.setOnClickListener {
            addStepField()
        }
    }
    
    private fun addStepField() {
        val stepView = LayoutInflater.from(this)
            .inflate(R.layout.item_step_input, binding.llSteps, false)
        
        val stepNumber = stepView.findViewById<android.widget.TextView>(R.id.tvStepNumber)
        stepNumber.text = (stepViews.size + 1).toString()
        
        val deleteButton = stepView.findViewById<View>(R.id.ivDelete)
        deleteButton.setOnClickListener {
            binding.llSteps.removeView(stepView)
            stepViews.remove(stepView)
            updateStepNumbers()
        }
        
        binding.llSteps.addView(stepView)
        stepViews.add(stepView)
    }
    
    private fun updateStepNumbers() {
        stepViews.forEachIndexed { index, view ->
            val stepNumber = view.findViewById<android.widget.TextView>(R.id.tvStepNumber)
            stepNumber.text = (index + 1).toString()
        }
    }
    
    private fun getIngredients(): List<Pair<String, String>> {
        val ingredients = mutableListOf<Pair<String, String>>()
        ingredientViews.forEach { view ->
            val name = view.findViewById<EditText>(R.id.etIngredientName).text.toString().trim()
            val amount = view.findViewById<EditText>(R.id.etIngredientAmount).text.toString().trim()
            if (name.isNotEmpty()) {
                ingredients.add(Pair(name, amount))
            }
        }
        return ingredients
    }
    
    private fun getSteps(): List<String> {
        val steps = mutableListOf<String>()
        stepViews.forEach { view ->
            val text = view.findViewById<EditText>(R.id.etStepText).text.toString().trim()
            if (text.isNotEmpty()) {
                steps.add(text)
            }
        }
        return steps
    }
    
    private fun getSelectedTags(): List<String> {
        val tags = mutableListOf<String>()
        if (binding.chipEasy.isChecked) tags.add("Легко")
        if (binding.chipFast.isChecked) tags.add("Быстро")
        if (binding.chipVegetarian.isChecked) tags.add("Вегетарианское")
        if (binding.chipGlutenFree.isChecked) tags.add("Без глютена")
        return tags
    }
    
    private fun setupPublishButton() {
        binding.btnPublish.text = if (isFromCreatePost) "Готово" else "Опубликовать рецепт"
        binding.btnPublish.setOnClickListener {
            if (isFromCreatePost) {
                saveAndReturnRecipe()
            } else {
                publishRecipe()
            }
        }
    }

    
    private fun saveAndReturnRecipe() {
        val title = binding.etTitle.text?.toString()?.trim()
        val description = binding.etDescription.text?.toString()?.trim()
        val cookTime = binding.etCookTime.text?.toString()?.toIntOrNull() ?: 30
        val servings = binding.etServings.text?.toString()?.toIntOrNull() ?: 2
        val cuisine = binding.etCuisine.text?.toString()?.trim() ?: "Домашняя"
        
        val ingredients = getIngredients()
        val steps = getSteps()
        val tags = getSelectedTags()
        
        // Валидация
        when {
            title.isNullOrEmpty() -> {
                Snackbar.make(binding.root, "Введите название рецепта", Snackbar.LENGTH_SHORT).show()
                return
            }
            description.isNullOrEmpty() -> {
                Snackbar.make(binding.root, "Введите описание", Snackbar.LENGTH_SHORT).show()
                return
            }
            ingredients.isEmpty() -> {
                Snackbar.make(binding.root, "Добавьте хотя бы один ингредиент", Snackbar.LENGTH_SHORT).show()
                return
            }
            steps.isEmpty() -> {
                Snackbar.make(binding.root, "Добавьте хотя бы один шаг", Snackbar.LENGTH_SHORT).show()
                return
            }
        }
        
        // Создаем объект Recipe
        val ingredientsList = ingredients.map { (name, amount) ->
            com.example.diplom.data.gigachat.RecipeIngredient(
                name = name,
                amount = amount,
                inFridge = false
            )
        }
        
        val recipe = com.example.diplom.data.gigachat.Recipe(
            title = title,
            description = description,
            cookTime = cookTime,
            servings = servings,
            cuisine = cuisine,
            mealType = "Основное блюдо",
            tags = tags,
            ingredients = ingredientsList,
            steps = steps,
            imageUrl = selectedImageUrl
        )
        
        // Возвращаем рецепт
        val recipeJson = Gson().toJson(recipe)
        val resultIntent = android.content.Intent().apply {
            putExtra("recipe_json", recipeJson)
        }
        setResult(android.app.Activity.RESULT_OK, resultIntent)
        finish()
    }
    
    private fun publishRecipe() {
        val title = binding.etTitle.text?.toString()?.trim()
        val description = binding.etDescription.text?.toString()?.trim()
        val cookTime = binding.etCookTime.text?.toString()?.toIntOrNull() ?: 30
        val servings = binding.etServings.text?.toString()?.toIntOrNull() ?: 2
        val cuisine = binding.etCuisine.text?.toString()?.trim() ?: "Домашняя"
        
        val ingredients = getIngredients()
        val steps = getSteps()
        val tags = getSelectedTags()
        
        // Валидация
        when {
            title.isNullOrEmpty() -> {
                Snackbar.make(binding.root, "Введите название рецепта", Snackbar.LENGTH_SHORT).show()
                return
            }
            description.isNullOrEmpty() -> {
                Snackbar.make(binding.root, "Введите описание", Snackbar.LENGTH_SHORT).show()
                return
            }
            ingredients.isEmpty() -> {
                Snackbar.make(binding.root, "Добавьте хотя бы один ингредиент", Snackbar.LENGTH_SHORT).show()
                return
            }
            steps.isEmpty() -> {
                Snackbar.make(binding.root, "Добавьте хотя бы один шаг", Snackbar.LENGTH_SHORT).show()
                return
            }
        }
        
        // Публикуем
        lifecycleScope.launch {
            try {
                val database = AppDatabase.getDatabase(this@CreateRecipeActivity)
                val postRepository = PostRepository(database.postDao(), database.followDao(), database.likeDao())
                
                val sharedPref = getSharedPreferences("auth", 0)
                val currentUserId = sharedPref.getString("user_id", null) ?: "guest"
                
                val profileRepository = com.example.diplom.data.repository.ProfileRepository()
                val profileResult = profileRepository.getCurrentProfile(currentUserId)
                val currentUserName = profileResult.getOrNull()?.name ?: "Пользователь"
                
                showPublishDialog(
                    title = title,
                    description = description,
                    ingredients = ingredients,
                    steps = steps,
                    currentUserId = currentUserId,
                    currentUserName = currentUserName,
                    postRepository = postRepository
                )
            } catch (e: Exception) {
                Snackbar.make(binding.root, "Ошибка: ${e.message}", Snackbar.LENGTH_SHORT).show()
            }
        }
    }
    
    private fun showPublishDialog(
        title: String,
        description: String,
        ingredients: List<Pair<String, String>>,
        steps: List<String>,
        currentUserId: String,
        currentUserName: String,
        postRepository: PostRepository
    ) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_publish_post, null)
        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .create()
        
        val ivPreview = dialogView.findViewById<android.widget.ImageView>(R.id.ivRecipePreview)
        val tvTitle = dialogView.findViewById<android.widget.TextView>(R.id.tvRecipeTitle)
        val tvDescription = dialogView.findViewById<android.widget.TextView>(R.id.tvRecipeDescription)
        val etCaption = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.etCaption)
        val btnCancel = dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnCancel)
        val btnPublish = dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnPublish)
        
        tvTitle.text = title
        tvDescription.text = description
        
        selectedImageUrl?.let { url ->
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
            val caption = etCaption.text?.toString()?.trim() ?: ""
            if (caption.isEmpty()) {
                etCaption.error = "Напишите что-нибудь о рецепте"
                return@setOnClickListener
            }
            
            dialog.dismiss()
            publishPost(
                title = title,
                description = description,
                ingredients = ingredients,
                steps = steps,
                caption = caption,
                currentUserId = currentUserId,
                currentUserName = currentUserName,
                postRepository = postRepository
            )
        }
        
        dialog.show()
    }
    
    private fun publishPost(
        title: String,
        description: String,
        ingredients: List<Pair<String, String>>,
        steps: List<String>,
        caption: String,
        currentUserId: String,
        currentUserName: String,
        postRepository: PostRepository
    ) {
        lifecycleScope.launch {
            try {
                val ingredientsList = ingredients.map { (name, amount) -> "$name - $amount" }
                
                val post = PostEntity(
                    authorId = currentUserId,
                    authorName = currentUserName,
                    authorAvatar = null,
                    recipeId = 0,
                    recipeTitle = title,
                    recipeDescription = description,
                    recipeImageUrl = selectedImageUrl,
                    recipeIngredients = Gson().toJson(ingredientsList),
                    recipeSteps = Gson().toJson(steps),
                    caption = caption,
                    likesCount = 0,
                    isLiked = false,
                    isFollowing = false
                )
                
                val result = postRepository.createPost(post, ingredientsList, steps)
                result.onSuccess {
                    Snackbar.make(binding.root, "Рецепт опубликован!", Snackbar.LENGTH_LONG).show()
                    finish()
                }
                result.onFailure {
                    Snackbar.make(binding.root, "Ошибка публикации", Snackbar.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Snackbar.make(binding.root, "Ошибка: ${e.message}", Snackbar.LENGTH_SHORT).show()
            }
        }
    }
}
