package com.basilauto.qisas

import android.app.Activity
import android.app.DownloadManager
import android.content.*
import android.net.Uri
import android.os.*
import android.location.Location
import android.location.LocationManager
import android.Manifest
import android.content.pm.PackageManager
import java.util.Calendar
import kotlin.math.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import java.io.*
import java.util.Locale
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.zip.ZipInputStream

// TV dashboard update: large remote focus, live local clock/weather, vertical prayer schedule, rotating faith text.
class MainActivity : Activity() {
    data class Episode(val title: String, val file: File)
    private val batchUrls = (1..3).map { "https://github.com/algaberahmad93-oss/CLOUD-AUTO/releases/download/qisas-library-v1/batch-$it.zip" }
    private val officialTitles = listOf(
        "قصة آدم عليه السلام", "قصة إدريس ونوح عليهما السلام", "قصة إبراهيم عليه السلام",
        "قصة الخضر عليه السلام", "قصة أيوب عليه السلام", "قصة داوود عليه السلام",
        "قصة زكريا ويحيى عليهما السلام", "قصة سليمان والعزير عليهما السلام",
        "قصة شعيب عليه السلام", "قصة صالح عليه السلام", "قصة عيسى عليه السلام",
        "قصة لوط عليه السلام", "قصة محمد ﷺ", "قصة مريم عليها السلام",
        "قصة موسى عليه السلام", "قصة هود عليه السلام", "قصة يوسف عليه السلام",
        "قصة يوشع بن نون عليه السلام", "قصة يونس عليه السلام"
    )
    private fun titleForFile(file: File, sortedIndex: Int): String {
        val number = Regex("\\d+").find(file.nameWithoutExtension)?.value?.toIntOrNull()
        val index = number?.minus(1) ?: sortedIndex
        return officialTitles.getOrNull(index) ?: file.nameWithoutExtension.replace('_', ' ').replace('-', ' ').trim()
    }
    private val resumePrefs by lazy { getSharedPreferences("qisas_resume", MODE_PRIVATE) }
    private var resumeRestored = false
    private val handler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var episodes = mutableListOf<Episode>()
    private var currentIndex = 0
    private val batchDownloadIds = LongArray(3) { -1L }
    private val batchButtons = mutableListOf<TextView>()
    private var polling = false
    private var extracting = false
    private lateinit var titleView: TextView
    private lateinit var numberView: TextView
    private lateinit var statusView: TextView
    private lateinit var playButton: TextView
    private lateinit var stopButton: TextView
    private lateinit var seekBar: SeekBar
    private lateinit var elapsed: TextView
    private lateinit var duration: TextView
    private lateinit var downloadButton: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var prayerView: TextView
    private lateinit var faithView: TextView
    private lateinit var faithTypeView: TextView
    private lateinit var faithSourceView: TextView
    private lateinit var clockView: TextView
    private lateinit var dateView: TextView
    private lateinit var weatherView: TextView
    private var faithIndex = -1
    private val faithRotation = object : Runnable {
        override fun run() { showNextFaithItem(); handler.postDelayed(this, 20_000L) }
    }
    private val clockTask = object : Runnable {
        override fun run() {
            val now = Calendar.getInstance()
            clockView.text = String.format(Locale("ar"), "%02d:%02d", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
            dateView.text = java.text.SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar")).format(now.time)
            handler.postDelayed(this, 1000L)
        }
    }
    private data class FaithItem(val isHadith: Boolean, val text: String, val source: String)
    private val faithItems = mutableListOf<FaithItem>()
    private val faithOrder = mutableListOf<Int>()
    private var faithOrderIndex = 0
    private var currentFaithItem: FaithItem? = null

    private fun faithLabel(item: FaithItem): String {
        if (item.source.trim().startsWith("القرآن الكريم")) return "📗 قرآن"
        return if (item.isHadith) "📖 حديث" else "🤲 دعاء"
    }

    private fun loadFaithContents() {
        faithItems.clear()
        try {
            val raw = assets.open("faith_contents.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val array = org.json.JSONArray(raw)
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val value = item.optString("text", "").trim()
                val source = item.optString("source", "المصدر غير محدد")
                if (value.isNotEmpty() && (value.length <= 100 || source.startsWith("القرآن الكريم"))) {
                    faithItems.add(FaithItem(item.optBoolean("isHadith", false), value, source))
                }
            }
        } catch (_: Exception) { faithItems.clear() }
        faithOrderIndex = 0
        rebuildFaithOrder()
    }

    private fun rebuildFaithOrder() {
        val remaining = faithItems.indices.toMutableList()
        faithOrder.clear()
        var previousCategory = currentFaithItem?.let { faithLabel(it) }
        while (remaining.isNotEmpty()) {
            val alternatives = remaining.filter { faithLabel(faithItems[it]) != previousCategory }
            val pool = if (alternatives.isNotEmpty()) alternatives else remaining
            val chosen = pool.random()
            faithOrder.add(chosen)
            previousCategory = faithLabel(faithItems[chosen])
            remaining.remove(chosen)
        }
        faithOrderIndex = 0
    }

    private fun showNextFaithItem() {
        if (faithItems.isEmpty()) return
        if (faithOrderIndex >= faithOrder.size) rebuildFaithOrder()
        val item = faithItems[faithOrder[faithOrderIndex++]]
        currentFaithItem = item
        faithTypeView.text = faithLabel(item)
        faithView.text = item.text
        faithSourceView.text = item.source
    }

    private lateinit var list: LinearLayout
    private var seeking = false
    private var themeIndex = 0
    private var playbackMode = 0
    private var completedCount = 0
    private var listenedSeconds = 0L
    private var lastListenTick = 0L
    private val accentColor: Int get() = when (themeIndex) {
        1 -> Color.rgb(111, 190, 225)
        2 -> Color.rgb(190, 151, 225)
        3 -> Color.rgb(225, 164, 112)
        else -> defaultGold
    }
    private val backgroundTop: Int get() = when (themeIndex) {
        1 -> Color.rgb(5, 20, 35)
        2 -> Color.rgb(25, 13, 35)
        3 -> Color.rgb(35, 20, 12)
        else -> Color.rgb(5, 23, 20)
    }
    private val backgroundBottom: Int get() = when (themeIndex) {
        1 -> Color.rgb(8, 39, 57)
        2 -> Color.rgb(43, 22, 54)
        3 -> Color.rgb(53, 31, 17)
        else -> Color.rgb(5, 22, 20)
    }

    private val audioDir: File get() = File(getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: filesDir, "QisasAudio")
    private val zipDir: File get() = File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir, "Qisas")
    private val zipFile: File get() = File(zipDir, "al3awadi-qasas-anbiya.zip")

