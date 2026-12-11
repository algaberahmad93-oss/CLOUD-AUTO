package com.mycar.duamanager

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.media.MediaPlayer
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class Dua(val id: Long, val title: String, val body: String, val audio: String)

class MainActivity : Activity() {
    private val items = mutableListOf<Dua>()
    private lateinit var list: LinearLayout
    private lateinit var titleInput: EditText
    private lateinit var bodyInput: EditText
    private lateinit var audioLabel: TextView
    private var selectedAudio = ""
    private var player: MediaPlayer? = null
    private val prefs by lazy { getSharedPreferences("duas", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(18, 61, 50)
        window.navigationBarColor = Color.rgb(18, 61, 50)
        loadItems()
        buildScreen()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(245, 247, 244))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(16, 14, 16, 14)
        }
        val header = TextView(this).apply {
            text = "مدير الأدعية"
            textSize = 25f
            setTextColor(Color.rgb(18, 61, 50))
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(8, 8, 8, 14)
        }
        root.addView(header)
        titleInput = edit("اسم الدعاء")
        bodyInput = edit("نص الدعاء (اختياري إذا أضفت صوتاً)")
        bodyInput.minLines = 2
        bodyInput.maxLines = 5
        root.addView(titleInput)
        root.addView(bodyInput)
        audioLabel = TextView(this).apply {
            text = "لم يتم اختيار تسجيل صوتي"
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(4, 8, 4, 8)
        }
        root.addView(audioLabel)
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(button("اختيار ملف صوتي") { chooseAudio() }, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(button("حفظ الدعاء") { addDua() }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(actions)
        val divider = View(this).apply { setBackgroundColor(Color.LTGRAY) }
        root.addView(divider, LinearLayout.LayoutParams(-1, 1).apply { setMargins(0, 14, 0, 10) })
        val label = TextView(this).apply {
            text = "الأدعية المحفوظة"
            textSize = 19f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(18, 61, 50))
            setPadding(0, 4, 0, 8)
        }
        root.addView(label)
        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        renderItems()
    }

    private fun edit(hintText: String) = EditText(this).apply {
        hint = hintText
        textSize = 16f
        setTextColor(Color.BLACK)
        setHintTextColor(Color.GRAY)
        setPadding(12, 8, 12, 8)
        setBackgroundColor(Color.WHITE)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 5, 0, 5) }
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        textSize = 14f
        setOnClickListener { action() }
    }

    private fun chooseAudio() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "audio/*"
        }
        startActivityForResult(intent, 41)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 41 && resultCode == Activity.RESULT_OK) {
            val uri = data?.data ?: return
            try {
                val file = File(filesDir, "audio/dua_${System.currentTimeMillis()}.mp3")
                file.parentFile?.mkdirs()
                contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(file).use { output -> input.copyTo(output) }
                }
                selectedAudio = file.absolutePath
                audioLabel.text = "تم اختيار: ${file.name}"
            } catch (e: Exception) {
                toast("تعذر نسخ الملف الصوتي")
            }
        }
    }

    private fun addDua() {
        val title = titleInput.text.toString().trim()
        val body = bodyInput.text.toString().trim()
        if (title.isEmpty()) { toast("اكتب اسم الدعاء أولاً"); return }
        if (body.isEmpty() && selectedAudio.isEmpty()) { toast("اكتب نص الدعاء أو اختر تسجيلاً صوتياً"); return }
        items.add(0, Dua(System.currentTimeMillis(), title, body, selectedAudio))
        saveItems()
        titleInput.setText("")
        bodyInput.setText("")
        selectedAudio = ""
        audioLabel.text = "لم يتم اختيار تسجيل صوتي"
        renderItems()
        toast("تم حفظ الدعاء")
    }

    private fun renderItems() {
        if (!::list.isInitialized) return
        list.removeAllViews()
        if (items.isEmpty()) {
            list.addView(TextView(this).apply {
                text = "لا توجد أدعية بعد. أضف أول دعاء من الأعلى."
                textSize = 15f
                setTextColor(Color.DKGRAY)
                setPadding(8, 18, 8, 18)
            })
        }
        items.forEach { dua ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.WHITE)
                setPadding(12, 8, 12, 8)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 5, 0, 7) }
            }
            card.addView(TextView(this).apply {
                text = dua.title
                textSize = 18f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.rgb(18, 61, 50))
            })
            if (dua.body.isNotEmpty()) card.addView(TextView(this).apply {
                text = dua.body
                textSize = 16f
                setTextColor(Color.DKGRAY)
                setPadding(0, 5, 0, 5)
            })
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            if (dua.audio.isNotEmpty()) row.addView(button("تشغيل الصوت") { play(dua.audio) }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(button("حذف") {
                if (dua.audio.isNotEmpty()) File(dua.audio).delete()
                items.removeAll { it.id == dua.id }
                saveItems()
                renderItems()
                stopPlayer()
            }, LinearLayout.LayoutParams(0, -2, 1f))
            card.addView(row)
            list.addView(card)
        }
    }

    private fun play(path: String) {
        try {
            stopPlayer()
            player = MediaPlayer().apply {
                setDataSource(path)
                setOnCompletionListener { stopPlayer() }
                prepare()
                start()
            }
        } catch (e: Exception) { toast("تعذر تشغيل التسجيل") }
    }

    private fun stopPlayer() {
        try { player?.stop() } catch (_: Exception) {}
        try { player?.release() } catch (_: Exception) {}
        player = null
    }

    private fun saveItems() {
        val array = JSONArray()
        items.forEach {
            array.put(JSONObject().put("id", it.id).put("title", it.title).put("body", it.body).put("audio", it.audio))
        }
        prefs.edit().putString("items", array.toString()).apply()
    }

    private fun loadItems() {
        try {
            val array = JSONArray(prefs.getString("items", "[]"))
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                items.add(Dua(o.getLong("id"), o.getString("title"), o.getString("body"), o.getString("audio")))
            }
        } catch (_: Exception) { items.clear() }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        stopPlayer()
        super.onDestroy()
    }
}
