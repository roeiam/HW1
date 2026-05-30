package com.example.hw1

import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.Animation
import android.view.animation.LinearInterpolator
import android.view.animation.Transformation
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlin.random.Random

class MainActivity : AppCompatActivity() {

    private lateinit var gameArea: LinearLayout
    private lateinit var laneViews: List<FrameLayout>

    private lateinit var livesText: TextView
    private lateinit var statusText: TextView

    private lateinit var leftButton: Button
    private lateinit var rightButton: Button
    private lateinit var restartButton: Button

    private lateinit var carView: TextView

    private val handler = Handler(Looper.getMainLooper())

    private var carLane = 1
    private var lives = 3
    private var gameOver = false
    private var crashCooldown = false

    private val obstacles = mutableListOf<GameObstacle>()

    private data class GameObstacle(
        val view: TextView,
        var lane: Int,
        var alreadyHit: Boolean = false,
        var visualY: Float = 0f,
        var animationToken: Int = 0
    )

    private class MatrixFallAnimation(
        private val fromY: Float,
        private val toY: Float,
        private val onPositionChanged: (Float) -> Unit
    ) : Animation() {

        override fun applyTransformation(interpolatedTime: Float, transformation: Transformation) {
            val currentY = fromY + ((toY - fromY) * interpolatedTime)
            transformation.matrix.setTranslate(0f, currentY)
            onPositionChanged(currentY)
        }

        override fun willChangeBounds(): Boolean {
            return false
        }
    }