    private val completeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (batchDownloadIds.contains(id)) handleDownloadComplete(id)
        }
    }

    private val progressTask = object : Runnable {
        override fun run() {
            controller?.let { p ->
                if (!seeking) {
                    val total = p.duration.takeIf { it > 0 } ?: 0L
                    val pos = p.currentPosition.coerceAtLeast(0L)
                    seekBar.max = total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt().coerceAtLeast(1)
                    seekBar.progress = pos.coerceAtMost(seekBar.max.toLong()).toInt()
                    elapsed.text = time(pos)
                    duration.text = if (total > 0) time(total) else "00:00"
                    playButton.text = if (p.isPlaying) "Ⅱ" else "▶"
                }
            }
            updateDownloadProgress()
            if (controller?.isPlaying == true) {
                val now = SystemClock.elapsedRealtime()
                if (lastListenTick > 0L) listenedSeconds += ((now - lastListenTick) / 1000L).coerceAtLeast(0L)
                lastListenTick = now
                getSharedPreferences("qisas", MODE_PRIVATE).edit().putLong("listened_seconds", listenedSeconds).apply()
            } else lastListenTick = 0L
                savePlaybackState()
            handler.postDelayed(this, 4000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(5, 23, 20)
        window.navigationBarColor = Color.rgb(5, 23, 20)
        val prefs = getSharedPreferences("qisas", MODE_PRIVATE)
        themeIndex = prefs.getInt("theme_index", 0).coerceIn(0, 3)
        playbackMode = prefs.getInt("playback_mode", 0).coerceIn(0, 2)
        completedCount = prefs.getInt("completed_count", 0)
        listenedSeconds = prefs.getLong("listened_seconds", 0L)
        for (i in 0..2) batchDownloadIds[i] = prefs.getLong("batch_download_$i", -1L)
        registerReceiver(completeReceiver, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE))
        buildInterface()
        refreshEpisodes()
        loadFaithContents()
        showNextFaithItem()
        updatePrayerFromDeviceLocation()
        connectPlayback()
        handler.post(progressTask)
        handler.postDelayed(faithRotation, 20_000L)
        handler.post(clockTask)
        if (batchDownloadIds.any { it > 0 }) updateDownloadProgress()
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(30.dp(), 18.dp(), 30.dp(), 18.dp())
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(backgroundTop, backgroundBottom, backgroundTop))
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(label("قصص الأنبياء", 24f, accentColor, true))
        brand.addView(label("مكتبة نبيل العوضي الصوتية", 11f, MUTED))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        downloadButton = TextView(this).apply {
            text = "⬇ الدفعة 1"
            textSize = 13f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(14, 39, 30))
            setPadding(15.dp(), 10.dp(), 15.dp(), 10.dp())
            background = rounded(accentColor, 22, Color.rgb(245, 220, 163))
            setOnClickListener { startBatchDownload(0) }
        }
        header.addView(downloadButton)
        root.addView(header, LinearLayout.LayoutParams(-1, -2))
        downloadButton.text = "المكتبة اختيارية"
        val batchesRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        for (i in 0..2) {
            val b = TextView(this).apply {
                text = "تنزيل الدفعة ${i+1}"; textSize = 12f; gravity = Gravity.CENTER
                setTextColor(Color.WHITE); setPadding(8.dp(), 9.dp(), 8.dp(), 9.dp())
                background = rounded(Color.rgb(32, 75, 58), 12, accentColor)
                setOnClickListener { startBatchDownload(i) }; isFocusable = true; isFocusableInTouchMode = true; minimumHeight = 54.dp(); onFocusChangeListener = View.OnFocusChangeListener { v, focused -> v.scaleX = if (focused) 1.06f else 1f; v.scaleY = if (focused) 1.06f else 1f; v.background = rounded(if (focused) accentColor else Color.rgb(32,75,58), 12, if (focused) Color.WHITE else accentColor); (v as TextView).setTextColor(if (focused) Color.rgb(12,35,27) else Color.WHITE) }
            }
            batchButtons.add(b)
            batchesRow.addView(b, LinearLayout.LayoutParams(0, 42.dp(), 1f).apply { marginStart = 4.dp(); marginEnd = 4.dp() })
        }
        root.addView(batchesRow, LinearLayout.LayoutParams(-1, 46.dp()))
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(accentColor)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(51, 82, 68))
        }
        root.addView(progressBar, LinearLayout.LayoutParams(-1, 5.dp()).apply { topMargin = 8.dp() })
        statusView = label("اضغط «تنزيل المكتبة» لتحميل القصص وحفظها للاستماع دون إنترنت", 11f, MUTED)
        root.addView(statusView, LinearLayout.LayoutParams(-1, 25.dp()))
        root.addView(View(this).apply { setBackgroundColor(Color.rgb(42, 79, 65)) },
            LinearLayout.LayoutParams(-1, 1.dp()).apply { topMargin = 3.dp(); bottomMargin = 8.dp() })

        val main = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val art = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        art.addView(TextView(this).apply {
            text = "۞"; textSize = 78f; gravity = Gravity.CENTER; setTextColor(accentColor)
            typeface = Typeface.create("serif", Typeface.NORMAL)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(36, 83, 65), Color.rgb(10, 38, 31), Color.rgb(21, 59, 47))).apply {
                shape = GradientDrawable.OVAL; setStroke(2.dp(), Color.rgb(174, 139, 75))
            }
            elevation = 10.dp().toFloat()
        }, LinearLayout.LayoutParams(172.dp(), 172.dp()))
        art.addView(label("حكايات وعِبر", 14f, accentColor, true).apply { gravity = Gravity.CENTER; setPadding(0, 8.dp(), 0, 0) })
        main.addView(art, LinearLayout.LayoutParams(0, -1, 0.85f))

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(18.dp(), 12.dp(), 18.dp(), 10.dp())
            background = rounded(Color.argb(24, 20, 52, 43), 22, Color.TRANSPARENT)
            elevation = 0f
        }
        numberView = label("المكتبة الصوتية", 12f, accentColor, true).apply { gravity = Gravity.CENTER }
        titleView = label("أهلاً بك في قصص الأنبياء", 22f, Color.WHITE, true).apply { gravity = Gravity.CENTER; setPadding(0, 5.dp(), 0, 3.dp()) }
        card.addView(numberView, LinearLayout.LayoutParams(-1, -2))
        card.addView(titleView, LinearLayout.LayoutParams(-1, -2))
        card.addView(label("اختر قصة من القائمة للاستماع", 11f, MUTED).apply { gravity = Gravity.CENTER })
        seekBar = SeekBar(this).apply {
            progressTintList = android.content.res.ColorStateList.valueOf(accentColor)
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.rgb(246, 220, 160))
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(73, 104, 89))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(bar: SeekBar) { seeking = true }
                override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {}
                override fun onStopTrackingTouch(bar: SeekBar) { controller?.seekTo(bar.progress.toLong()); seeking = false }
            })
        }
        card.addView(seekBar, LinearLayout.LayoutParams(-1, 32.dp()))
        val times = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_LTR }
        elapsed = label("00:00", 10f, MUTED)
        duration = label("00:00", 10f, MUTED).apply { gravity = Gravity.END }
        times.addView(elapsed, LinearLayout.LayoutParams(0, -2, 1f))
        times.addView(duration, LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(times)
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; layoutDirection = View.LAYOUT_DIRECTION_LTR; setPadding(0, 7.dp(), 0, 2.dp()) }
        controls.addView(roundControl("⏮", 64, false) { playEpisode(currentIndex - 1) })
        controls.addView(space(14))
        playButton = roundControl("▶", 78, true) {
            val p = controller
            if (p == null) statusView.text = "يتم تجهيز مشغل الصوت..."
            else if (p.isPlaying) p.pause()
            else if (p.mediaItemCount > 0) p.play()
            else playEpisode(currentIndex)
        }
        controls.addView(playButton)
        controls.addView(space(8))
        stopButton = roundControl("■", 62, false) { stopPlaybackAndSave() }
        controls.addView(stopButton)
        controls.addView(space(8))
        controls.addView(roundControl("⏭", 64, false) { playEpisode(currentIndex + 1) })
        card.addView(controls)
        main.addView(card, LinearLayout.LayoutParams(0, -1, 1.55f))
        root.addView(main, LinearLayout.LayoutParams(-1, 0, 1f))
        val infoRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val prayerPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL; setPadding(10.dp(), 5.dp(), 10.dp(), 5.dp()) }
        prayerPanel.addView(label("مواقيت الصلاة", 15f, accentColor, true))
        prayerView = label("الفجر  --:--\nالظهر --:--\nالعصر --:--\nالمغرب --:--\nالعشاء --:--", 13f, Color.WHITE, true)
        prayerPanel.addView(prayerView)
        val faithPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(10.dp(), 5.dp(), 10.dp(), 5.dp()); gravity = Gravity.CENTER_VERTICAL }
        faithTypeView = label("دعاء / حديث", 12f, accentColor, true).apply { gravity = Gravity.CENTER }
        faithView = label("", 15f, Color.WHITE, true).apply { maxLines = 3; gravity = Gravity.CENTER }
        faithSourceView = label("", 9f, MUTED).apply { gravity = Gravity.CENTER; maxLines = 2 }
        faithPanel.addView(faithTypeView)
        faithPanel.addView(faithView, LinearLayout.LayoutParams(-1, 0, 1f))
        faithPanel.addView(faithSourceView)
        faithPanel.addView(focusButton("ذكر آخر", 13f) { showNextFaithItem() }, LinearLayout.LayoutParams(-2, 42.dp()))
        val timePanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(6.dp(), 5.dp(), 6.dp(), 5.dp()) }
        clockView = label("--:--", 26f, accentColor, true).apply { gravity = Gravity.CENTER }
        dateView = label("", 11f, Color.WHITE).apply { gravity = Gravity.CENTER; maxLines = 2 }
        weatherView = label("الطقس: جارٍ التحديث…", 12f, Color.WHITE, true).apply { gravity = Gravity.CENTER; maxLines = 2 }
        timePanel.addView(clockView); timePanel.addView(dateView); timePanel.addView(weatherView)
        infoRow.addView(prayerPanel, LinearLayout.LayoutParams(0, -1, 0.95f))
        infoRow.addView(faithPanel, LinearLayout.LayoutParams(0, -1, 1.15f))
        infoRow.addView(timePanel, LinearLayout.LayoutParams(0, -1, 0.9f))
        root.addView(infoRow, LinearLayout.LayoutParams(-1, 154.dp()))

        val listHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(2.dp(), 8.dp(), 2.dp(), 6.dp()) }
        listHeader.addView(label("حلقات المكتبة", 14f, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
        listHeader.addView(label("اسحب جانبياً لاستعراض الحلقات", 10f, MUTED))
        root.addView(listHeader)
        val horizontal = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = true; setFillViewport(false) }
        list = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        horizontal.addView(list)
        root.addView(horizontal, LinearLayout.LayoutParams(-1, 76.dp()))
        setContentView(root)
    }

    private fun startBatchDownload(batch: Int) {
        if (batch !in 0..2) return
        val already = audioDir.listFiles()?.any { it.isFile && it.extension.equals("mp3", true) && batchFileMatches(it.name, batch) } == true
        if (already) { statusView.text = "الدفعة ${batch+1} موجودة على الجهاز وتعمل دون إنترنت."; return }
        if (batchDownloadIds[batch] > 0) { statusView.text = "تنزيل الدفعة ${batch+1} جارٍ بالفعل."; return }
        zipDir.mkdirs(); audioDir.mkdirs()
        val free = android.os.StatFs((getExternalFilesDir(null) ?: filesDir).absolutePath).availableBytes
        if (free < 180L * 1024L * 1024L) { statusView.text = "المساحة المتاحة قليلة. وفر مساحة ثم أعد المحاولة."; return }
        try {
            val target = File(zipDir, "batch-${batch+1}.zip")
            val request = DownloadManager.Request(Uri.parse(batchUrls[batch]))
                .setTitle("قصص الأنبياء - الدفعة ${batch+1}")
                .setDescription("تنزيل اختياري لقصص الأنبياء")
                .setMimeType("application/zip").setAllowedOverMetered(true)
                .setAllowedOverRoaming(false).setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setDestinationUri(Uri.fromFile(target))
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            val id = manager.enqueue(request)
            batchDownloadIds[batch] = id
            getSharedPreferences("qisas", MODE_PRIVATE).edit().putLong("batch_download_$batch", id).apply()
            batchButtons[batch].text = "جارٍ تنزيل ${batch+1}"
            statusView.text = "بدأ تنزيل الدفعة ${batch+1}. بقية المكتبة متاحة دون انتظار."
            progressBar.progress = 0
        } catch (e: Exception) { statusView.text = "تعذر بدء تنزيل الدفعة. تحقق من الإنترنت." }
    }

    private fun batchFileMatches(name: String, batch: Int): Boolean {
        val n = Regex("\\d+").find(name)?.value?.toIntOrNull() ?: return false
        return when(batch) { 0 -> n in 1..7; 1 -> n in 8..13; else -> n in 14..19 }
    }

    private fun updateDownloadProgress() {
        val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        for (batch in 0..2) {
            val id = batchDownloadIds[batch]
            if (id <= 0) continue
            val cursor = manager.query(DownloadManager.Query().setFilterById(id)) ?: continue
            cursor.use {
                if (!it.moveToFirst()) return@use
                val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val downloaded = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                if (total > 0) {
                    val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                    progressBar.progress = pct
                    statusView.text = "الدفعة ${batch+1}: $pct% • ${formatMb(downloaded)} / ${formatMb(total)}"
                }
                if (status == DownloadManager.STATUS_SUCCESSFUL) handler.post { handleDownloadComplete(id) }
                if (status == DownloadManager.STATUS_FAILED) {
                    val reason = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                    statusView.text = "فشل تنزيل الدفعة ${batch+1} (رمز $reason). أعد المحاولة."
                    batchButtons[batch].text = "إعادة الدفعة ${batch+1}"
                    batchDownloadIds[batch] = -1L
                    getSharedPreferences("qisas", MODE_PRIVATE).edit().remove("batch_download_$batch").apply()
                }
            }
        }
    }

    private fun handleDownloadComplete(id: Long) {
        val batch = batchDownloadIds.indexOf(id)
        if (batch !in 0..2 || extracting) return
        val zip = File(zipDir, "batch-${batch+1}.zip")
        if (!zip.exists()) return
        val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        val c = manager.query(DownloadManager.Query().setFilterById(id)) ?: return
        var success = false
        c.use { if (it.moveToFirst()) success = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL }
        if (!success) return
        extracting = true
        statusView.text = "اكتمل تنزيل الدفعة ${batch+1}. جارٍ تجهيز القصص..."
        worker.execute {
            try {
                extractMp3Files(zip, batch)
                handler.post {
                    extracting = false
                    refreshEpisodes()
                    batchButtons[batch].text = "الدفعة ${batch+1} ✓"
                    statusView.text = "تم تجهيز الدفعة ${batch+1}. يمكنك الاستماع إليها دون إنترنت."
                    getSharedPreferences("qisas", MODE_PRIVATE).edit().remove("batch_download_$batch").apply()
                    batchDownloadIds[batch] = -1L
                }
            } catch (e: Exception) {
                handler.post {
                    extracting = false
                    statusView.text = "تعذر فك ضغط الدفعة ${batch+1}. أعد تنزيلها."
                    batchButtons[batch].text = "إعادة الدفعة ${batch+1}"
                }
            }
        }
    }

    private fun extractMp3Files(zipFile: File, batch: Int) {
        val temp = File(audioDir.parentFile, "QisasAudio_tmp_${batch+1}")
        temp.deleteRecursively(); temp.mkdirs()
        var count = 0
        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            val buffer = ByteArray(64 * 1024)
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.lowercase(Locale.ROOT).endsWith(".mp3")) {
                    val base = entry.name.substringAfterLast('/').substringAfterLast('\\')
                    if (base.isNotBlank()) {
                        val out = File(temp, base)
                        FileOutputStream(out).use { fos -> while (true) { val n = zis.read(buffer); if (n <= 0) break; fos.write(buffer, 0, n) } }
                        count++
                    }
                }
                zis.closeEntry(); entry = zis.nextEntry
            }
        }
        if (count == 0) throw IOException("No MP3 files in batch")
        audioDir.mkdirs()
        temp.listFiles()?.forEach { src -> src.copyTo(File(audioDir, src.name), overwrite = true) }
        temp.deleteRecursively(); zipFile.delete()
    }

    private fun refreshEpisodes() {
        episodes = (audioDir.listFiles()?.filter { it.isFile && it.extension.equals("mp3", true) } ?: emptyList())
            .sortedWith(compareBy<File> { it.name.filter(Char::isDigit).toIntOrNull() ?: Int.MAX_VALUE }.thenBy { it.name.lowercase(Locale.ROOT) })
            .mapIndexed { index, file -> Episode(titleForFile(file, index), file) }
            .toMutableList()
        list.removeAllViews()
        episodes.forEachIndexed { index, ep ->
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                setPadding(10.dp(), 7.dp(), 10.dp(), 7.dp())
                background = rounded(if (index == currentIndex) Color.argb(190, 44, 83, 62) else Color.argb(105, 14, 43, 35), 13, if (index == currentIndex) accentColor else Color.argb(120, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)))
                setOnClickListener { playEpisode(index) }; isFocusable = true; isFocusableInTouchMode = true; minimumHeight = 82.dp(); onFocusChangeListener = View.OnFocusChangeListener { v, focused -> v.alpha = 1f; v.scaleX = if (focused) 1.07f else 1f; v.scaleY = if (focused) 1.07f else 1f; v.background = rounded(if (focused) accentColor else Color.argb(105,14,43,35), 13, if (focused) Color.WHITE else accentColor) }
            }
            tile.addView(label("♫", 18f, accentColor, true).apply { gravity = Gravity.CENTER })
            tile.addView(label(ep.title, 11f, Color.WHITE, true).apply { gravity = Gravity.CENTER; maxLines = 2 })
            list.addView(tile, LinearLayout.LayoutParams(190.dp(), 88.dp()).apply { marginStart = 5.dp(); marginEnd = 5.dp() })
        }
        if (episodes.isNotEmpty()) {
            numberView.text = "${episodes.size} تسجيلاً صوتياً"
            titleView.text = "اختر القصة التي تريد سماعها"
            statusView.text = "تم تنزيل ${episodes.size} قصة • يمكنك تنزيل الدفعات الأخرى اختيارياً."
        } else {
            numberView.text = "مكتبة صوتية كاملة"
            titleView.text = "قصص الأنبياء"
            statusView.text = "اختر أي دفعة لتنزيلها اختيارياً؛ يمكنك استخدام التطبيق الآن."
        }
    }

    private fun connectPlayback() {
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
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
                        if (state == Player.STATE_ENDED) handleEpisodeEnded()
                    }
                })
                restoreLastPlayback()
            } catch (_: Exception) { statusView.text = "تعذر تشغيل مشغل الصوت" }
        }, Executor { it.run() })
    }

    private fun handleEpisodeEnded() {
        completedCount++
        getSharedPreferences("qisas", MODE_PRIVATE).edit().putInt("completed_count", completedCount).apply()
        when (playbackMode) {
            1 -> playEpisode(currentIndex)
            0 -> if (currentIndex < episodes.lastIndex) playEpisode(currentIndex + 1)
                 else statusView.text = "انتهت آخر قصة في المكتبة."
            else -> statusView.text = "انتهت القصة. اختر قصة أخرى للاستماع."
        }
    }

    private fun playbackModeLabel() = when (playbackMode) {
        1 -> "🔁 تكرار القصة"
        2 -> "⏹ إيقاف عند النهاية"
        else -> "⏭ انتقال تلقائي"
    }

    private fun showThemePicker() {
        val names = arrayOf("أخضر وذهبي", "أزرق ليلي", "بنفسجي", "نحاسي")
        android.app.AlertDialog.Builder(this).setTitle("اختر مظهر التطبيق")
            .setSingleChoiceItems(names, themeIndex) { dialog, which ->
                themeIndex = which
                getSharedPreferences("qisas", MODE_PRIVATE).edit().putInt("theme_index", which).apply()
                dialog.dismiss(); recreate()
            }.setNegativeButton("إلغاء", null).show()
    }

    private fun showPlaybackModePicker() {
        val labels = arrayOf("انتقال تلقائي للقصة التالية", "تكرار القصة الحالية", "إيقاف عند نهاية القصة")
        android.app.AlertDialog.Builder(this).setTitle("طريقة تشغيل القصص")
            .setSingleChoiceItems(labels, playbackMode) { dialog, which ->
                playbackMode = which
                getSharedPreferences("qisas", MODE_PRIVATE).edit().putInt("playback_mode", which).apply()
                dialog.dismiss(); recreate()
            }.setNegativeButton("إلغاء", null).show()
    }

    private fun playEpisode(index: Int) {
        if (index !in episodes.indices) return
        currentIndex = index
        showEpisode()
        val p = controller ?: run { statusView.text = "يتم تجهيز مشغل الصوت..."; return }
        val ep = episodes[index]
        val metadata = MediaMetadata.Builder().setTitle(ep.title).setArtist("قصص الأنبياء - نبيل العوضي").build()
        p.setMediaItem(MediaItem.Builder().setUri(Uri.fromFile(ep.file)).setMediaMetadata(metadata).build())
        p.prepare(); p.play()
        savePlaybackState()
        statusView.text = "يعمل الآن • استمع وتدبّر"
        refreshTileSelection()
    }

    private fun refreshTileSelection() {
        for (i in 0 until list.childCount) {
            val tile = list.getChildAt(i)
            tile.background = rounded(if (i == currentIndex) Color.argb(190, 44, 83, 62) else Color.argb(105, 14, 43, 35), 13, if (i == currentIndex) accentColor else Color.argb(120, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)))
        }
    }

    private fun stopPlaybackAndSave() {
        savePlaybackState()
        resumePrefs.edit().putBoolean("was_playing", false).apply()
        controller?.stop()
        controller?.clearMediaItems()
        playButton.text = "▶"
        statusView.text = "تم إيقاف القصة وحفظ موضع التوقف."
    }

    private fun savePlaybackState() {
        val p = controller ?: return
        if (p.mediaItemCount == 0) return
        val index = p.currentMediaItemIndex.takeIf { it in episodes.indices } ?: return
        val file = episodes.getOrNull(index)?.file ?: return
        resumePrefs.edit().putString("file_name", file.name)
            .putLong("position_ms", p.currentPosition.coerceAtLeast(0L))
            .putBoolean("was_playing", p.isPlaying).apply()
    }

    private fun restoreLastPlayback() {
        if (resumeRestored || episodes.isEmpty()) return
        val name = resumePrefs.getString("file_name", null) ?: return
        val index = episodes.indexOfFirst { it.file.name == name }
        if (index < 0) return
        resumeRestored = true
        currentIndex = index
        val ep = episodes[index]
        val metadata = MediaMetadata.Builder().setTitle(ep.title).setArtist("قصص الأنبياء - نبيل العوضي").build()
        val p = controller ?: return
        p.setMediaItem(MediaItem.Builder().setUri(Uri.fromFile(ep.file)).setMediaMetadata(metadata).build())
        p.prepare()
        p.seekTo(resumePrefs.getLong("position_ms", 0L))
        showEpisode()
        refreshTileSelection()
        val resume = resumePrefs.getBoolean("was_playing", false)
        statusView.text = "تم استرجاع القصة وموضع الاستماع السابق."
        if (resume) p.play()
    }

    private fun showEpisode() {
        if (episodes.isEmpty() || currentIndex !in episodes.indices) return
        titleView.text = episodes[currentIndex].title
        numberView.text = "القصة ${currentIndex + 1} / ${episodes.size}"
        seekBar.progress = 0; elapsed.text = "00:00"; duration.text = "00:00"
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply { this.text = text; textSize = size; setTextColor(color); if (bold) setTypeface(typeface, Typeface.BOLD); gravity = Gravity.CENTER_VERTICAL; includeFontPadding = false }

    private fun focusButton(text: String, size: Float, action: () -> Unit): TextView =
        TextView(this).apply {
            this.text = text; textSize = size; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); setPadding(18.dp(), 8.dp(), 18.dp(), 8.dp())
            background = rounded(Color.rgb(38, 83, 65), 14, Color.TRANSPARENT)
            isFocusable = true; isFocusableInTouchMode = true; minimumHeight = 54.dp()
            onFocusChangeListener = View.OnFocusChangeListener { v, focused -> v.alpha = 1f; v.scaleX = if (focused) 1.08f else 1f; v.scaleY = if (focused) 1.08f else 1f; v.background = rounded(if (focused) accentColor else Color.rgb(38,83,65), 14, if (focused) Color.WHITE else Color.TRANSPARENT); (v as TextView).setTextColor(if (focused) Color.rgb(12,35,27) else Color.WHITE) }
            setOnClickListener { action() }
        }

    private fun showNextFaithItem() {
        faithIndex = (faithIndex + 1) % faithItems.size
        val item = faithItems[faithIndex]
        faithView.text = "${item.first}: ${item.second}\n${item.third}"
    }

    private fun updatePrayerFromDeviceLocation() {
        val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) {
            prayerView.text = "اسمح للتطبيق باستخدام موقع الجهاز لحساب المواقيت."
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 71)
            return
        }
        try {
            val lm = getSystemService(LOCATION_SERVICE) as LocationManager
            val loc = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .mapNotNull { provider -> try { if (lm.isProviderEnabled(provider)) lm.getLastKnownLocation(provider) else null } catch (_: SecurityException) { null } }
                .maxByOrNull { it.time }
            if (loc == null) {
                prayerView.text = "جارٍ انتظار موقع الجهاز… تأكد من تفعيل الموقع."
                val provider = if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) LocationManager.NETWORK_PROVIDER else LocationManager.GPS_PROVIDER
                lm.requestSingleUpdate(provider, object : android.location.LocationListener {
                    override fun onLocationChanged(location: Location) {
                        prayerView.text = prayerTimesText(location)
                        updateWeather(location)
                    }
                    @Deprecated("Deprecated in Android")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                }, Looper.getMainLooper())
            } else { prayerView.text = prayerTimesText(loc); updateWeather(loc) }
        } catch (_: Exception) { prayerView.text = "تعذر تحديد الموقع حالياً." }
    }

    private fun prayerTimesText(loc: Location): String =
        "الفجر  ${prayerTime(loc, 18.0, true)}\\nالظهر  ${prayerTime(loc, 0.0, false)}\\nالعصر  ${asrTime(loc)}\\nالمغرب ${prayerTime(loc, 0.833, false)}\\nالعشاء ${prayerTime(loc, 17.0, false)}"

    private fun updateWeather(loc: Location) {
        worker.execute {
            try {
                val url = java.net.URL("https://api.open-meteo.com/v1/forecast?latitude=${loc.latitude}&longitude=${loc.longitude}&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code&timezone=auto")
                val connection = (url.openConnection() as java.net.HttpURLConnection).apply { connectTimeout = 8000; readTimeout = 8000 }
                val json = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val current = org.json.JSONObject(json).getJSONObject("current")
                val temp = current.optDouble("temperature_2m", Double.NaN)
                val feels = current.optDouble("apparent_temperature", Double.NaN)
                val code = current.optInt("weather_code", -1)
                val humidity = current.optInt("relative_humidity_2m", -1)
                val description = when (code) {
                    0 -> "سماء صافية"; 1, 2 -> "غائم جزئياً"; 3 -> "غائم"
                    45, 48 -> "ضباب"; 51, 53, 55, 56, 57 -> "رذاذ"
                    61, 63, 65, 66, 67, 80, 81, 82 -> "أمطار"
                    71, 73, 75, 77, 85, 86 -> "ثلوج"; 95, 96, 99 -> "عواصف رعدية"
                    else -> "حالة الطقس"
                }
                val result = if (temp.isNaN()) "الطقس غير متاح" else "$description • ${temp.toInt()}° • محسوسة ${feels.toInt()}° • رطوبة $humidity%"
                runOnUiThread { weatherView.text = result }
            } catch (_: Exception) { runOnUiThread { weatherView.text = "تعذر تحديث الطقس" } }
        }
    }

    private fun prayerTime(loc: Location, angle: Double, morning: Boolean): String {
        val cal = Calendar.getInstance()
        val day = cal.get(Calendar.DAY_OF_YEAR)
        val n = 2.0 * Math.PI / 365.0 * (day - 1)
        val decl = 0.006918 - 0.399912*cos(n) + 0.070257*sin(n) - 0.006758*cos(2*n) + 0.000907*sin(2*n) - 0.002697*cos(3*n) + 0.00148*sin(3*n)
        val b = 2.0 * Math.PI * (day - 81) / 364.0
        val eq = 9.87*sin(2*b) - 7.53*cos(b) - 1.5*sin(b)
        val noon = 12.0 + cal.timeZone.getOffset(System.currentTimeMillis()) / 3600000.0 - loc.longitude/15.0 - eq/60.0
        if (angle == 0.0) return clockTime(noon)
        val lat = Math.toRadians(loc.latitude)
        val a = Math.toRadians(angle)
        val rawCosH = (sin(a) - sin(lat)*sin(decl)) / (cos(lat)*cos(decl))
        if (rawCosH < -1.0 || rawCosH > 1.0) {
            val sunCos = ((sin(Math.toRadians(0.833)) - sin(lat)*sin(decl)) / (cos(lat)*cos(decl))).coerceIn(-1.0, 1.0)
            val sunHour = Math.toDegrees(acos(sunCos))/15.0
            val sunrise = noon - sunHour
            val sunset = noon + sunHour
            val nightPart = (24.0 - 2.0*sunHour) * angle/60.0
            return clockTime(if (morning) sunrise-nightPart else sunset+nightPart)
        }
        val h = Math.toDegrees(acos(rawCosH))/15.0
        return clockTime(noon + if (morning) -h else h)
    }

    private fun asrTime(loc: Location): String {
        val cal = Calendar.getInstance()
        val day = cal.get(Calendar.DAY_OF_YEAR)
        val n = 2.0 * Math.PI / 365.0 * (day - 1)
        val d = 0.006918 - 0.399912*cos(n) + 0.070257*sin(n) - 0.006758*cos(2*n) + 0.000907*sin(2*n) - 0.002697*cos(3*n) + 0.00148*sin(3*n)
        val lat = Math.toRadians(loc.latitude)
        val angle = atan(1.0/(1.0+tan(abs(lat-d))))
        val noon = 12.0 + cal.timeZone.getOffset(System.currentTimeMillis())/3600000.0 - loc.longitude/15.0
        val h = Math.toDegrees(acos(((sin(angle)-sin(lat)*sin(d))/(cos(lat)*cos(d))).coerceIn(-1.0,1.0)))/15.0
        return clockTime(noon+h)
    }

    private fun clockTime(value: Double): String {
        val minutes = ((value*60.0).roundToInt() % 1440 + 1440) % 1440
        return String.format(Locale.US, "%02d:%02d", minutes/60, minutes%60)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 71) updatePrayerFromDeviceLocation()
    }

    private fun roundControl(symbol: String, size: Int, primary: Boolean, action: () -> Unit): TextView =
        TextView(this).apply {
            text = symbol; textSize = if (primary) 27f else 20f; gravity = Gravity.CENTER
            setTextColor(if (primary) Color.rgb(14, 39, 30) else Color.WHITE)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (primary) accentColor else Color.rgb(38, 83, 65)); if (primary) setStroke(2.dp(), Color.rgb(244, 220, 163)) }
            elevation = if (primary) 7.dp().toFloat() else 2.dp().toFloat()
            setOnClickListener { action() }; isFocusable = true; isFocusableInTouchMode = true; minWidth = size.dp(); minHeight = size.dp(); layoutParams = LinearLayout.LayoutParams(size.dp(), size.dp()); onFocusChangeListener = View.OnFocusChangeListener { v, focused -> v.alpha = 1f; v.scaleX = if (focused) 1.10f else 1f; v.scaleY = if (focused) 1.10f else 1f; v.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (focused) accentColor else Color.rgb(38,83,65)); if (focused) setStroke(3.dp(), Color.WHITE) }; (v as TextView).setTextColor(if (focused && !primary) Color.rgb(12,35,27) else if (primary) Color.rgb(14,39,30) else Color.WHITE) }
        }
    private fun rounded(color: Int, radius: Int, stroke: Int) = GradientDrawable().apply { setColor(color); cornerRadius = radius.dp().toFloat(); if (stroke != Color.TRANSPARENT) setStroke(1.dp(), stroke) }
    private fun space(width: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(width.dp(), 1) }
    private fun Int.dp() = (this * resources.displayMetrics.density).toInt()
    private fun time(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return String.format(Locale.US, "%02d:%02d", s / 60, s % 60) }
    private fun formatMb(bytes: Long) = String.format(Locale.US, "%.0f MB", bytes / (1024.0 * 1024.0))

    override fun onStop() {
        savePlaybackState()
        super.onStop()
    }

    override fun onDestroy() {
        savePlaybackState()
        handler.removeCallbacks(progressTask)
        handler.removeCallbacks(faithRotation)
        handler.removeCallbacks(clockTask)
        try { unregisterReceiver(completeReceiver) } catch (_: Exception) {}
        controller?.release(); controller = null; controllerFuture = null
        worker.shutdown()
        super.onDestroy()
    }
    companion object {
        private val defaultGold = Color.rgb(224, 190, 119)
        private val MUTED = Color.rgb(166, 190, 177)
    }
}
