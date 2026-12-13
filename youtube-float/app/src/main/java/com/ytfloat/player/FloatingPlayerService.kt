package com.ytfloat.player

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.TextView

class FloatingPlayerService : Service() {
    private lateinit var wm: WindowManager
    private var root: FrameLayout? = null
    private var player: WebView? = null
    private lateinit var params: WindowManager.LayoutParams

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val url = intent?.getStringExtra("url") ?: "https://m.youtube.com/"
        if (root != null) {
            player?.loadUrl(url)
            return START_NOT_STICKY
        }

        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        CookieManager.getInstance().setAcceptCookie(true)

        val frame = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            background = GradientDrawable().apply {
                setColor(Color.BLACK)
                cornerRadius = dp(8).toFloat()
                setStroke(dp(1), 0x66FFFFFF)
            }
            clipToOutline = true
        }

        // The YouTube page/video itself is the floating window — no floating launcher bubble.
        val web = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = true
            settings.loadsImagesAutomatically = true
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.setSupportMultipleWindows(false)
            settings.userAgentString = settings.userAgentString.replace("; wv", "")
            webChromeClient = WebChromeClient()
            loadUrl(url)
        }
        player = web
        frame.addView(web, FrameLayout.LayoutParams(-1, -1))

        val drag = control("⠿", 0x990D1722.toInt()).apply {
            contentDescription = "اسحب لتحريك نافذة الفيديو"
            setOnTouchListener(DragTouch())
        }
        val dragLp = FrameLayout.LayoutParams(dp(32), dp(32), Gravity.TOP or Gravity.START)
        dragLp.setMargins(dp(4), dp(4), 0, 0)
        frame.addView(drag, dragLp)

        val close = control("×", 0xCCB00020.toInt()).apply {
            contentDescription = "إغلاق وإيقاف الفيديو"
            setOnClickListener { stopSelf() }
        }
        val closeLp = FrameLayout.LayoutParams(dp(32), dp(32), Gravity.TOP or Gravity.END)
        closeLp.setMargins(0, dp(4), dp(4), 0)
        frame.addView(close, closeLp)

        params = WindowManager.LayoutParams(
            dp(440), dp(260),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(18)
            y = dp(70)
        }

        try {
            wm.addView(frame, params)
            root = frame
        } catch (_: Exception) {
            web.destroy()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun control(label: String, color: Int) = TextView(this).apply {
        text = label
        textSize = 20f
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            setStroke(dp(1), 0x66FFFFFF)
        }
        elevation = dp(4).toFloat()
    }

    private inner class DragTouch : View.OnTouchListener {
        private var sx = 0f
        private var sy = 0f
        private var wx = 0
        private var wy = 0

        override fun onTouch(v: View, e: MotionEvent): Boolean {
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    sx = e.rawX
                    sy = e.rawY
                    wx = params.x
                    wy = params.y
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = wx + (e.rawX - sx).toInt()
                    params.y = wy + (e.rawY - sy).toInt()
                    root?.let { wm.updateViewLayout(it, params) }
                    return true
                }
            }
            return true
        }
    }

    override fun onDestroy() {
        root?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        root = null
        player?.let { try { it.stopLoading(); it.destroy() } catch (_: Exception) {} }
        player = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
