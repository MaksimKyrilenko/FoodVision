package com.example.diplom.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.example.diplom.databinding.ActivitySignupBinding

class SignUpActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivitySignupBinding
    private lateinit var viewModel: AuthViewModel
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySignupBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // УБИРАЕМ ActionBar
        supportActionBar?.hide()
        
        viewModel = ViewModelProvider(this)[AuthViewModel::class.java]
        
        setupUI()
        observeViewModel()
    }
    
    private fun setupUI() {
        binding.btnSignUp.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            val username = binding.etUsername.text.toString().trim()
            val password = binding.etPassword.text.toString()
            val confirmPassword = binding.etConfirmPassword.text.toString()
            
            if (username.isEmpty()) {
                binding.etUsername.error = "Введите имя пользователя"
                return@setOnClickListener
            }
            
            viewModel.signUp(email, password, confirmPassword, username)
        }
        
        binding.tvSignIn.setOnClickListener {
            finish()
        }
    }
    
    private fun observeViewModel() {
        viewModel.isLoading.observe(this) { isLoading ->
            binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
            binding.btnSignUp.isEnabled = !isLoading
        }
        
        viewModel.error.observe(this) { error ->
            if (error != null) {
                Toast.makeText(this, error, Toast.LENGTH_SHORT).show()
            }
        }
        
        viewModel.authState.observe(this) { state ->
            when (state) {
                is AuthViewModel.AuthState.SignedIn -> {
                    val sharedPref = getSharedPreferences("auth", 0)
                    sharedPref.edit().putString("user_id", state.userId).apply()
                    startActivity(Intent(this, com.example.diplom.ui.MainContainerActivity::class.java))
                    finish()
                }
                else -> {}
            }
        }
    }
}
