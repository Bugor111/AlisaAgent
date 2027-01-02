package com.alisa.agent

import android.animation.ObjectAnimator
import android.graphics.BitmapFactory
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.*
import java.util.Locale
import kotlin.random.Random

class MainActivity : AppCompatActivity() {

    private lateinit var faceImage: ImageView
    private lateinit var status: TextView
    private lateinit var chatLog: TextView
    private lateinit var input: EditText
    private lateinit var sendBtn: Button

    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var talkAnim: Job? = null
    private var blinkAnim: Job? = null
    private var breathing: ObjectAnimator? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var replyIndex = 0

    // Демо-ответы. Позже здесь будет запрос к YandexGPT.
    private val demoReplies = listOf(
        "Привет! Пока я работаю в демонстрационном режиме, но скоро начну думать по-настоящему.",
        "Хороший вопрос. Подключишь ключ YandexGPT — и я смогу отвечать на него всерьёз.",
        "Смотри, я умею: задумываться, находить решение и говорить вслух, шевеля губами.",
        "Мне нравится, как это выглядит. Кажется, я начинаю оживать.",
        "Когда будешь готов — заведи ключ, и мы оживим мой мозг."
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        faceImage = findViewById(R.id.faceImage)
        status = findViewById(R.id.status)
        chatLog = findViewById(R.id.chatLog)
        input = findViewById(R.id.input)
        sendBtn = findViewById(R.id.sendBtn)

        tts = TextToSpeech(this) { code ->
            if (code == TextToSpeech.SUCCESS) {
                ttsReady = tts!!.setLanguage(Locale("ru")) !in listOf(
                    TextToSpeech.LANG_MISSING_DATA, TextToSpeech.LANG_NOT_SUPPORTED)
            }
        }
        tts?.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) { startTalkAnim() }
            override fun onDone(utteranceId: String?) { scope.launch { goIdle() } }
            override fun onError(utteranceId: String?) { scope.launch { goIdle() } }
        })

        goIdle()
        addLine("Алиса", "Привет! Я готова помочь")
        status.text = "Спокойна и жду вопроса"

        sendBtn.setOnClickListener {
            val text = input.text.toString().trim()
            if (text.isEmpty()) return@setOnClickListener
            input.text.clear()
            addLine("Ты", text)
            demoAnswer(text)
        }
    }

    private fun addLine(who: String, text: String) {
        chatLog.append("\n\n$who: $text")
    }

    // ===== Демо-разговор: думаю -> эврика -> говорю =====

    private fun demoAnswer(question: String) {
        status.text = "Думаю..."
        showFrameNow("thinking.jpg")
        scope.launch {
            delay(1800 + (question.length % 3) * 400L)
            val reply = demoReplies[replyIndex % demoReplies.size]
            replyIndex++
            showFrameNow("idea.jpg") // «эврика!»
            addLine("Алиса", reply)
            status.text = "Отвечаю..."
            delay(1200)
            if (ttsReady) {
                tts?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "reply")
                // анимацию губ включит onStart синтезатора
            } else {
                delay(4000)
                goIdle()
            }
        }
    }

    // ===== Лицо =====

    // Покой: idle.jpg + моргание blink.jpg + лёгкое «дыхание» масштабом
    private fun goIdle() {
        talkAnim?.cancel()
        blinkAnim?.cancel()
        if (!showFrameNow("idle.jpg")) return
        startBreathing()
        blinkAnim = scope.launch {
            while (isActive) {
                delay(Random.nextLong(2500, 5000))
                if (showFrameNow("blink.jpg")) {
                    delay(150)
                    showFrameNow("idle.jpg")
                }
            }
        }
    }

    private fun startBreathing() {
        breathing?.cancel()
        breathing = ObjectAnimator.ofFloat(faceImage, View.SCALE_X, 1f, 1.02f).apply {
            duration = 1800
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.REVERSE
            start()
        }
        ObjectAnimator.ofFloat(faceImage, View.SCALE_Y, 1f, 1.02f).apply {
            duration = 1800
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.REVERSE
            start()
        }
    }

    private fun showFrameNow(name: String): Boolean = try {
        val bmp = assets.open(name).use { BitmapFactory.decodeStream(it) }
        faceImage.setImageBitmap(bmp)
        faceImage.visibility = View.VISIBLE
        true
    } catch (e: Exception) { false }

    private fun startTalkAnim() {
        talkAnim?.cancel()
        breathing?.cancel()
        talkAnim = scope.launch {
            val frames = listOf("mouth_half.jpg", "mouth_open.jpg", "mouth_half.jpg")
            var i = 0
            while (isActive) {
                showFrameNow(frames[i % frames.size])
                delay(130)
                i++
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        tts?.shutdown()
        super.onDestroy()
    }
}
