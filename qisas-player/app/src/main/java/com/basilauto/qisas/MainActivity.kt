package com.basilauto.qisas

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Environment
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import java.io.File
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import android.content.res.ColorStateList
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.Executor
import java.util.Locale

class MainActivity : Activity() {
    data class Episode(val title: String, val fileName: String)
    // ترتيب زمني للقصص، مع ربط كل عنوان بملف MP3 الأصلي:
    // 003 = آدم، 002 = إدريس ونوح، 001 = إبراهيم.
    private val episodes = listOf(
        Episode("قصة آدم عليه السلام", "003.mp3"),
        Episode("قصة إدريس ونوح عليهما السلام", "002.mp3"),
        Episode("قصة إبراهيم عليه السلام", "001.mp3")
    )
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var currentIndex = 0
    private lateinit var titleView: TextView
    private lateinit var numberView: TextView
    private lateinit var statusView: TextView
    private lateinit var playButton: TextView
    private lateinit var seekBar: SeekBar
    private lateinit var elapsed: TextView
    private lateinit var duration: TextView
    private val handler = Handler(Looper.getMainLooper())
    private var seeking = false

    private val progressTask = object : Runnable {
        override fun run() {
            val p = controller
            if (p != null && !seeking) {
                val total = p.duration.takeIf { it > 0 } ?: 0L
                val pos = p.currentPosition.coerceAtLeast(0L)
                seekBar.max = total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt().coerceAtLeast(1)
                seekBar.progress = pos.coerceAtMost(seekBar.max.toLong()).toInt()
                elapsed.text = time(pos)
                duration.text = if (total > 0) time(total) else "00:00"
                playButton.text = if (p.isPlaying) "Ⅱ" else "▶"
            }
            handler.postDelayed(this, 650)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(5, 23, 20)
        window.navigationBarColor = Color.rgb(5, 23, 20)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(26.dp(), 16.dp(), 26.dp(), 14.dp())
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 23, 20), Color.rgb(10, 39, 32), Color.rgb(5, 22, 20)))
        }

        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(label("قصص الأنبياء", 25f, GOLD, true))
        brand.addView(label("مكتبة الحكايات الصوتية", 12f, MUTED))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(TextView(this).apply {
            text = "●  صوت فقط"; textSize = 12f; setTextColor(Color.rgb(184, 216, 193))
            setPadding(15.dp(), 8.dp(), 15.dp(), 8.dp())
            background = rounded(Color.rgb(20, 61, 48), 30, Color.rgb(51, 105, 78))
        })
        root.addView(header, LinearLayout.LayoutParams(-1, -2))
        root.addView(View(this).apply { setBackgroundColor(Color.rgb(42, 79, 65)) },
            LinearLayout.LayoutParams(-1, 1.dp()).apply { topMargin = 13.dp(); bottomMargin = 14.dp() })

        val main = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val artColumn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        artColumn.addView(TextView(this).apply {
            text = "۞"; textSize = 82f; gravity = Gravity.CENTER; setTextColor(GOLD)
            typeface = Typeface.create("serif", Typeface.NORMAL)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(36, 83, 65), Color.rgb(10, 38, 31), Color.rgb(21, 59, 47))).apply {
                shape = GradientDrawable.OVAL; setStroke(2.dp(), Color.rgb(174, 139, 75))
            }
            elevation = 12.dp().toFloat()
        }, LinearLayout.LayoutParams(190.dp(), 190.dp()))
        artColumn.addView(label("حكايات وعِبر", 14f, GOLD, true).apply {
            gravity = Gravity.CENTER; setPadding(0, 10.dp(), 0, 0)
        })
        main.addView(artColumn, LinearLayout.LayoutParams(0, -1, 0.9f))

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(22.dp(), 14.dp(), 22.dp(), 12.dp())
            background = rounded(Color.rgb(17, 49, 40), 24, Color.rgb(54, 91, 72))
            elevation = 5.dp().toFloat()
        }
        numberView = label("القصة 01  /  03", 13f, GOLD, true).apply { gravity = Gravity.CENTER }
        titleView = label(episodes[0].title, 23f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; setPadding(0, 5.dp(), 0, 1.dp())
        }
        statusView = label("اختر تسجيلاً وابدأ الاستماع", 12f, MUTED).apply {
            gravity = Gravity.CENTER; setPadding(0, 2.dp(), 0, 5.dp())
        }
        card.addView(numberView, LinearLayout.LayoutParams(-1, -2))
        card.addView(titleView, LinearLayout.LayoutParams(-1, -2))
        card.addView(statusView, LinearLayout.LayoutParams(-1, -2))
        seekBar = SeekBar(this).apply {
            progressTintList = ColorStateList.valueOf(GOLD)
            thumbTintList = ColorStateList.valueOf(Color.rgb(246, 220, 160))
            progressBackgroundTintList = ColorStateList.valueOf(Color.rgb(73, 104, 89))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(bar: SeekBar) { seeking = true }
                override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {}
                override fun onStopTrackingTouch(bar: SeekBar) { controller?.seekTo(bar.progress.toLong()); seeking = false }
            })
        }
        card.addView(seekBar, LinearLayout.LayoutParams(-1, 35.dp()))
        val times = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_LTR }
        elapsed = label("00:00", 11f, MUTED)
        duration = label("00:00", 11f, MUTED).apply { gravity = Gravity.END }
        times.addView(elapsed, LinearLayout.LayoutParams(0, -2, 1f))
        times.addView(duration, LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(times)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_LTR; setPadding(0, 9.dp(), 0, 3.dp())
        }
        controls.addView(roundControl("⏮", 52, false) { playEpisode(currentIndex - 1) })
        controls.addView(space(17))
        playButton = roundControl("▶", 70, true) {
            val p = controller
            if (p == null) statusView.text = "يتم تجهيز المشغّل..."
            else if (p.isPlaying) p.pause()
            else if (p.mediaItemCount > 0) p.play()
            else playEpisode(currentIndex)
        }
        controls.addView(playButton)
        controls.addView(space(17))
        controls.addView(roundControl("⏭", 52, false) { playEpisode(currentIndex + 1) })
        card.addView(controls)
        main.addView(card, LinearLayout.LayoutParams(0, -1, 1.5f))
        root.addView(main, LinearLayout.LayoutParams(-1, 0, 1f))

        val listHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(2.dp(), 12.dp(), 2.dp(), 7.dp())
        }
        listHeader.addView(label("قائمة التسجيلات", 15f, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
        listHeader.addView(label("٣ ملفات صوتية", 11f, MUTED))
        root.addView(listHeader)

        val list = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        episodes.forEachIndexed { index, ep ->
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                setPadding(9.dp(), 7.dp(), 9.dp(), 7.dp())
                background = rounded(if (index == 0) Color.rgb(44, 83, 62) else Color.rgb(14, 43, 35),
                    13, if (index == 0) GOLD_DARK else Color.rgb(39, 75, 61))
                setOnClickListener { playEpisode(index) }
            }
            tile.addView(label("♫", 20f, GOLD, true).apply { gravity = Gravity.CENTER })
            tile.addView(label(episodes[index].title, 12f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
            list.addView(tile, LinearLayout.LayoutParams(0, 64.dp(), 1f).apply {
                marginStart = 5.dp(); marginEnd = 5.dp()
            })
        }
        root.addView(list, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)
        connectPlayback()
        handler.post(progressTask)
    }

    private fun connectPlayback() {
        val token = SessionToken(this, android.content.ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                controller = future.get()
                controller?.addListener(object : Player.Listener {
                    override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
                        val i = controller?.currentMediaItemIndex ?: currentIndex
                        if (i in episodes.indices) { currentIndex = i; showEpisode() }
                    }
                    override fun onIsPlayingChanged(isPlaying: Boolean) { playButton.text = if (isPlaying) "Ⅱ" else "▶" }
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_ENDED && currentIndex < episodes.lastIndex) playEpisode(currentIndex + 1)
                    }
                })
                statusView.text = "جاهز للاستماع"
            } catch (_: Exception) { statusView.text = "تعذر الاتصال بمشغّل الصوت" }
        }, Executor { it.run() })
    }

    private fun playEpisode(index: Int) {
        if (index !in episodes.indices) return
        currentIndex = index
        showEpisode()
        val p = controller
        if (p == null) { statusView.text = "انتظر اتصال المشغّل"; return }
        if (android.os.Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            statusView.text = "اسمح بالوصول إلى الملفات ثم اضغط تشغيل"
            requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), 202)
            return
        }
        val audioFile = File(Environment.getExternalStorageDirectory(), "Music/Qisas/${episodes[index].fileName}")
        if (!audioFile.exists()) {
            statusView.text = "انسخ ملفات الصوت إلى مجلد Music/Qisas"
            p.pause(); playButton.text = "▶"; return
        }
        val uri = Uri.fromFile(audioFile)
        val meta = MediaMetadata.Builder().setTitle(episodes[index].title).setArtist("قصص الأنبياء").build()
        p.setMediaItem(MediaItem.Builder().setUri(uri).setMediaMetadata(meta).build())
        p.prepare(); p.play()
        statusView.text = "يعمل الآن • استمع وتدبّر"
    }

    private fun showEpisode() {
        titleView.text = episodes[currentIndex].title
        numberView.text = "القصة 0${currentIndex + 1}  /  0${episodes.size}"
        seekBar.progress = 0; elapsed.text = "00:00"; duration.text = "00:00"
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL; includeFontPadding = false
        }

    private fun roundControl(symbol: String, size: Int, primary: Boolean, action: () -> Unit): TextView =
        TextView(this).apply {
            text = symbol; textSize = if (primary) 27f else 20f; gravity = Gravity.CENTER
            setTextColor(if (primary) Color.rgb(14, 39, 30) else Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(if (primary) GOLD else Color.rgb(38, 83, 65))
                if (primary) setStroke(2.dp(), Color.rgb(244, 220, 163))
            }
            elevation = if (primary) 7.dp().toFloat() else 2.dp().toFloat()
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(size.dp(), size.dp())
        }

    private fun rounded(color: Int, radius: Int, stroke: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = radius.dp().toFloat(); setStroke(1.dp(), stroke)
    }
    private fun space(width: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(width.dp(), 1) }
    private fun Int.dp() = (this * resources.displayMetrics.density).toInt()
    private fun time(ms: Long): String {
        val seconds = (ms / 1000).coerceAtLeast(0)
        return String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60)
    }
    override fun onDestroy() {
        handler.removeCallbacks(progressTask); controller?.release()
        controller = null; controllerFuture = null
        super.onDestroy()
    }
    companion object {
        private val GOLD = Color.rgb(224, 190, 119)
        private val GOLD_DARK = Color.rgb(120, 94, 49)
        private val MUTED = Color.rgb(166, 190, 177)
    }
}
