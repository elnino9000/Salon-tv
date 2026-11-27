package com.salon.tv

import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.service.dreams.DreamService
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.salon.tv.data.Store
import com.salon.tv.ui.clock
import com.salon.tv.ui.longDate
import java.time.LocalDateTime
import kotlin.random.Random

/** Ekran koruyucu: siyah zeminde, ekran yanmasın diye dakikada bir yer değiştiren saat. */
class ClockDream : DreamService() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var root: FrameLayout
    private lateinit var box: LinearLayout
    private lateinit var time: TextView
    private lateinit var sub: TextView
    private var lastMove = 0L

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = false
        time = TextView(this).apply {
            textSize = 110f
            setTextColor(0xFFE6E9EC.toInt())
            typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
        }
        sub = TextView(this).apply {
            textSize = 22f
            setTextColor(0xFF8A98A8.toInt())
        }
        box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            addView(time)
            addView(sub)
        }
        root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(box, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        setContentView(root)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        handler.post(tick)
    }

    override fun onDreamingStopped() {
        handler.removeCallbacks(tick)
        super.onDreamingStopped()
    }

    private val tick = object : Runnable {
        override fun run() {
            val store = Store(this@ClockDream)
            val now = LocalDateTime.now()
            time.text = clock(now, store.use24h)
            sub.text = listOf(longDate(now), store.lastWeatherLine).filter { it.isNotBlank() }.joinToString("   ·   ")
            val ms = System.currentTimeMillis()
            if (ms - lastMove > 60_000 && root.width > 0 && box.width > 0) {
                lastMove = ms
                box.animate()
                    .x(Random.nextInt((root.width - box.width).coerceAtLeast(1)).toFloat())
                    .y(Random.nextInt((root.height - box.height).coerceAtLeast(1)).toFloat())
                    .setDuration(2500)
                    .start()
            }
            handler.postDelayed(this, 1000L - ms % 1000L)
        }
    }
}
