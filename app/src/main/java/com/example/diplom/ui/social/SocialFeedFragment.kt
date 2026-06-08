package com.example.diplom.ui.social

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.diplom.data.local.AppDatabase
import com.example.diplom.data.local.entity.PostEntity
import com.example.diplom.data.repository.PostRepository
import com.example.diplom.databinding.FragmentSocialFeedBinding
import com.example.diplom.ui.feed.SocialPostAdapter
import com.example.diplom.ui.recipe.RecipeResultActivity
import com.google.android.material.snackbar.Snackbar
import com.google.gson.Gson
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class SocialFeedFragment : Fragment() {
    
    private var _binding: FragmentSocialFeedBinding? = null
    private val binding get() = _binding!!
    
    private lateinit var postRepository: PostRepository
    private lateinit var adapter: SocialPostAdapter
    private var isDataLoaded = false // Флаг для предотвращения повторной загрузки
    
    private val currentUserId: String
        get() {
            val sharedPref = requireContext().getSharedPreferences("auth", 0)
            return sharedPref.getString("user_id", null) ?: "guest"
        }
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSocialFeedBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        // Инициализация репозитория
        val database = AppDatabase.getDatabase(requireContext())
        postRepository = PostRepository(database.postDao(), database.followDao(), database.likeDao())
        
        setupRecyclerView()
        setupFab()
        
        // Загружаем данные только если они ещё не загружены
        if (!isDataLoaded) {
            observePosts()
            isDataLoaded = true
        }
    }
    
    private fun setupRecyclerView() {
        adapter = SocialPostAdapter(
            onPostClick = { post -> openPostDetail(post) },
            onLikeClick = { post -> toggleLike(post) },
            onAuthorClick = { post -> openAuthorProfile(post) },
            onFollowClick = { post -> toggleFollow(post) },
            currentUserId = currentUserId
        )
        
        binding.rvPosts.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@SocialFeedFragment.adapter
        }
    }
    
    private fun setupFab() {
        binding.fabCreatePost.setOnClickListener {
            // Открываем экран создания поста
            val intent = Intent(requireContext(), com.example.diplom.ui.post.CreatePostActivity::class.java)
            startActivity(intent)
        }
    }
    
    private fun observePosts() {
        viewLifecycleOwner.lifecycleScope.launch {
            postRepository.getAllPostsWithLikeStatus(currentUserId).collectLatest { posts ->
                if (posts.isEmpty()) {
                    binding.layoutEmptyState.visibility = View.VISIBLE
                    binding.rvPosts.visibility = View.GONE
                } else {
                    binding.layoutEmptyState.visibility = View.GONE
                    binding.rvPosts.visibility = View.VISIBLE
                    adapter.submitList(posts)
                }
            }
        }
    }
    
    // Публичный метод для принудительного обновления данных
    fun refreshData() {
        isDataLoaded = false
        observePosts()
        isDataLoaded = true
    }
    
    private fun openPostDetail(post: PostEntity) {
        // Парсим ингредиенты и шаги из JSON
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
        
        // Конвертируем строки ингредиентов в объекты RecipeIngredient
        val ingredients: List<com.example.diplom.data.gigachat.RecipeIngredient> = ingredientsList.map { ingredientStr ->
            val parts = ingredientStr.split(" - ")
            com.example.diplom.data.gigachat.RecipeIngredient(
                name = parts.getOrNull(0) ?: ingredientStr,
                amount = parts.getOrNull(1) ?: "",
                inFridge = false
            )
        }
        
        // Открываем детальный просмотр рецепта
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
        val intent = Intent(requireContext(), RecipeResultActivity::class.java).apply {
            putExtra("recipe_json", recipeJson)
            putExtra("is_from_feed", true)
        }
        startActivity(intent)
    }
    
    private fun toggleLike(post: PostEntity) {
        viewLifecycleOwner.lifecycleScope.launch {
            postRepository.toggleLike(post.id, currentUserId, post.likesCount, post.isLiked)
        }
    }
    
    private fun openAuthorProfile(post: PostEntity) {
        val intent = Intent(requireContext(), com.example.diplom.ui.profile.UserProfileActivity::class.java)
        intent.putExtra(com.example.diplom.ui.profile.UserProfileActivity.EXTRA_USER_ID, post.authorId)
        startActivity(intent)
    }
    
    private fun toggleFollow(post: PostEntity) {
        viewLifecycleOwner.lifecycleScope.launch {
            val result = postRepository.toggleFollow(currentUserId, post.authorId)
            result.onSuccess { isNowFollowing ->
                val message = if (isNowFollowing) {
                    "Вы подписались на ${post.authorName}"
                } else {
                    "Вы отписались от ${post.authorName}"
                }
                Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT).show()
                
                // Обновляем список постов чтобы обновить статус кнопки подписки
                refreshData()
            }
        }
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
