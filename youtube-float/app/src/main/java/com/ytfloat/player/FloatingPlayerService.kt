package com.ytfloat.player

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class FloatingPlayerService : Service() {
    private lateinit var wm: WindowManager
    private var panel: LinearLayout? = null
    private var params: WindowManager.LayoutParams? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val url = intent?.getStringExtra("url") ?: "https://m.youtube.com/"
        if (panel != null) return START_NOT_STICKY
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        CookieManager.getInstance().setAcceptCookie(true)

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            elevation = 14f
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), 0, dp(4), 0)
            setBackgroundColor(Color.rgb(24, 32, 42))
        }
        val caption = TextView(this).apply {
            text = "YT FLOAT  •  اسحب من هنا"
            setTextColor(Color.WHITE)
            textSize = 12f
            bar.addView(this, LinearLayout.LayoutParams(0, dp(38), 1f))
        }
        val expand = Button(this).apply {
            text = "↗"
            setOnClickListener {
                val i = packageManager.getLaunchIntentForPackage(packageName)
                i?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                if (i != null) startActivity(i)
                stopSelf()
            }
        }
        bar.addView(expand, LinearLayout.LayoutParams(dp(46), dp(34)))
        val close = Button(this).apply {
            text = "×"
            setOnClickListener { stopSelf() }
        }
        bar.addView(close, LinearLayout.LayoutParams(dp(42), dp(34)))
        container.addView(bar)

        val player = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = true
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.setSupportMultipleWindows(false)
            settings.userAgentString = settings.userAgentString.replace("; wv", "")
            webChromeClient = WebChromeClient()
            loadUrl(url)
        }
        container.addView(player, LinearLayout.LayoutParams(-1, 0, 1f))
        val p = WindowManager.LayoutParams(
            dp(360), dp(238),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(18); y = dp(110)
        }
        bar.setOnTouchListener(object : View.OnTouchListener {
            private var sx = 0f; private var sy = 0f; private var wx = 0; private var wy = 0
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { sx=e.rawX; sy=e.rawY; wx=p.x; wy=p.y; return true }
                    MotionEvent.ACTION_MOVE -> { p.x=wx+(e.rawX-sx).toInt(); p.y=wy+(e.rawY-sy).toInt(); wm.updateViewLayout(container,p); return true }
                }
                return true
            }
        })
        try {
            wm.addView(container, p)
            panel = container
            params = p
        } catch (_: Exception) { stopSelf() }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        panel = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
