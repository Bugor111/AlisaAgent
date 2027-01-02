package com.alisa.agent

import android.Manifest
import android.animation.ObjectAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.VideoView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import java.io.File
import java.util.Locale
import kotlin.random.Random

class MainActivity : AppCompatActivity() {

    private lateinit var faceBox: FrameLayout
    private lateinit var faceA: ImageView
    private lateinit var faceB: ImageView
    private var currentFace: ImageView? = null
    private lateinit var faceVideo: VideoView

    private lateinit var status: TextView
    private lateinit var chatLog: TextView
    private lateinit var input: EditText
    private lateinit var sendBtn: Button
    private lateinit var micBtn: ImageButton

    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var talkAnim: Job? = null
    private var blinkAnim: Job? = null
    private var breathing: ObjectAnimator? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var replyIndex = 0

    private val demoReplies = listOf(
        "Привет! Я рада тебя видеть",
        "Спроси меня о чём-нибудь",
        "Мне нравится, как это выглядит",
        "Кажется, я начинаю оживать",
        "Когда будешь готов — заведём мне новый мозг"
    )

    // Разрешение на микрофон: если система молча отказывает — ведём в настройки
    private val micPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startVoiceInput()
            } else if (shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
                status.text = "Без микрофона не услышу — нажми микрофон ещё раз"
            } else {
                status.text = "Открываю настройки — включи микрофон и вернись"
                try {
                    startActivity(Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$packageName")))
                } catch (e: Exception) {
                    status.text = "Настройки → Приложения → Алиса → Разрешения → Микрофон"
                }
            }
        }

    // Результат распознавания: первый вариант считаем услышанным
    private val voiceLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                val heard = result.data
                    ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                    ?.firstOrNull()
                if (!heard.isNullOrBlank()) {
                    input.setText(heard)
                    addLine("Ты (голос)", heard)
                    demoAnswer(heard)
                } else {
                    status.text = "Не расслышала. Попробуй ещё раз"
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        faceBox = findViewById(R.id.faceBox)
        faceA = findViewById(R.id.faceA)
        faceB = findViewById(R.id.faceB)
        faceVideo = findViewById(R.id.faceVideo)
        status = findViewById(R.id.status)
        chatLog = findViewById(R.id.chatLog)
        input = findViewById(R.id.input)
        sendBtn = findViewById(R.id.sendBtn)
        micBtn = findViewById(R.id.micBtn)

        faceVideo.setOnCompletionListener { scope.launch { goIdle() } }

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

        micBtn.setOnClickListener {
            if (!SpeechRecognizer.isRecognitionAvailable(this)) {
                status.text = "Распознавание речи на этом устройстве недоступно"
                return@setOnClickListener
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) startVoiceInput()
            else micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun startVoiceInput() {
        status.text = "Слушаю..."
        showFrame("thinking.jpg", fadeMs = 200)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Говори, я слушаю")
        }
        try {
            voiceLauncher.launch(intent)
        } catch (e: Exception) {
            status.text = "Распознавание речи недоступно"
            scope.launch { goIdle() }
        }
    }

    private fun addLine(who: String, text: String) {
        chatLog.append("\n\n$who: $text")
    }

    // ===== Демо-разговор: думаю -> эврика -> ролик с липсинком =====

    private fun demoAnswer(question: String) {
        status.text = "Думаю..."
        showFrame("thinking.jpg", fadeMs = 280)
        scope.launch {
            delay(1800 + (question.length % 3) * 400L)
            showFrame("idea.jpg", fadeMs = 250)
            delay(1200)
            val reply = demoReplies[replyIndex % demoReplies.size]
            replyIndex++
            addLine("Алиса", reply)
            status.text = "Отвечаю..."
            if (!playReplyVideo((replyIndex - 1) % 5)) {
                if (ttsReady) tts?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "reply")
                else { delay(4000); goIdle() }
            }
        }
    }

    // ===== Видео с липсинком =====

    private fun playReplyVideo(index: Int): Boolean = try {
        val f = File(cacheDir, "reply.mp4")
        assets.open("reply_$index.mp4").use { i -> f.outputStream().use { i.copyTo(it) } }
        talkAnim?.cancel()
        blinkAnim?.cancel()
        breathing?.cancel()
        faceVideo.visibility = View.VISIBLE
        faceVideo.setVideoURI(Uri.fromFile(f))
        faceVideo.setOnPreparedListener { mp -> mp.setVolume(1f, 1f); faceVideo.start() }
        status.text = "Отвечаю..."
        true
    } catch (e: Exception) {
        faceVideo.visibility = View.GONE
        false
    }

    // ===== Лицо =====

    private fun goIdle() {
        talkAnim?.cancel()
        blinkAnim?.cancel()
        faceVideo.visibility = View.GONE
        if (!showFrame("idle.jpg", fadeMs = 200)) return
        startBreathing()
        blinkAnim = scope.launch {
            while (isActive) {
                delay(Random.nextLong(2800, 5200))
                if (showFrame("blink_half.jpg", fadeMs = 40)) {
                    delay(50)
                    if (showFrame("blink.jpg", fadeMs = 30)) {
                        delay(90)
                        showFrame("blink_half.jpg", fadeMs = 30)
                        delay(50)
                        showFrame("idle.jpg", fadeMs = 40)
                    }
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
    } catch (e: Exception) {
        status.text = "Не нашла файл $name — проверь папку assets"
        false
    }

    private fun startTalkAnim() {
        talkAnim?.cancel()
        breathing?.cancel()
        blinkAnim?.cancel()
        talkAnim = scope.launch {
            val frames = listOf("mouth_quarter.jpg", "mouth_half.jpg", "mouth_open.jpg", "mouth_half.jpg")
            var i = 0
            while (isActive) {
                showFrame(frames[i % frames.size], fadeMs = 55)
                delay(75)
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
