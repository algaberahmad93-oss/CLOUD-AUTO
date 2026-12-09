package com.carfloat.player

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class FloatingPlayerService : Service() {
    private lateinit var wm: WindowManager
    private var root: LinearLayout? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getStringExtra("video_id") ?: return START_NOT_STICKY
        removeWindow()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(0xEE202A35.toInt())
            gravity = Gravity.CENTER_VERTICAL
        }
        val label = TextView(this).apply {
            text = "اسحب هنا لتحريك النافذة"
            setTextColor(Color.WHITE)
            textSize = 12f
            setPadding(10, 4, 4, 4)
        }
        val close = Button(this).apply {
            text = "×"
            setOnClickListener { removeWindow(); stopSelf() }
        }
        bar.addView(label, LinearLayout.LayoutParams(0, 40, 1f))
        bar.addView(close, LinearLayout.LayoutParams(50, 40))

        val web = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = true
            webChromeClient = WebChromeClient()
            webViewClient = WebViewClient()
            loadUrl("https://www.youtube.com/embed/$id?playsinline=1&rel=0")
        }
        container.addView(bar, LinearLayout.LayoutParams(-1, 40))
        container.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))

        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                   else WindowManager.LayoutParams.TYPE_PHONE
        val p = WindowManager.LayoutParams(
            (resources.displayMetrics.widthPixels * 0.72f).toInt(),
            (resources.displayMetrics.widthPixels * 0.48f).toInt(),
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 16; y = 90 }

        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0
        label.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { downX=e.rawX; downY=e.rawY; startX=p.x; startY=p.y; true }
                MotionEvent.ACTION_MOVE -> {
                    p.x = startX + (e.rawX-downX).toInt()
                    p.y = startY + (e.rawY-downY).toInt()
                    try { wm.updateViewLayout(container, p) } catch (_: Exception) {}
                    true
                }
                else -> true
            }
        }
        root = container
        wm.addView(container, p)
        return START_NOT_STICKY
    }

    private fun removeWindow() {
        root?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        root = null
    }
    override fun onDestroy() { removeWindow(); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
}
