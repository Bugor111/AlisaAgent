package com.alisa.agent

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.View
import java.io.File

/**
 * Вид лица: показывает спрайт эмоции из assets и моргает,
 * подменяя открытые глаза закрытыми на 150 мс каждые 3–5 секунд.
 */
class FaceView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private var openBitmap: android.graphics.Bitmap? = null
    private var closedBitmap: android.graphics.Bitmap? = null
    private var eyesClosed = false
    private val handler = Handler(Looper.getMainLooper())
    private val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)

    private val blinkOn = Runnable {
        eyesClosed = true
        invalidate()
        handler.postDelayed(blinkOff, 150)
    }
    private val blinkOff = Runnable {
        eyesClosed = false
        invalidate()
        scheduleBlink()
    }

    fun setEmotion(emotion: Emotion) {
        openBitmap = load(emotion.asset)
        closedBitmap = emotion.blinkAsset?.let { load(it) }
        eyesClosed = false
        handler.removeCallbacks(blinkOn)
        handler.removeCallbacks(blinkOff)
        scheduleBlink()
        invalidate()
    }

    private fun load(name: String): android.graphics.Bitmap? {
        val fromAssets = try {
            context.assets.open(name).use { BitmapFactory.decodeStream(it) }
        } catch (e: Exception) { null }
        if (fromAssets != null) return fromAssets
        // резерв: ищем файл рядом с приложением (проще положить картинку через проводник)
        val f = File(context.getExternalFilesDir(null), name)
        return if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
    }

    private fun scheduleBlink() {
        if (closedBitmap == null) return
        handler.postDelayed(blinkOn, 3000 + (0..2000).random().toLong())
    }

    override fun onDraw(canvas: Canvas) {
        val bmp = if (eyesClosed && closedBitmap != null) closedBitmap else openBitmap
        bmp?.let {
            val scale = minOf(width.toFloat() / it.width, height.toFloat() / it.height)
            val w = it.width * scale; val h = it.height * scale
            canvas.drawBitmap(it, (width - w) / 2f, (height - h) / 2f, paint)
        }
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null)
        super.onDetachedFromWindow()
    }
}
