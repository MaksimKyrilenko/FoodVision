package com.example.diplom.ui.post

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.diplom.R
import com.example.diplom.data.gigachat.Recipe
import com.example.diplom.data.local.AppDatabase
import com.example.diplom.data.local.entity.PostEntity
import com.example.diplom.data.repository.PostRepository
import com.example.diplom.databinding.ActivityCreatePostBinding
import com.example.diplom.ui.recipe.CreateRecipeActivity
import com.google.android.material.snackbar.Snackbar
import com.google.gson.Gson
import kotlinx.coroutines.launch

class CreatePostActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityCreatePostBinding
    private var selectedRecipe: Recipe? = null
    
    private val createRecipeLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val recipeJson = result.data?.getStringExtra("recipe_json")
            recipeJson?.let {
                selectedRecipe = Gson().fromJson(it, Recipe::class.java)
                displaySelectedRecipe()
            }
        }
    }
    
    private val selectRecipeLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val recipeJson = result.data?.getStringExtra("recipe_json")
            recipeJson?.let {
                selectedRecipe = Gson().fromJson(it, Recipe::class.java)
                displaySelectedRecipe()
            }
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCreatePostBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setupToolbar()
        setupButtons()
    }
    
    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }
    
    private fun setupButtons() {
        binding.btnCreateRecipe.setOnClickListener {
            val intent = Intent(this, CreateRecipeActivity::class.java)
            intent.putExtra("from_create_post", true)
            createRecipeLauncher.launch(intent)
        }
        
        binding.btnSelectRecipe.setOnClickListener {
            val intent = Intent(this, SelectRecipeActivity::class.java)
            selectRecipeLauncher.launch(intent)
        }
        
        binding.ivRemoveRecipe.setOnClickListener {
            selectedRecipe = null
            binding.cvSelectedRecipe.visibility = View.GONE
            binding.layoutRecipeButtons.visibility = View.VISIBLE
        }
        
        binding.btnPublish.setOnClickListener {
            publishPost()
        }
    }
    
    private fun displaySelectedRecipe() {
        selectedRecipe?.let { recipe ->
            binding.cvSelectedRecipe.visibility = View.VISIBLE
            binding.layoutRecipeButtons.visibility = View.GONE
            
            binding.tvRecipeTitle.text = recipe.title
            binding.tvRecipeDescription.text = recipe.description
            
            recipe.imageUrl?.let { url ->
                Glide.with(this)
                    .load(url)
                    .placeholder(R.drawable.placeholder_food)
                    .centerCrop()
                    .into(binding.ivRecipePreview)
            }
        }
    }
    
    private fun publishPost() {
        val postText = binding.etPostText.text?.toString()?.trim()
        
        // Валидация
        when {
            postText.isNullOrEmpty() -> {
                binding.etPostText.error = "Напишите что-нибудь"
                binding.etPostText.requestFocus()
                return
            }
            selectedRecipe == null -> {
                Snackbar.make(binding.root, "Добавьте рецепт к посту", Snackbar.LENGTH_SHORT).show()
                return
            }
        }
        
        lifecycleScope.launch {
            try {
                val database = AppDatabase.getDatabase(this@CreatePostActivity)
                val postRepository = PostRepository(database.postDao(), database.followDao(), database.likeDao())
                
                // Получаем данные текущего пользователя
                val sharedPref = getSharedPreferences("auth", 0)
                val currentUserId = sharedPref.getString("user_id", null) ?: "guest"
                
                val profileRepository = com.example.diplom.data.repository.ProfileRepository()
                val profileResult = profileRepository.getCurrentProfile(currentUserId)
                val currentUserName = profileResult.getOrNull()?.name ?: "Пользователь"
                
                // Подготавливаем данные рецепта
                val recipe = selectedRecipe!!
                val ingredientsList = recipe.ingredients.map { "${it.name} - ${it.amount}" }
                val stepsList = recipe.steps
                
                val post = PostEntity(
                    authorId = currentUserId,
                    authorName = currentUserName,
                    authorAvatar = null,
                    recipeId = 0,
                    recipeTitle = recipe.title,
                    recipeDescription = recipe.description,
                    recipeImageUrl = recipe.imageUrl,
                    recipeIngredients = Gson().toJson(ingredientsList),
                    recipeSteps = Gson().toJson(stepsList),
                    caption = postText,
                    likesCount = 0,
                    isLiked = false,
                    isFollowing = false
                )
                
                val result = postRepository.createPost(post, ingredientsList, stepsList)
                result.onSuccess {
                    Snackbar.make(binding.root, "Пост опубликован!", Snackbar.LENGTH_LONG).show()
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