    private val collisionChecker = object : Runnable {
        override fun run() {
            if (!gameOver) {
                checkCollisions()
                handler.postDelayed(this, 80)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        gameArea = findViewById(R.id.gameArea)

        laneViews = listOf(
            findViewById(R.id.laneLeft),
            findViewById(R.id.laneCenter),
            findViewById(R.id.laneRight)
        )

        livesText = findViewById(R.id.livesText)
        statusText = findViewById(R.id.statusText)

        leftButton = findViewById(R.id.leftButton)
        rightButton = findViewById(R.id.rightButton)
        restartButton = findViewById(R.id.restartButton)

        leftButton.setOnClickListener {
            moveCarLeft()
        }

        rightButton.setOnClickListener {
            moveCarRight()
        }

        restartButton.setOnClickListener {
            startNewGame()
        }

        gameArea.post {
            createCar()
            startNewGame()
        }
    }

    private fun createCar() {
        carView = TextView(this)
        carView.text = getString(R.string.car_emoji)
        carView.textSize = 42f
        carView.gravity = Gravity.CENTER

        val size = dpToPx(72)
        val params = FrameLayout.LayoutParams(size, size)
        params.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        params.bottomMargin = dpToPx(18)

        carView.layoutParams = params
    }

    private fun startNewGame() {
        gameOver = false
        crashCooldown = false
        lives = 3
        carLane = 1

        livesText.text = getString(R.string.lives_format, lives)
        statusText.text = getString(R.string.status_start)
        restartButton.visibility = View.GONE

        handler.removeCallbacksAndMessages(null)

        clearLanes()
        moveCarToCurrentLane()

        obstacles.clear()

        createObstacle(delayMs = 500)
        createObstacle(delayMs = 1800)
        createObstacle(delayMs = 3100)

        handler.post(collisionChecker)
    }

    private fun clearLanes() {
        for (lane in laneViews) {
            lane.removeAllViews()
        }
    }

    private fun moveCarLeft() {
        if (gameOver) return

        if (carLane > 0) {
            carLane--
            moveCarToCurrentLane()
        }
    }

    private fun moveCarRight() {
        if (gameOver) return

        if (carLane < 2) {
            carLane++
            moveCarToCurrentLane()
        }
    }

    private fun moveCarToCurrentLane() {
        val oldParent = carView.parent as? ViewGroup
        oldParent?.removeView(carView)

        laneViews[carLane].addView(carView)
    }

    private fun createObstacle(delayMs: Long) {
        val obstacleView = TextView(this)
        obstacleView.text = getString(R.string.obstacle_emoji)
        obstacleView.textSize = 38f
        obstacleView.gravity = Gravity.CENTER

        val size = dpToPx(58)
        val params = FrameLayout.LayoutParams(size, size)
        params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        params.topMargin = dpToPx(8)

        obstacleView.layoutParams = params

        val obstacle = GameObstacle(
            view = obstacleView,
            lane = Random.nextInt(0, 3)
        )

        obstacles.add(obstacle)

        handler.postDelayed({
            animateObstacle(obstacle)
        }, delayMs)
    }

    private fun animateObstacle(obstacle: GameObstacle) {
        if (gameOver) return

        obstacle.view.clearAnimation()
        obstacle.alreadyHit = false
        obstacle.lane = Random.nextInt(0, 3)
        obstacle.animationToken++

        val currentToken = obstacle.animationToken

        val oldParent = obstacle.view.parent as? ViewGroup
        oldParent?.removeView(obstacle.view)

        laneViews[obstacle.lane].addView(obstacle.view)

        val startY = -dpToPx(90).toFloat()
        val endY = gameArea.height.toFloat()
        val duration = Random.nextLong(2800L, 4200L)

        val animation = MatrixFallAnimation(
            fromY = startY,
            toY = endY
        ) { currentY ->
            obstacle.visualY = currentY
        }

        animation.duration = duration
        animation.interpolator = LinearInterpolator()
        animation.fillAfter = true
        animation.setAnimationListener(object : Animation.AnimationListener {
            override fun onAnimationStart(animation: Animation?) {
                obstacle.visualY = startY
            }

            override fun onAnimationEnd(animation: Animation?) {
                if (!gameOver && obstacle.animationToken == currentToken) {
                    handler.postDelayed({
                        animateObstacle(obstacle)
                    }, Random.nextLong(300L, 900L))
                }
            }

            override fun onAnimationRepeat(animation: Animation?) {
                // Not used.
            }
        })

        obstacle.view.startAnimation(animation)
    }

    private fun checkCollisions() {
        if (crashCooldown) return

        for (obstacle in obstacles) {
            if (!obstacle.alreadyHit && obstacle.lane == carLane) {
                val obstacleCenterY = obstacle.view.top + obstacle.visualY + obstacle.view.height / 2f
                val carTopY = carView.top.toFloat()
                val carBottomY = carView.bottom.toFloat()

                val isNearCar = obstacleCenterY in carTopY..carBottomY

                if (isNearCar) {
                    handleCrash(obstacle)
                    return
                }
            }
        }
    }

    private fun handleCrash(obstacle: GameObstacle) {
        if (crashCooldown || gameOver) return

        crashCooldown = true
        obstacle.alreadyHit = true
        lives--

        livesText.text = getString(R.string.lives_format, lives)

        Toast.makeText(this, getString(R.string.toast_crash), Toast.LENGTH_SHORT).show()
        vibratePhone()

        obstacle.animationToken++
        obstacle.view.clearAnimation()
        obstacle.visualY = -dpToPx(120).toFloat()

        if (lives <= 0) {
            endGame()
        } else {
            handler.postDelayed({
                crashCooldown = false
                animateObstacle(obstacle)
            }, 700)
        }
    }

    private fun endGame() {
        gameOver = true
        statusText.text = getString(R.string.status_game_over)
        restartButton.visibility = View.VISIBLE

        for (obstacle in obstacles) {
            obstacle.animationToken++
            obstacle.view.clearAnimation()
        }

        Toast.makeText(this, getString(R.string.toast_game_over), Toast.LENGTH_SHORT).show()
    }

    private fun vibratePhone() {
        val vibrator = getPhoneVibrator()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(
                VibrationEffect.createOneShot(
                    150,
                    VibrationEffect.DEFAULT_AMPLITUDE
                )
            )
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(150)
        }
    }

    private fun getPhoneVibrator(): Vibrator {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = getSystemService(VibratorManager::class.java)
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }
}
