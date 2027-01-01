package com.alisa.agent

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.*

class MainActivity : AppCompatActivity() {

    private lateinit var face: FaceView
    private lateinit var status: TextView
    private lateinit var engine: EmotionEngine
    private val scope = CoroutineScope(Dispatchers.Main + Job())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        face = findViewById(R.id.face)
        status = findViewById(R.id.status)

        engine = EmotionEngine(
            setEmotion = { face.setEmotion(it) },
            applyStatus = { status.text = it }
        )

        engine.onEvent(AgentEvent.GREETING, "Привет! Я готова помочь")

        findViewById<Button>(R.id.btnTrash).setOnClickListener {
            engine.onEvent(AgentEvent.TASK_STARTED, "Смотрю в Корзину…")
            // TODO: подставь свой OAuth-токен (получи на oauth.yandex.ru)
            val token = "PASTE_YOUR_OAUTH_TOKEN"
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

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
