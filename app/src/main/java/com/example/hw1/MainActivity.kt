package com.example.hw1

import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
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
        var alreadyHit: Boolean = false
    )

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
        carView.text = "🏎️"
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

        livesText.text = "Lives: $lives"
        statusText.text = "Use the buttons to avoid obstacles"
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
        obstacleView.text = "⬛"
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

        obstacle.view.animate().cancel()
        obstacle.alreadyHit = false
        obstacle.lane = Random.nextInt(0, 3)

        val oldParent = obstacle.view.parent as? ViewGroup
        oldParent?.removeView(obstacle.view)

        laneViews[obstacle.lane].addView(obstacle.view)

        obstacle.view.translationY = -dpToPx(90).toFloat()

        val duration = Random.nextLong(2800L, 4200L)

        obstacle.view.animate()
            .translationY(gameArea.height.toFloat())
            .setDuration(duration)
            .setInterpolator(LinearInterpolator())
            .withEndAction {
                if (!gameOver) {
                    handler.postDelayed({
                        animateObstacle(obstacle)
                    }, Random.nextLong(300L, 900L))
                }
            }
            .start()
    }

    private fun checkCollisions() {
        if (crashCooldown) return

        for (obstacle in obstacles) {
            if (!obstacle.alreadyHit && obstacle.lane == carLane) {
                val obstacleCenterY = obstacle.view.y + obstacle.view.height / 2f
                val carTopY = carView.y
                val carBottomY = carView.y + carView.height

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

        livesText.text = "Lives: $lives"

        Toast.makeText(this, "Crash!", Toast.LENGTH_SHORT).show()
        vibratePhone()

        obstacle.view.animate().cancel()
        obstacle.view.translationY = -dpToPx(120).toFloat()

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
        statusText.text = "Game Over! Press Restart to play again"
        restartButton.visibility = View.VISIBLE

        for (obstacle in obstacles) {
            obstacle.view.animate().cancel()
        }

        Toast.makeText(this, "Game Over!", Toast.LENGTH_SHORT).show()
    }

    private fun vibratePhone() {
        val vibrator = getSystemService(VIBRATOR_SERVICE) as Vibrator

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(
                VibrationEffect.createOneShot(
                    150,
                    VibrationEffect.DEFAULT_AMPLITUDE
                )
            )
        } else {
            vibrator.vibrate(150)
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