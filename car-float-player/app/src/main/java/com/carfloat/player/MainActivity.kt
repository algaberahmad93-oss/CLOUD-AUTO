package com.carfloat.player

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var urlBox: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 16)
            setBackgroundColor(0xFF101820.toInt())
        }
        val heading = TextView(this).apply {
            text = "CAR FLOAT PLAYER"
            textSize = 21f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        urlBox = EditText(this).apply {
            hint = "الصق رابط فيديو YouTube"
            setSingleLine(true)
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFFBBBBBB.toInt())
        }
        val play = Button(this).apply {
            text = "تشغيل الفيديو"
            setOnClickListener {
                val id = extractVideoId(urlBox.text.toString())
                if (id == null) Toast.makeText(this@MainActivity, "الرابط غير صالح", Toast.LENGTH_SHORT).show()
                else showPlayer(page, id)
            }
        }
        page.addView(heading, LinearLayout.LayoutParams(-1, 54))
        page.addView(urlBox, LinearLayout.LayoutParams(-1, 58))
        page.addView(play, LinearLayout.LayoutParams(-1, 52))
        setContentView(page)
    }

    private fun showPlayer(parent: LinearLayout, id: String) {
        while (parent.childCount > 3) parent.removeViewAt(3)
        val web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = true
            webChromeClient = WebChromeClient()
            webViewClient = WebViewClient()
            loadUrl("https://www.youtube.com/embed/$id?playsinline=1&rel=0")
        }
        parent.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        val floatButton = Button(this).apply {
            text = "فتح نافذة عائمة"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                    Toast.makeText(this@MainActivity, "اسمح بالظهور فوق التطبيقات ثم اضغط الزر مجدداً", Toast.LENGTH_LONG).show()
                } else {
                    startService(Intent(this@MainActivity, FloatingPlayerService::class.java).putExtra("video_id", id))
                }
            }
        }
        parent.addView(floatButton, LinearLayout.LayoutParams(-1, 52))
    }

    private fun extractVideoId(raw: String): String? {
        val s = raw.trim()
        val patterns = listOf(
            Regex("youtu\\.be/([A-Za-z0-9_-]{11})"),
            Regex("(?:v=|/embed/|/shorts/)([A-Za-z0-9_-]{11})")
        )
        return patterns.firstNotNullOfOrNull { it.find(s)?.groupValues?.get(1) }
            ?: if (s.matches(Regex("[A-Za-z0-9_-]{11}"))) s else null
    }
}
