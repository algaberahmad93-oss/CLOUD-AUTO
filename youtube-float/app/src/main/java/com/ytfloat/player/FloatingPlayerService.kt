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
    private var bubble: TextView? = null
    private lateinit var params: WindowManager.LayoutParams
    private var minimized = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val url = intent?.getStringExtra("url") ?: "https://m.youtube.com/"
        if (root != null) {
            player?.loadUrl(url)
            restorePlayer()
            return START_NOT_STICKY
        }
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        CookieManager.getInstance().setAcceptCookie(true)

        val frame = FrameLayout(this).apply { setBackgroundColor(Color.TRANSPARENT) }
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
        frame.addView(web, FrameLayout.LayoutParams(-1, -1))
        player = web

        // Small translucent controls sit on the edge; there is no title bar or frame.
        val drag = control("⠿", 0x990D1722.toInt()).apply {
            contentDescription = "اسحب لتحريك المشغل"
            setOnTouchListener(DragTouch())
        }
        val dragLp = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.TOP or Gravity.START)
        dragLp.setMargins(dp(5), dp(5), 0, 0)
        frame.addView(drag, dragLp)

        val close = control("×", 0xCCB00020.toInt()).apply {
            contentDescription = "إغلاق وإيقاف الفيديو"
            setOnClickListener { stopSelf() }
        }
        val closeLp = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.TOP or Gravity.END)
        closeLp.setMargins(0, dp(5), dp(5), 0)
        frame.addView(close, closeLp)

        val mini = control("−", 0x990D1722.toInt()).apply {
            contentDescription = "تصغير إلى دائرة"
            setOnClickListener { minimizePlayer() }
        }
        val miniLp = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.BOTTOM or Gravity.END)
        miniLp.setMargins(0, 0, dp(5), dp(5))
        frame.addView(mini, miniLp)

        params = WindowManager.LayoutParams(
            dp(400), dp(232),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(18); y = dp(80)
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

    private fun minimizePlayer() {
        val frame = root ?: return
        player?.visibility = View.GONE
        frame.removeAllViews()
        val dot = control("▶", 0xEEFF0033.toInt()).apply {
            textSize = 19f
            contentDescription = "إعادة فتح مشغل YouTube"
            setOnClickListener { restorePlayer() }
            setOnTouchListener(BubbleTouch())
        }
        frame.addView(dot, FrameLayout.LayoutParams(dp(58), dp(58), Gravity.CENTER))
        bubble = dot
        params.width = dp(64)
        params.height = dp(64)
        wm.updateViewLayout(frame, params)
        minimized = true
    }

    private fun restorePlayer() {
        val frame = root ?: return
        if (!minimized) return
        frame.removeAllViews()
        player?.let {
            it.visibility = View.VISIBLE
            frame.addView(it, FrameLayout.LayoutParams(-1, -1))
        }
        val drag = control("⠿", 0x990D1722.toInt()).apply {
            contentDescription = "اسحب لتحريك المشغل"
            setOnTouchListener(DragTouch())
        }
        val dragLp = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.TOP or Gravity.START)
        dragLp.setMargins(dp(5), dp(5), 0, 0)
        frame.addView(drag, dragLp)
        val close = control("×", 0xCCB00020.toInt()).apply {
            contentDescription = "إغلاق وإيقاف الفيديو"
            setOnClickListener { stopSelf() }
        }
        val closeLp = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.TOP or Gravity.END)
        closeLp.setMargins(0, dp(5), dp(5), 0)
        frame.addView(close, closeLp)
        val mini = control("−", 0x990D1722.toInt()).apply {
            contentDescription = "تصغير إلى دائرة"
            setOnClickListener { minimizePlayer() }
        }
        val miniLp = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.BOTTOM or Gravity.END)
        miniLp.setMargins(0, 0, dp(5), dp(5))
        frame.addView(mini, miniLp)
        params.width = dp(400)
        params.height = dp(232)
        wm.updateViewLayout(frame, params)
        minimized = false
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
        private var sx = 0f; private var sy = 0f; private var wx = 0; private var wy = 0
        override fun onTouch(v: View, e: MotionEvent): Boolean {
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx=e.rawX; sy=e.rawY; wx=params.x; wy=params.y; return true }
                MotionEvent.ACTION_MOVE -> {
                    params.x = wx + (e.rawX-sx).toInt()
                    params.y = wy + (e.rawY-sy).toInt()
                    root?.let { wm.updateViewLayout(it, params) }
                    return true
                }
            }
            return true
        }
    }

    private inner class BubbleTouch : View.OnTouchListener {
        private var sx = 0f; private var sy = 0f; private var wx = 0; private var wy = 0
        override fun onTouch(v: View, e: MotionEvent): Boolean {
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx=e.rawX; sy=e.rawY; wx=params.x; wy=params.y; return true }
                MotionEvent.ACTION_MOVE -> {
                    params.x = wx + (e.rawX-sx).toInt()
                    params.y = wy + (e.rawY-sy).toInt()
                    root?.let { wm.updateViewLayout(it, params) }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    if (kotlin.math.abs(e.rawX-sx) < dp(8) && kotlin.math.abs(e.rawY-sy) < dp(8)) restorePlayer()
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
