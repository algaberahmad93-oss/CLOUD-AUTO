package com.basilauto.qisas

import android.app.Activity
import android.app.DownloadManager
import android.content.*
import android.net.Uri
import android.os.*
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

class MainActivity : Activity() {
    data class Episode(val title: String, val file: File)
    private val sharedUrl = "https://www.dropbox.com/scl/fi/40d0hlu9acm78xeg1t1p2/al3awadi-qasas-anbiya.zip?rlkey=9z2efozydvmlig7rpvknv6x8u&dl=1"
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
    private var downloadId = -1L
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
    private lateinit var list: LinearLayout
    private var seeking = false
    private var themeIndex = 0
    private var playbackMode = 0
    private var completedCount = 0
    private var listenedSeconds = 0L
    private var lastListenTick = 0L
    private lateinit var statsView: TextView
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
            if (id == downloadId) handleDownloadComplete(id)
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
            updateStats()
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
        downloadId = prefs.getLong("download_id", -1L)
        registerReceiver(completeReceiver, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE))
        buildInterface()
        refreshEpisodes()
        connectPlayback()
        handler.post(progressTask)
        if (downloadId > 0) updateDownloadProgress()
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22.dp(), 12.dp(), 22.dp(), 10.dp())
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
            text = "⬇ تنزيل المكتبة"
            textSize = 13f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(14, 39, 30))
            setPadding(15.dp(), 10.dp(), 15.dp(), 10.dp())
            background = rounded(accentColor, 22, Color.rgb(245, 220, 163))
            setOnClickListener { startLibraryDownload() }
        }
        header.addView(downloadButton)
        root.addView(header, LinearLayout.LayoutParams(-1, -2))
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(accentColor)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(51, 82, 68))
        }
        root.addView(progressBar, LinearLayout.LayoutParams(-1, 5.dp()).apply { topMargin = 8.dp() })
        statusView = label("اضغط «تنزيل المكتبة» لتحميل القصص وحفظها للاستماع دون إنترنت", 11f, MUTED)
        root.addView(statusView, LinearLayout.LayoutParams(-1, 25.dp()))
        val optionsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val themeButton = label("🎨 الثيمات", 11f, accentColor, true).apply {
            gravity = Gravity.CENTER; setPadding(9.dp(), 6.dp(), 9.dp(), 6.dp())
            background = rounded(Color.argb(95, 255, 255, 255), 12, accentColor)
            setOnClickListener { showThemePicker() }
        }
        val modeButton = label(playbackModeLabel(), 11f, accentColor, true).apply {
            gravity = Gravity.CENTER; setPadding(9.dp(), 6.dp(), 9.dp(), 6.dp())
            background = rounded(Color.argb(95, 255, 255, 255), 12, accentColor)
            setOnClickListener { showPlaybackModePicker() }
        }
        statsView = label("القصص: " + episodes.size + " • مكتملة: " + completedCount + " • " + (listenedSeconds / 60) + " د", 10f, MUTED)
        optionsRow.addView(themeButton); optionsRow.addView(space(7))
        optionsRow.addView(modeButton); optionsRow.addView(space(8))
        optionsRow.addView(statsView, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(optionsRow, LinearLayout.LayoutParams(-1, 34.dp()))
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
            background = rounded(Color.argb(142, 20, 52, 43), 22, Color.argb(190, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)))
            elevation = 5.dp().toFloat()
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
        controls.addView(roundControl("⏮", 48, false) { playEpisode(currentIndex - 1) })
        controls.addView(space(14))
        playButton = roundControl("▶", 66, true) {
            val p = controller
            if (p == null) statusView.text = "يتم تجهيز مشغل الصوت..."
            else if (p.isPlaying) p.pause()
            else if (p.mediaItemCount > 0) p.play()
            else playEpisode(currentIndex)
        }
        controls.addView(playButton)
        controls.addView(space(8))
        stopButton = roundControl("■", 42, false) { stopPlaybackAndSave() }
        controls.addView(stopButton)
        controls.addView(space(8))
        controls.addView(roundControl("⏭", 48, false) { playEpisode(currentIndex + 1) })
        card.addView(controls)
        main.addView(card, LinearLayout.LayoutParams(0, -1, 1.55f))
        root.addView(main, LinearLayout.LayoutParams(-1, 0, 1f))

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

    private fun startLibraryDownload() {
        if (episodes.isNotEmpty()) {
            statusView.text = "المكتبة جاهزة ومحفوظة على الجهاز؛ تعمل دون إنترنت."
            return
        }
        zipDir.mkdirs()
        audioDir.parentFile?.mkdirs()
        val free = android.os.StatFs((getExternalFilesDir(null) ?: filesDir).absolutePath).availableBytes
        if (free < 1100L * 1024L * 1024L) {
            statusView.text = "المساحة المتاحة قليلة. وفر نحو 1.1 جيجابايت ثم أعد المحاولة."
            return
        }
        try {
            val request = DownloadManager.Request(Uri.parse(sharedUrl))
                .setTitle("قصص الأنبياء - تنزيل المكتبة")
                .setDescription("تنزيل التسجيلات الصوتية كاملة")
                .setMimeType("application/zip")
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setDestinationUri(Uri.fromFile(zipFile))
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            downloadId = manager.enqueue(request)
            getSharedPreferences("qisas", MODE_PRIVATE).edit().putLong("download_id", downloadId).apply()
            statusView.text = "بدأ تنزيل المكتبة... يمكنك ترك التطبيق مفتوحاً."
            downloadButton.text = "جاري التنزيل"
            progressBar.progress = 0
            polling = true
        } catch (e: Exception) {
            statusView.text = "تعذر بدء التنزيل: تحقق من اتصال الإنترنت."
        }
    }

    private fun updateDownloadProgress() {
        if (downloadId <= 0 || episodes.isNotEmpty()) return
        val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        val cursor = manager.query(DownloadManager.Query().setFilterById(downloadId)) ?: return
        cursor.use {
            if (!it.moveToFirst()) return
            val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val downloaded = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            if (total > 0) {
                val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                progressBar.progress = pct
                statusView.text = "تنزيل المكتبة الصوتية: $pct%  •  ${formatMb(downloaded)} / ${formatMb(total)}"
            } else if (status == DownloadManager.STATUS_RUNNING) statusView.text = "جارٍ الاتصال بمصدر التسجيلات..."
            if (status == DownloadManager.STATUS_SUCCESSFUL && !extracting && zipFile.exists()) {
                handler.post { handleDownloadComplete(downloadId) }
            }
            if (status == DownloadManager.STATUS_FAILED) {
                val reason = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                statusView.text = "فشل التنزيل (رمز $reason). اضغط تنزيل المكتبة للمحاولة مجدداً."
                downloadButton.text = "إعادة التنزيل"
                downloadId = -1L
                getSharedPreferences("qisas", MODE_PRIVATE).edit().remove("download_id").apply()
            }
        }
    }

    private fun handleDownloadComplete(id: Long) {
        val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        val c = manager.query(DownloadManager.Query().setFilterById(id)) ?: return
        var success = false
        c.use { if (it.moveToFirst()) success = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL }
        if (!success || extracting) {
            if (!success) {
                statusView.text = "لم يكتمل التنزيل. تحقق من الإنترنت ثم أعد المحاولة."
                downloadButton.text = "إعادة التنزيل"
            }
            return
        }
        extracting = true
        statusView.text = "اكتمل التنزيل. جارٍ تجهيز ملفات الصوت..."
        progressBar.progress = 100
        worker.execute {
            try {
                extractMp3Files()
                handler.post {
                    refreshEpisodes()
                    downloadButton.text = "المكتبة محفوظة"
                    statusView.text = "اكتمل تجهيز ${episodes.size} قصة. يمكنك الاستماع دون إنترنت."
                    getSharedPreferences("qisas", MODE_PRIVATE).edit().remove("download_id").apply()
                    downloadId = -1L
                }
            } catch (e: Exception) {
                handler.post {
                    extracting = false
                    statusView.text = "تعذر فك ضغط المكتبة. أعد التنزيل بعد التأكد من المساحة."
                    downloadButton.text = "إعادة المحاولة"
                }
            }
        }
    }

    private fun extractMp3Files() {
        val temp = File(audioDir.parentFile, "QisasAudio_tmp")
        temp.deleteRecursively()
        temp.mkdirs()
        var count = 0
        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            val buffer = ByteArray(64 * 1024)
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.lowercase(Locale.ROOT).endsWith(".mp3")) {
                    val base = entry.name.substringAfterLast('/').substringAfterLast('\\')
                    if (base.isNotBlank()) {
                        var out = File(temp, base)
                        var suffix = 2
                        while (out.exists()) { out = File(temp, "${base.substringBeforeLast('.')}_$suffix.mp3"); suffix++ }
                        FileOutputStream(out).use { fos ->
                            while (true) { val n = zis.read(buffer); if (n <= 0) break; fos.write(buffer, 0, n) }
                        }
                        count++
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        if (count == 0) throw IOException("No MP3 files found")
        audioDir.deleteRecursively()
        if (!temp.renameTo(audioDir)) {
            audioDir.mkdirs()
            temp.listFiles()?.forEach { it.copyTo(File(audioDir, it.name), overwrite = true) }
            temp.deleteRecursively()
        }
        zipFile.delete()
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
                setOnClickListener { playEpisode(index) }
            }
            tile.addView(label("♫", 18f, accentColor, true).apply { gravity = Gravity.CENTER })
            tile.addView(label(ep.title, 11f, Color.WHITE, true).apply { gravity = Gravity.CENTER; maxLines = 2 })
            list.addView(tile, LinearLayout.LayoutParams(150.dp(), 66.dp()).apply { marginStart = 5.dp(); marginEnd = 5.dp() })
        }
        updateStats()
        if (episodes.isNotEmpty()) {
            numberView.text = "${episodes.size} تسجيلاً صوتياً"
            titleView.text = "اختر القصة التي تريد سماعها"
            if (downloadId <= 0) {
                statusView.text = "المكتبة محفوظة على الجهاز • تعمل دون إنترنت"
                downloadButton.text = "المكتبة جاهزة"
                progressBar.progress = 100
            }
        } else {
            numberView.text = "مكتبة صوتية كاملة"
            titleView.text = "قصص الأنبياء"
            if (downloadId <= 0) statusView.text = "اضغط تنزيل المكتبة لتحميل القصص وحفظها دون إنترنت"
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
        updateStats()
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

    private fun updateStats() {
        if (!::statsView.isInitialized) return
        statsView.text = "القصص: " + episodes.size + " • مكتملة: " + completedCount + " • " + (listenedSeconds / 60) + " د"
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
    private fun roundControl(symbol: String, size: Int, primary: Boolean, action: () -> Unit): TextView =
        TextView(this).apply {
            text = symbol; textSize = if (primary) 27f else 20f; gravity = Gravity.CENTER
            setTextColor(if (primary) Color.rgb(14, 39, 30) else Color.WHITE)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (primary) accentColor else Color.rgb(38, 83, 65)); if (primary) setStroke(2.dp(), Color.rgb(244, 220, 163)) }
            elevation = if (primary) 7.dp().toFloat() else 2.dp().toFloat()
            setOnClickListener { action() }; layoutParams = LinearLayout.LayoutParams(size.dp(), size.dp())
        }
    private fun rounded(color: Int, radius: Int, stroke: Int) = GradientDrawable().apply { setColor(color); cornerRadius = radius.dp().toFloat(); setStroke(1.dp(), stroke) }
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
