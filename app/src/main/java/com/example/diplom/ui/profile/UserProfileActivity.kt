package com.example.diplom.ui.profile

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.diplom.R
import com.example.diplom.data.local.AppDatabase
import com.example.diplom.data.repository.PostRepository
import com.example.diplom.data.repository.ProfileRepository
import com.example.diplom.databinding.ActivityUserProfileBinding
import com.example.diplom.ui.feed.SocialPostAdapter
import com.example.diplom.ui.recipe.RecipeResultActivity
import com.google.android.material.snackbar.Snackbar
import com.google.gson.Gson
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class UserProfileActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityUserProfileBinding
    private lateinit var profileRepository: ProfileRepository
    private lateinit var postRepository: PostRepository
    private lateinit var adapter: SocialPostAdapter
    
    private var targetUserId: String = ""
    private var isFollowing: Boolean = false
    
    private val currentUserId: String
        get() {
            val sharedPref = getSharedPreferences("auth", 0)
            return sharedPref.getString("user_id", null) ?: "guest"
        }
    
    companion object {
        private const val TAG = "UserProfileActivity"
        const val EXTRA_USER_ID = "user_id"
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUserProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        targetUserId = intent.getStringExtra(EXTRA_USER_ID) ?: run {
            finish()
            return
        }
        
        // Инициализация репозиториев
        profileRepository = ProfileRepository(this)
        val database = AppDatabase.getDatabase(this)
        postRepository = PostRepository(database.postDao(), database.followDao(), database.likeDao())
        
        setupToolbar()
        setupRecyclerView()
        
        // Скрываем кнопку подписки если это свой профиль
        if (targetUserId == currentUserId) {
            binding.btnFollow.visibility = View.GONE
        } else {
            binding.btnFollow.visibility = View.VISIBLE
            binding.btnFollow.setOnClickListener {
                toggleFollow()
            }
        }
        
        loadProfile()
        loadUserPosts()
        
        // Загружаем статус подписки только если это не свой профиль
        if (targetUserId != currentUserId) {
            checkFollowStatus()
        } else {
            // Для своего профиля просто загружаем статистику
            loadOwnProfileStats()
        }
    }
    
    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }
    
    private fun setupRecyclerView() {
        adapter = SocialPostAdapter(
            onPostClick = { post -> openPostDetail(post) },
            onLikeClick = { post -> toggleLike(post) },
            onAuthorClick = { /* Уже на странице автора */ },
            onFollowClick = { toggleFollow() },
            currentUserId = currentUserId
        )
        
        binding.rvUserPosts.apply {
            layoutManager = LinearLayoutManager(this@UserProfileActivity)
            adapter = this@UserProfileActivity.adapter
        }
    }
    
    private fun loadProfile() {
        binding.progressBar.visibility = View.VISIBLE
        
        lifecycleScope.launch {
            val result = profileRepository.getProfileById(targetUserId)
            
            binding.progressBar.visibility = View.GONE
            
            result.onSuccess { profile ->
                binding.tvName.text = profile.name ?: "Пользователь"
                
                // Показываем инициалы
                val initials = profile.name?.firstOrNull()?.uppercase() ?: "?"
                binding.tvInitials.text = initials
                binding.tvInitials.visibility = View.VISIBLE
                
                // Био
                if (!profile.bio.isNullOrEmpty()) {
                    binding.tvBio.text = profile.bio
                    binding.tvBio.visibility = View.VISIBLE
                } else {
                    binding.tvBio.visibility = View.GONE
                }
                
                // Диетические предпочтения
                if (!profile.dietaryPreferences.isNullOrEmpty()) {
                    binding.chipGroupDiet.removeAllViews()
                    profile.dietaryPreferences.forEach { pref ->
                        val chip = com.google.android.material.chip.Chip(this@UserProfileActivity)
                        chip.text = pref
                        chip.isClickable = false
                        chip.setChipBackgroundColorResource(android.R.color.transparent)
                        chip.setChipStrokeColorResource(R.color.primary_accent)
                        chip.chipStrokeWidth = 2f
                        chip.setTextColor(getColor(R.color.primary_accent))
                        chip.textSize = 11f
                        binding.chipGroupDiet.addView(chip)
                    }
                    binding.chipGroupDiet.visibility = View.VISIBLE
                } else {
                    binding.chipGroupDiet.visibility = View.GONE
                }
            }.onFailure { error ->
                Log.e(TAG, "Ошибка загрузки профиля", error)
                Snackbar.make(binding.root, "Ошибка загрузки профиля", Snackbar.LENGTH_SHORT).show()
            }
        }
    }
    
    private fun loadUserPosts() {
        lifecycleScope.launch {
            postRepository.getPostsByAuthorWithLikeStatus(targetUserId, currentUserId).collect { posts ->
                if (posts.isEmpty()) {
                    binding.layoutEmptyState.visibility = View.VISIBLE
                    binding.rvUserPosts.visibility = View.GONE
                } else {
                    binding.layoutEmptyState.visibility = View.GONE
                    binding.rvUserPosts.visibility = View.VISIBLE
                    adapter.submitList(posts)
                }
                
                // Обновляем счетчик рецептов
                binding.tvRecipesCount.text = posts.size.toString()
            }
        }
    }
    
    private fun checkFollowStatus() {
        lifecycleScope.launch {
            isFollowing = postRepository.isFollowing(currentUserId, targetUserId).first()
            updateFollowButton()
            
            // Загружаем статистику подписок
            val followersCount = postRepository.getFollowersCount(targetUserId).first()
            val followingCount = postRepository.getFollowingCount(targetUserId).first()
            
            binding.tvFollowersCount.text = followersCount.toString()
            binding.tvFollowingCount.text = followingCount.toString()
        }
    }
    
    private fun loadOwnProfileStats() {
        lifecycleScope.launch {
            // Загружаем статистику для своего профиля
            val followersCount = postRepository.getFollowersCount(targetUserId).first()
            val followingCount = postRepository.getFollowingCount(targetUserId).first()
            
            binding.tvFollowersCount.text = followersCount.toString()
            binding.tvFollowingCount.text = followingCount.toString()
        }
    }
    
    private fun updateFollowButton() {
        if (isFollowing) {
            binding.btnFollow.text = "Отписаться"
            binding.btnFollow.setBackgroundColor(getColor(R.color.gray_200))
            binding.btnFollow.setTextColor(getColor(R.color.text_primary))
        } else {
            binding.btnFollow.text = "Подписаться"
            binding.btnFollow.setBackgroundColor(getColor(R.color.primary_accent))
            binding.btnFollow.setTextColor(getColor(android.R.color.white))
        }
    }
    
    private fun toggleFollow() {
        lifecycleScope.launch {
            val result = postRepository.toggleFollow(currentUserId, targetUserId)
            result.onSuccess { nowFollowing ->
                isFollowing = nowFollowing
                updateFollowButton()
                
                val message = if (nowFollowing) {
                    "Вы подписались"
                } else {
                    "Вы отписались"
                }
                Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT).show()
                
                // Обновляем счетчики подписчиков и подписок
                val followersCount = postRepository.getFollowersCount(targetUserId).first()
                val followingCount = postRepository.getFollowingCount(targetUserId).first()
                
                binding.tvFollowersCount.text = followersCount.toString()
                binding.tvFollowingCount.text = followingCount.toString()
            }
        }
    }
    
    private fun openPostDetail(post: com.example.diplom.data.local.entity.PostEntity) {
        val gson = Gson()
        val ingredientsList: List<String> = try {
            post.recipeIngredients?.let { 
                gson.fromJson(it, Array<String>::class.java).toList() 
            } ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
        
        val stepsList: List<String> = try {
            post.recipeSteps?.let { 
                gson.fromJson(it, Array<String>::class.java).toList() 
            } ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
        
        val ingredients: List<com.example.diplom.data.gigachat.RecipeIngredient> = ingredientsList.map { ingredientStr ->
            val parts = ingredientStr.split(" - ")
            com.example.diplom.data.gigachat.RecipeIngredient(
                name = parts.getOrNull(0) ?: ingredientStr,
                amount = parts.getOrNull(1) ?: "",
                inFridge = false
            )
        }
        
        val recipe = com.example.diplom.data.gigachat.Recipe(
            title = post.recipeTitle,
            description = post.recipeDescription,
            cookTime = 30,
            servings = 2,
            cuisine = "Европейская",
            mealType = "Обед",
            tags = emptyList(),
            ingredients = ingredients,
            steps = stepsList,
            imageUrl = post.recipeImageUrl
        )
        
        val recipeJson = Gson().toJson(recipe)
        val intent = Intent(this, RecipeResultActivity::class.java).apply {
            putExtra("recipe_json", recipeJson)
            putExtra("is_from_feed", true)
        }
        startActivity(intent)
    }
    
    private fun toggleLike(post: com.example.diplom.data.local.entity.PostEntity) {
        lifecycleScope.launch {
            postRepository.toggleLike(post.id, currentUserId, post.likesCount, post.isLiked)
        }
    }
}
