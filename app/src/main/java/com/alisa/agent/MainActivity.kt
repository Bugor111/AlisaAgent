package com.alisa.agent

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.VideoView
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.*
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var face: FaceView
    private lateinit var status: TextView
    private lateinit var engine: EmotionEngine
    private lateinit var video: VideoView
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var backToIdle: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        face = findViewById(R.id.face)
        status = findViewById(R.id.status)
        video = findViewById(R.id.faceVideo)

        engine = EmotionEngine(
            setEmotion = { emotion ->
                face.setEmotion(emotion)
                showFace()
            },
            applyStatus = { status.text = it }
        )

        startIdleVideo()
        engine.onEvent(AgentEvent.GREETING, "Привет! Я готова помочь")

        findViewById<Button>(R.id.btnTrash).setOnClickListener {
            engine.onEvent(AgentEvent.TASK_STARTED, "Смотрю в Корзину...")
            val token = "PASTE_YOUR_OAUTH_TOKEN"
            if (token == "PASTE_YOUR_OAUTH_TOKEN") {
                engine.onEvent(AgentEvent.ERROR, "Нужен OAuth-токен Диска: получи на oauth.yandex.ru")
                return@setOnClickListener
            }
            scope.launch {
                try {
                    val cleaner = DiskCleaner(token)
                    val n = cleaner.emptyTrash()
                    if (n > 0) engine.onEvent(AgentEvent.TASK_DONE, "Очистила Корзину: $n объектов")
                    else engine.onEvent(AgentEvent.FOUND_ITEM, "Корзина уже пуста")
                } catch (e: Exception) {
                    engine.onEvent(AgentEvent.ERROR, "Ошибка Диска: ${e.message}")
                }
            }
        }
    }

    // Состояние покоя: зацикленное видео из assets (если оно есть)
    private fun startIdleVideo() {
        backToIdle?.cancel()
        val f = File(cacheDir, "idle.mp4")
        val ready = try {
            if (!f.exists() || f.length() == 0L) {
                assets.open("idle.mp4").use { input ->
                    f.outputStream().use { input.copyTo(it) }
                }
            }
            true
        } catch (e: Exception) {
            false // idle.mp4 ещё не загружен — работаем со статичной картинкой
        }
        if (!ready) return

        video.setOnPreparedListener { mp ->
            mp.isLooping = true
            mp.setVolume(0f, 0f)
        }
        video.setVideoPath(f.absolutePath)
        video.visibility = View.VISIBLE
        face.visibility = View.GONE
        video.start()
    }

    // Показ эмоции: видео прячем, картинку показываем, через 5 секунд — обратно в покой
    private fun showFace() {
        backToIdle?.cancel()
        video.visibility = View.GONE
        face.visibility = View.VISIBLE
        backToIdle = scope.launch {
            delay(5000)
            startIdleVideo()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
