package com.example.diplom.ui

import android.animation.ArgbEvaluator
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.graphics.PorterDuff
import android.os.Bundle
import android.view.View
import android.view.WindowInsetsController
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.fragment.app.Fragment
import com.example.diplom.R
import com.example.diplom.databinding.ActivityMainContainerBinding
import com.example.diplom.ui.feed.FeedFragment
import com.example.diplom.ui.profile.ProfileFragment
import com.example.diplom.ui.recipes.RecipesFragment
import com.example.diplom.ui.scan.ScanFragment
import com.example.diplom.ui.social.SocialFeedFragment

class MainContainerActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityMainContainerBinding
    private var currentNavId = R.id.navHome
    
    // Кэш фрагментов для предотвращения пересоздания
    private val fragmentCache = mutableMapOf<Int, Fragment>()
    private var activeFragment: Fragment? = null
    
    // Порядок навигации для определения направления анимации
    private val navOrder = listOf(
        R.id.navHome,
        R.id.navFeed,
        R.id.navScan,
        R.id.navRecipes,
        R.id.navProfile
    )
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Настраиваем edge-to-edge для правильной работы с системными панелями
        WindowCompat.setDecorFitsSystemWindows(window, false)
        
        // Делаем иконки статус-бара тёмными для светлой темы
        window.decorView.windowInsetsController?.setSystemBarsAppearance(
            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
        )
        
        binding = ActivityMainContainerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        supportActionBar?.hide()
        
        if (savedInstanceState == null) {
            // Сразу загружаем фрагмент
            if (intent.getBooleanExtra("navigate_to_scan", false)) {
                loadFragment(R.id.navScan)
                currentNavId = R.id.navScan
            } else {
                loadFragment(R.id.navHome)
                currentNavId = R.id.navHome
            }
        } else {
            // Восстанавливаем состояние после пересоздания активности
            currentNavId = savedInstanceState.getInt("currentNavId", R.id.navHome)
        }
        
        // Ждем, пока layout будет полностью измерен для точного позиционирования
        binding.navBarCard.post {
            binding.navBarCard.post {
                // Двойной post для гарантии готовности всех размеров
                positionCircle(currentNavId)
                updateIconColors(currentNavId)
            }
        }
        
        // Настраиваем клики на навигацию
        binding.navHome.setOnClickListener {
            if (currentNavId != R.id.navHome) {
                loadFragment(R.id.navHome)
                selectNavItem(R.id.navHome, true)
            }
        }
        
        binding.navFeed.setOnClickListener {
            if (currentNavId != R.id.navFeed) {
                loadFragment(R.id.navFeed)
                selectNavItem(R.id.navFeed, true)
            }
        }
        
        binding.navScan.setOnClickListener {
            if (currentNavId != R.id.navScan) {
                loadFragment(R.id.navScan)
                selectNavItem(R.id.navScan, true)
            }
        }
        
        binding.navRecipes.setOnClickListener {
            if (currentNavId != R.id.navRecipes) {
                loadFragment(R.id.navRecipes)
                selectNavItem(R.id.navRecipes, true)
                // Фрагмент обновит данные сам в onResume
            }
        }
        
        binding.navProfile.setOnClickListener {
            if (currentNavId != R.id.navProfile) {
                loadFragment(R.id.navProfile)
                selectNavItem(R.id.navProfile, true)
            }
        }
    }
    
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("currentNavId", currentNavId)
    }
    
    private fun loadFragment(navId: Int) {
        val fragment = fragmentCache.getOrPut(navId) {
            // Создаём фрагмент только если его ещё нет в кэше
            when (navId) {
                R.id.navHome -> FeedFragment()
                R.id.navFeed -> SocialFeedFragment()
                R.id.navScan -> ScanFragment()
                R.id.navRecipes -> RecipesFragment()
                R.id.navProfile -> ProfileFragment()
                else -> FeedFragment()
            }
        }
        
        // Определяем направление анимации
        val currentIndex = navOrder.indexOf(currentNavId)
        val newIndex = navOrder.indexOf(navId)
        val isMovingRight = newIndex > currentIndex
        
        val transaction = supportFragmentManager.beginTransaction()
        
        // Если фрагмент уже добавлен
        if (fragment.isAdded) {
            // Анимируем переход между уже добавленными фрагментами
            activeFragment?.view?.let { currentView ->
                fragment.view?.let { newView ->
                    // Подготавливаем новый фрагмент
                    newView.visibility = android.view.View.VISIBLE
                    
                    if (isMovingRight) {
                        // Движение вправо
                        newView.translationX = newView.width.toFloat()
                        newView.alpha = 0f
                        
                        newView.animate()
                            .translationX(0f)
                            .alpha(1f)
                            .setDuration(300)
                            .setInterpolator(android.view.animation.DecelerateInterpolator())
                            .start()
                        
                        currentView.animate()
                            .translationX(-currentView.width.toFloat())
                            .alpha(0f)
                            .setDuration(300)
                            .setInterpolator(android.view.animation.AccelerateInterpolator())
                            .withEndAction {
                                currentView.visibility = android.view.View.GONE
                                currentView.translationX = 0f
                                currentView.alpha = 1f
                            }
                            .start()
                    } else {
                        // Движение влево
                        newView.translationX = -newView.width.toFloat()
                        newView.alpha = 0f
                        
                        newView.animate()
                            .translationX(0f)
                            .alpha(1f)
                            .setDuration(300)
                            .setInterpolator(android.view.animation.DecelerateInterpolator())
                            .start()
                        
                        currentView.animate()
                            .translationX(currentView.width.toFloat())
                            .alpha(0f)
                            .setDuration(300)
                            .setInterpolator(android.view.animation.AccelerateInterpolator())
                            .withEndAction {
                                currentView.visibility = android.view.View.GONE
                                currentView.translationX = 0f
                                currentView.alpha = 1f
                            }
                            .start()
                    }
                }
            }
            
            // Просто показываем фрагмент без стандартной анимации
            transaction.show(fragment)
            activeFragment?.let { transaction.hide(it) }
        } else {
            // Если фрагмент новый, добавляем его с анимацией
            if (isMovingRight) {
                transaction.setCustomAnimations(
                    R.anim.slide_in_right,
                    R.anim.slide_out_left,
                    R.anim.slide_in_left,
                    R.anim.slide_out_right
                )
            } else {
                transaction.setCustomAnimations(
                    R.anim.slide_in_left,
                    R.anim.slide_out_right,
                    R.anim.slide_in_right,
                    R.anim.slide_out_left
                )
            }
            
            activeFragment?.let { transaction.hide(it) }
            transaction.add(R.id.fragmentContainer, fragment)
        }
        
        transaction.commit()
        activeFragment = fragment
    }
    
    private fun selectNavItem(navId: Int, animate: Boolean) {
        if (currentNavId == navId) return
        
        if (animate) {
            animateNavTransition(currentNavId, navId)
        } else {
            // Без анимации - просто позиционируем круг
            positionCircle(navId)
            updateIconColors(navId)
        }
        
        currentNavId = navId
    }
    
    private fun positionCircle(navId: Int) {
        val targetContainer = getContainerForNav(navId)
        
        // Получаем абсолютные координаты контейнера иконки
        val containerLocation = IntArray(2)
        targetContainer.getLocationInWindow(containerLocation)
        
        // Получаем абсолютные координаты родительского контейнера (navBarCard)
        val parentLocation = IntArray(2)
        binding.navBarCard.getLocationInWindow(parentLocation)
        
        // Рассчитываем относительную позицию
        val relativeX = containerLocation[0] - parentLocation[0]
        val containerCenterX = relativeX + targetContainer.width / 2f
        val circleCenterX = containerCenterX - binding.movingCircle.width / 2f
        
        binding.movingCircle.x = circleCenterX
    }
    
    private fun animateNavTransition(fromNavId: Int, toNavId: Int) {
        val fromContainer = getContainerForNav(fromNavId)
        val toContainer = getContainerForNav(toNavId)
        
        // Получаем абсолютные координаты
        val fromLocation = IntArray(2)
        fromContainer.getLocationInWindow(fromLocation)
        val toLocation = IntArray(2)
        toContainer.getLocationInWindow(toLocation)
        val parentLocation = IntArray(2)
        binding.navBarCard.getLocationInWindow(parentLocation)
        
        // Рассчитываем относительные позиции
        val fromRelativeX = fromLocation[0] - parentLocation[0]
        val toRelativeX = toLocation[0] - parentLocation[0]
        
        val fromCenterX = fromRelativeX + fromContainer.width / 2f - binding.movingCircle.width / 2f
        val toCenterX = toRelativeX + toContainer.width / 2f - binding.movingCircle.width / 2f
        
        // Анимация перемещения оранжевого круга
        val moveAnimator = ObjectAnimator.ofFloat(binding.movingCircle, "x", fromCenterX, toCenterX).apply {
            duration = 300
            interpolator = android.view.animation.DecelerateInterpolator()
        }
        
        // Анимация изменения цветов иконок
        val whiteColor = ContextCompat.getColor(this, android.R.color.white)
        val grayColor = ContextCompat.getColor(this, R.color.text_secondary)
        val iconAnimDuration = 150L
        
        // Старая иконка: белая -> серая
        val oldIcon = getIconForNav(fromNavId)
        val oldIconAnimator = ValueAnimator.ofObject(ArgbEvaluator(), whiteColor, grayColor).apply {
            duration = iconAnimDuration
            startDelay = iconAnimDuration
            addUpdateListener { animator ->
                oldIcon.setColorFilter(animator.animatedValue as Int, PorterDuff.Mode.SRC_IN)
            }
        }
        
        // Новая иконка: серая -> белая
        val newIcon = getIconForNav(toNavId)
        val newIconAnimator = ValueAnimator.ofObject(ArgbEvaluator(), grayColor, whiteColor).apply {
            duration = iconAnimDuration
            startDelay = iconAnimDuration
            addUpdateListener { animator ->
                newIcon.setColorFilter(animator.animatedValue as Int, PorterDuff.Mode.SRC_IN)
            }
        }
        
        // Запускаем все анимации
        moveAnimator.start()
        oldIconAnimator.start()
        newIconAnimator.start()
    }
    
    private fun getContainerForNav(navId: Int): View {
        return when (navId) {
            R.id.navHome -> binding.navHome
            R.id.navFeed -> binding.navFeed
            R.id.navScan -> binding.navScan
            R.id.navRecipes -> binding.navRecipes
            R.id.navProfile -> binding.navProfile
            else -> binding.navHome
        }
    }
    
    private fun getIconForNav(navId: Int): ImageView {
        return when (navId) {
            R.id.navHome -> binding.iconHome
            R.id.navFeed -> binding.iconFeed
            R.id.navScan -> binding.iconScan
            R.id.navRecipes -> binding.iconRecipes
            R.id.navProfile -> binding.iconProfile
            else -> binding.iconHome
        }
    }
    
    private fun updateIconColors(activeNavId: Int) {
        val whiteColor = ContextCompat.getColor(this, android.R.color.white)
        val grayColor = ContextCompat.getColor(this, R.color.text_secondary)
        
        // Обновляем цвета всех иконок
        binding.iconHome.setColorFilter(if (activeNavId == R.id.navHome) whiteColor else grayColor)
        binding.iconFeed.setColorFilter(if (activeNavId == R.id.navFeed) whiteColor else grayColor)
        binding.iconScan.setColorFilter(if (activeNavId == R.id.navScan) whiteColor else grayColor)
        binding.iconRecipes.setColorFilter(if (activeNavId == R.id.navRecipes) whiteColor else grayColor)
        binding.iconProfile.setColorFilter(if (activeNavId == R.id.navProfile) whiteColor else grayColor)
    }
}
