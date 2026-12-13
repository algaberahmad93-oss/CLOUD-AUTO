package com.ytfloat.player

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var address: EditText
    private var lastUrl = "https://m.youtube.com/"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(16, 24, 32)
        window.navigationBarColor = Color.BLACK
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(WebView(this), true)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(16, 24, 32))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(10, 8, 10, 8)
        }
        val title = TextView(this).apply {
            text = "SMART YOUTUBE"
            textSize = 18f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(title, LinearLayout.LayoutParams(0, 46, 1f))
        val search = Button(this).apply {
            text = "بحث"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(210, 0, 35))
            setOnClickListener { loadSearch() }
        }
        header.addView(search)
        root.addView(header)

        val searchRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(10, 0, 10, 8)
        }
        address = EditText(this).apply {
            hint = "ابحث عن فيديو في YouTube"
            textSize = 15f
            isSingleLine = true
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            setPadding(12, 0, 12, 0)
            setBackgroundColor(Color.rgb(42, 52, 62))
            setOnEditorActionListener { _, _, _ -> loadSearch(); true }
        }
        searchRow.addView(address, LinearLayout.LayoutParams(0, 48, 1f))
        val go = Button(this).apply {
            text = "اذهب"
            setOnClickListener { loadSearch() }
        }
        searchRow.addView(go)
        root.addView(searchRow)

        val frame = FrameLayout(this)
        web = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = true
            settings.loadsImagesAutomatically = true
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.setSupportMultipleWindows(false)
            settings.userAgentString = settings.userAgentString.replace("; wv", "")
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val u = request.url.toString()
                    return if (u.startsWith("http://") || u.startsWith("https://")) false else true
                }
                override fun onPageFinished(view: WebView, url: String) {
                    lastUrl = url
                    if (url.contains("youtube.com") || url.contains("youtu.be")) address.setText(url)
                }
            }
            loadUrl("https://m.youtube.com/")
        }
        frame.addView(web, FrameLayout.LayoutParams(-1, -1))
        val floatButton = Button(this).apply {
            text = "فتح YouTube كنافذة عائمة"
            textSize = 13f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(210, 0, 35))
            elevation = 12f
            setOnClickListener { openFloating() }
        }
        val fp = FrameLayout.LayoutParams(dp(132), dp(48), Gravity.BOTTOM or Gravity.END)
        fp.setMargins(0, 0, dp(14), dp(16))
        frame.addView(floatButton, fp)
        root.addView(frame, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun loadSearch() {
        val q = address.text.toString().trim()
        if (q.isEmpty()) return
        val target = when {
            q.startsWith("https://") || q.startsWith("http://") -> q
            q.contains("youtube.com/") || q.contains("youtu.be/") -> "https://$q"
            else -> "https://m.youtube.com/results?search_query=" + Uri.encode(q)
        }
        web.loadUrl(target)
    }

    private fun openFloating() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "اسمح للتطبيق بالظهور فوق التطبيقات ثم اضغط الزر مجدداً", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        val current = web.url ?: lastUrl
        if (!current.contains("youtube.com/watch") && !current.contains("youtube.com/shorts") && !current.contains("youtu.be/")) {
            Toast.makeText(this, "افتح الفيديو أولاً ثم اضغط النافذة العائمة", Toast.LENGTH_LONG).show()
            return
        }
        startService(Intent(this, FloatingPlayerService::class.java).putExtra("url", current))
        Toast.makeText(this, "YouTube يعمل الآن داخل نافذة عائمة", Toast.LENGTH_SHORT).show()
    }

    override fun onBackPressed() {
        if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
