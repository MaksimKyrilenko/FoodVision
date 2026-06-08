package com.example.diplom.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import com.example.diplom.databinding.ActivitySigninBinding

class SignInActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivitySigninBinding
    private lateinit var viewModel: AuthViewModel
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySigninBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // УБИРАЕМ ActionBar
        supportActionBar?.hide()
        
        viewModel = ViewModelProvider(this)[AuthViewModel::class.java]
        
        setupUI()
        observeViewModel()
    }
    
    private fun setupUI() {
        binding.btnSignIn.setOnClickListener {
            val email = binding.etEmail.text.toString()
            val password = binding.etPassword.text.toString()
            viewModel.signIn(email, password)
        }
        
        binding.tvSignUp.setOnClickListener {
            startActivity(Intent(this, SignUpActivity::class.java))
        }
    }
    
    private fun observeViewModel() {
        viewModel.isLoading.observe(this) { isLoading ->
            binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
            binding.btnSignIn.isEnabled = !isLoading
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
