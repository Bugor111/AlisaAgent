package com.alisa.agent

import android.animation.ObjectAnimator
import android.graphics.BitmapFactory
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.*
import java.util.Locale
import kotlin.random.Random

class MainActivity : AppCompatActivity() {

    private lateinit var faceBox: FrameLayout
    private lateinit var faceA: ImageView
    private lateinit var faceB: ImageView
    private var currentFace: ImageView? = null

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

        faceBox = findViewById(R.id.faceBox)
        faceA = findViewById(R.id.faceA)
        faceB = findViewById(R.id.faceB)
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
        showFrame("thinking.jpg", fadeMs = 280)
        scope.launch {
            delay(1800 + (question.length % 3) * 400L)
            val reply = demoReplies[replyIndex % demoReplies.size]
            replyIndex++
            showFrame("idea.jpg", fadeMs = 250) // «эврика!»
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

    // Покой: idle + моргание + дыхание. Всё с плавными переходами.
    private fun goIdle() {
        talkAnim?.cancel()
        blinkAnim?.cancel()
        if (!showFrame("idle.jpg", fadeMs = 260)) return
        startBreathing()
        blinkAnim = scope.launch {
            while (isActive) {
                delay(Random.nextLong(2800, 5200))
                if (showFrame("blink.jpg", fadeMs = 60)) {
                    delay(130)
                    showFrame("idle.jpg", fadeMs = 60)
                }
            }
        }
    }

    private fun startBreathing() {
        breathing?.cancel()
        breathing = ObjectAnimator.ofFloat(faceBox, View.SCALE_X, 1f, 1.015f).apply {
            duration = 2200
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.REVERSE
            start()
        }
        ObjectAnimator.ofFloat(faceBox, View.SCALE_Y, 1f, 1.015f).apply {
            duration = 2200
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.REVERSE
            start()
        }
    }

    // Показ кадра с кроссфейдом: старый растворяется, новый проступает
    private fun showFrame(name: String, fadeMs: Long): Boolean = try {
        val bmp = assets.open(name).use { BitmapFactory.decodeStream(it) }
        val from = currentFace
        val to = if (from === faceA) faceB else faceA

        to.animate().cancel()
        from?.animate()?.cancel()

        to.setImageBitmap(bmp)
        to.alpha = 0f
        to.visibility = View.VISIBLE
        to.animate().alpha(1f).setDuration(fadeMs).start()
        from?.animate()?.alpha(0f)?.setDuration(fadeMs)
            ?.withEndAction { from?.visibility = View.INVISIBLE }?.start()

        currentFace = to
        true
    } catch (e: Exception) { false }

    // Речь: перекрытие кадров рта со сквозным затуханием — рот «течёт», а не щёлкает
    private fun startTalkAnim() {
        talkAnim?.cancel()
        breathing?.cancel()
        talkAnim = scope.launch {
            val frames = listOf("mouth_half.jpg", "mouth_open.jpg", "mouth_half.jpg")
            var i = 0
            while (isActive) {
                showFrame(frames[i % frames.size], fadeMs = 120)
                delay(140)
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
