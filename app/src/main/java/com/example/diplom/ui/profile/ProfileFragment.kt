package com.example.diplom.ui.profile

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.diplom.data.local.AppDatabase
import com.example.diplom.databinding.FragmentProfileBinding
import com.example.diplom.ui.auth.SignInActivity
import com.example.diplom.ui.settings.SettingsActivity
import com.example.diplom.ui.fridge.FridgeActivity
import com.example.diplom.ui.mealplan.MealPlanActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.launch

class ProfileFragment : Fragment() {
    
    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    
    // ViewModel на уровне Activity для сохранения данных между переключениями фрагментов
    private val viewModel: ProfileViewModel by lazy {
        ViewModelProvider(requireActivity())[ProfileViewModel::class.java]
    }
    
    private val editProfileLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            // Профиль был обновлен, принудительно обновляем данные
            val sharedPref = requireActivity().getSharedPreferences("auth", 0)
            val userId = sharedPref.getString("user_id", null)
            if (!userId.isNullOrEmpty()) {
                viewModel.loadCurrentProfile(userId, forceRefresh = true)
            }
        }
    }
    
    companion object {
        private const val TAG = "ProfileFragment"
    }
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        val sharedPref = requireActivity().getSharedPreferences("auth", 0)
        val userId = sharedPref.getString("user_id", null)
        
        Log.d(TAG, "userId from SharedPreferences: $userId")
        
        if (userId.isNullOrEmpty()) {
            showLoginScreen()
        } else {
            showProfile(userId)
        }
    }
    
    override fun onResume() {
        super.onResume()
        Log.d(TAG, "=== ProfileFragment onResume called ===")
        val sharedPref = requireActivity().getSharedPreferences("auth", 0)
        val userId = sharedPref.getString("user_id", null)
        Log.d(TAG, "onResume userId: $userId")
        if (!userId.isNullOrEmpty()) {
            // Загружаем только если данных еще нет в кеше
            viewModel.loadCurrentProfile(userId, forceRefresh = false)
            // Обновляем статистику при каждом возврате на экран
            loadStatistics()
        }
    }
    
    private fun showLoginScreen() {
        binding.appBarLayout.visibility = View.GONE
        binding.layoutStats.visibility = View.GONE
        binding.tabLayout.visibility = View.GONE
        binding.btnFridge.visibility = View.GONE
        binding.btnMealPlan.visibility = View.GONE
        binding.btnEditProfile.visibility = View.GONE

        binding.layoutEmptyState.visibility = View.VISIBLE
        binding.tvEmptyState.text = "Войдите в аккаунт"
        
        binding.btnFindRecipes.text = "Войти"
        binding.btnFindRecipes.setOnClickListener {
            startActivity(Intent(requireContext(), SignInActivity::class.java))
            requireActivity().finish()
        }
    }
    
    private fun showProfile(userId: String) {
        binding.appBarLayout.visibility = View.VISIBLE
        binding.layoutStats.visibility = View.VISIBLE
        binding.tabLayout.visibility = View.GONE // Скрываем табы
        binding.btnFridge.visibility = View.VISIBLE
        binding.btnMealPlan.visibility = View.VISIBLE
        binding.btnEditProfile.visibility = View.VISIBLE
        binding.layoutEmptyState.visibility = View.GONE
        binding.rvRecipes.visibility = View.GONE // Скрываем список рецептов
        
        // Показываем кнопку создания рецепта в пустом состоянии
        binding.btnCreateRecipe.visibility = View.VISIBLE
        
        // Загружаем профиль (будет использован кеш если данные уже есть)
        viewModel.loadCurrentProfile(userId, forceRefresh = false)
        
        viewModel.profile.observe(viewLifecycleOwner) { profile ->
            if (profile != null) {
                Log.d(TAG, "Profile loaded: ${profile.name}")
                binding.tvName.text = profile.name ?: "Пользователь"
                
                val initials = profile.name?.firstOrNull()?.uppercase() ?: "?"
                binding.tvInitials.text = initials
                binding.tvInitials.visibility = View.VISIBLE
                
                // Отображаем bio
                if (!profile.bio.isNullOrEmpty()) {
                    binding.tvBio.text = profile.bio
                    binding.tvBio.visibility = View.VISIBLE
                } else {
                    binding.tvBio.visibility = View.GONE
                }
                
                // Отображаем диетические предпочтения
                if (!profile.dietaryPreferences.isNullOrEmpty()) {
                    binding.chipGroupDiet.removeAllViews()
                    profile.dietaryPreferences.forEach { pref ->
                        val chip = com.google.android.material.chip.Chip(requireContext())
                        chip.text = pref
                        chip.isClickable = false
                        chip.setChipBackgroundColorResource(android.R.color.transparent)
                        chip.setChipStrokeColorResource(com.example.diplom.R.color.primary_accent)
                        chip.chipStrokeWidth = 2f
                        chip.setTextColor(resources.getColor(com.example.diplom.R.color.primary_accent, null))
                        chip.textSize = 11f
                        binding.chipGroupDiet.addView(chip)
                    }
                    binding.chipGroupDiet.visibility = View.VISIBLE
                } else {
                    binding.chipGroupDiet.visibility = View.GONE
                }
            }
        }
        
        viewModel.authExpired.observe(viewLifecycleOwner) { expired ->
            if (expired == true) {
                // Токен истек - разлогиниваем пользователя
                val sharedPref = requireActivity().getSharedPreferences("auth", 0)
                sharedPref.edit().clear().apply()
                
                // Переходим на экран входа
                val intent = Intent(requireContext(), SignInActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                requireActivity().finish()
            }
        }
        
        // Загружаем статистику
        loadStatistics()
        
        binding.ivSettings.setOnClickListener {
            startActivity(Intent(requireContext(), SettingsActivity::class.java))
        }
        
        binding.btnEditProfile.setOnClickListener {
            Log.d(TAG, "Edit profile button clicked")
            try {
                val intent = Intent(requireContext(), EditProfileActivity::class.java)
                Log.d(TAG, "Starting EditProfileActivity")
                editProfileLauncher.launch(intent)
                Log.d(TAG, "EditProfileActivity started successfully")
            } catch (e: Exception) {
                Log.e(TAG, "Error starting EditProfileActivity", e)
                android.widget.Toast.makeText(requireContext(), "Ошибка: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
            }
        }
        binding.btnEditProfile.setOnTouchListener { v, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                (v.parent as? ViewGroup)?.requestDisallowInterceptTouchEvent(true)
            }
            false
        }
        
        binding.btnFridge.setOnClickListener {
            Log.d(TAG, "Fridge button clicked")
            startActivity(Intent(requireContext(), FridgeActivity::class.java))
        }

        binding.btnMealPlan.setOnClickListener {
            Log.d(TAG, "Meal plan button clicked")
            startActivity(Intent(requireContext(), MealPlanActivity::class.java))
        }

        binding.btnFindRecipes.setOnClickListener {
            // TODO: Переключиться на вкладку поиска
        }
        
        binding.btnCreateRecipe.setOnClickListener {
            val intent = Intent(requireContext(), com.example.diplom.ui.recipe.CreateRecipeActivity::class.java)
            startActivity(intent)
        }
    }
    
    private fun loadStatistics() {
        lifecycleScope.launch {
            val database = com.example.diplom.data.local.AppDatabase.getDatabase(requireContext())
            val recipeDao = database.recipeDao()
            val postRepository = com.example.diplom.data.repository.PostRepository(
                database.postDao(),
                database.followDao(),
                database.likeDao()
            )
            
            val sharedPref = requireActivity().getSharedPreferences("auth", 0)
            val userId = sharedPref.getString("user_id", null) ?: return@launch
            
            // Синхронизируем подписки с Supabase перед подсчётом
            try {
                postRepository.syncFollows(userId)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to sync follows", e)
            }
            
            // Подсчитываем количество рецептов
            val recipes = recipeDao.getAllRecipes().first()
            binding.tvRecipesCount.text = recipes.size.toString()
            
            // Загружаем счётчики подписок
            val followersCount = postRepository.getFollowersCount(userId).first()
            binding.tvFollowersCount.text = followersCount.toString()
            
            val followingCount = postRepository.getFollowingCount(userId).first()
            binding.tvFollowingCount.text = followingCount.toString()
            
            Log.d(TAG, "Statistics loaded: recipes=${recipes.size}, followers=$followersCount, following=$followingCount")
        }
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
