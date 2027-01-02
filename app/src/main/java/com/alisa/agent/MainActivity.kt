package com.alisa.agent

import android.graphics.BitmapFactory
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.VideoView
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.*
import java.io.File
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var video: VideoView
    private lateinit var faceImage: ImageView
    private lateinit var status: TextView
    private lateinit var chatLog: TextView
    private lateinit var input: EditText
    private lateinit var sendBtn: Button

    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var backToIdle: Job? = null
    private var talkAnim: Job? = null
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

        video = findViewById(R.id.faceVideo)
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

        startIdleVideo()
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

    // ===== Демо-разговор: думать -> эврика -> говорить =====

    private fun demoAnswer(question: String) {
        status.text = "Думаю..."
        showImage("thinking.jpg", holdMs = 0) // думаем, пока не найдено решение
        scope.launch {
            delay(1800 + (question.length % 3) * 400L) // чуть разная «думательность»
            val reply = demoReplies[replyIndex % demoReplies.size]
            replyIndex++
            showImage("idea.jpg", holdMs = 0)      // «эврика!»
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

    private fun startIdleVideo() {
        talkAnim?.cancel()
        backToIdle?.cancel()
        val f = File(cacheDir, "idle.mp4")
        val ready = try {
            if (!f.exists() || f.length() == 0L) {
                assets.open("idle.mp4").use { i -> f.outputStream().use { i.copyTo(it) } }
            }
            true
        } catch (e: Exception) { false }

        if (ready) {
            video.setOnPreparedListener { mp ->
                mp.isLooping = true
                mp.setVolume(0f, 0f)
            }
            video.setVideoPath(f.absolutePath)
            video.visibility = View.VISIBLE
            faceImage.visibility = View.GONE
            video.start()
        } else {
            showFrameNow("idle.jpg") // без ролика — статичный покой
        }
    }

    // holdMs = 0: кадр держится, пока не сменится самим сценарием
    private fun showImage(name: String, holdMs: Long = 5000) {
        if (!showFrameNow(name)) return
        backToIdle?.cancel()
        if (holdMs > 0) {
            backToIdle = scope.launch {
                delay(holdMs)
                startIdleVideo()
            }
        }
    }

    private fun showFrameNow(name: String): Boolean = try {
        val bmp = assets.open(name).use { BitmapFactory.decodeStream(it) }
        video.visibility = View.GONE
        faceImage.visibility = View.VISIBLE
        faceImage.setImageBitmap(bmp)
        true
    } catch (e: Exception) { false }

    private fun startTalkAnim() {
        talkAnim?.cancel()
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

    private fun goIdle() {
        talkAnim?.cancel()
        status.text = "Спокойна и жду вопроса"
        startIdleVideo()
    }

    override fun onDestroy() {
        scope.cancel()
        tts?.shutdown()
        super.onDestroy()
    }
}
