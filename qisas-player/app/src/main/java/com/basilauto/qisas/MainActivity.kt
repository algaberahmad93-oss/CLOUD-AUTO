package com.basilauto.qisas

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.*
import android.net.Uri
import android.os.*
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.content.pm.PackageManager
import android.location.Geocoder
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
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
    private lateinit var playerStateView: TextView
    private lateinit var numberView: TextView
    private lateinit var statusView: TextView
    private lateinit var playButton: TextView
    private lateinit var seekBar: SeekBar
    private lateinit var elapsed: TextView
    private lateinit var duration: TextView
    private lateinit var downloadButton: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var locationInfo: TextView
    private lateinit var countdownInfo: TextView
    private var nextPrayerAtMillis = 0L
    private var nextPrayerName = ""
    private lateinit var list: LinearLayout
    private var seeking = false
    private var lastPositionSaveAt = 0L
    private var resumePromptShown = false
    private val equalizerAnimations = mutableListOf<ObjectAnimator>()
    private var discPulse: ObjectAnimator? = null
    private var discView: View? = null

    data class FaithContent(val isHadith: Boolean, val text: String, val source: String)
    private lateinit var duaTextView: TextView
    private lateinit var duaSourceView: TextView
    private lateinit var contentKindView: TextView
    private var faithContentIndex = -1
    private val faithContents = listOf(
        FaithContent(false, "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً وَقِنَا عَذَابَ النَّارِ", "القرآن الكريم • سورة البقرة: 201"),
        FaithContent(false, "رَبَّنَا لَا تُزِغْ قُلُوبَنَا بَعْدَ إِذْ هَدَيْتَنَا وَهَبْ لَنَا مِنْ لَدُنْكَ رَحْمَةً إِنَّكَ أَنْتَ الْوَهَّابُ", "القرآن الكريم • سورة آل عمران: 8"),
        FaithContent(false, "رَبَّنَا إِنَّنَا آمَنَّا فَاغْفِرْ لَنَا ذُنُوبَنَا وَقِنَا عَذَابَ النَّارِ", "القرآن الكريم • سورة آل عمران: 16"),
        FaithContent(false, "رَبَّنَا أَفْرِغْ عَلَيْنَا صَبْرًا وَثَبِّتْ أَقْدَامَنَا وَانْصُرْنَا عَلَى الْقَوْمِ الْكَافِرِينَ", "القرآن الكريم • سورة البقرة: 250"),
        FaithContent(false, "رَبَّنَا هَبْ لَنَا مِنْ أَزْوَاجِنَا وَذُرِّيَّاتِنَا قُرَّةَ أَعْيُنٍ وَاجْعَلْنَا لِلْمُتَّقِينَ إِمَامًا", "القرآن الكريم • سورة الفرقان: 74"),
        FaithContent(false, "رَبَّنَا ظَلَمْنَا أَنْفُسَنَا وَإِنْ لَمْ تَغْفِرْ لَنَا وَتَرْحَمْنَا لَنَكُونَنَّ مِنَ الْخَاسِرِينَ", "القرآن الكريم • سورة الأعراف: 23"),
        FaithContent(false, "اللَّهُمَّ إِنِّي أَعُوذُ بِكَ مِنَ الْهَمِّ وَالْحَزَنِ، وَالْعَجْزِ وَالْكَسَلِ، وَالْجُبْنِ وَالْبُخْلِ، وَضَلَعِ الدَّيْنِ وَغَلَبَةِ الرِّجَالِ", "حصن المسلم • دعاء الهم والحزن • صحيح البخاري: 6369"),
        FaithContent(false, "لَا إِلَهَ إِلَّا اللَّهُ الْعَظِيمُ الْحَلِيمُ، لَا إِلَهَ إِلَّا اللَّهُ رَبُّ الْعَرْشِ الْعَظِيمِ", "حصن المسلم • دعاء الكرب • صحيح البخاري: 6345"),
        FaithContent(true, "إِنَّمَا الْأَعْمَالُ بِالنِّيَّاتِ، وَإِنَّمَا لِكُلِّ امْرِئٍ مَا نَوَى", "صحيح البخاري • كتاب بدء الوحي • حديث 1"),
        FaithContent(true, "لَا يُؤْمِنُ أَحَدُكُمْ حَتَّى يُحِبَّ لِأَخِيهِ مَا يُحِبُّ لِنَفْسِهِ", "صحيح البخاري • كتاب الإيمان • حديث 13"),
        FaithContent(true, "مَنْ كَانَ يُؤْمِنُ بِاللَّهِ وَالْيَوْمِ الْآخِرِ فَلْيَقُلْ خَيْرًا أَوْ لِيَصْمُتْ", "صحيح البخاري • كتاب الأدب • حديث 6018"),
        FaithContent(true, "الْمُسْلِمُ مَنْ سَلِمَ الْمُسْلِمُونَ مِنْ لِسَانِهِ وَيَدِهِ", "صحيح البخاري • كتاب الإيمان • حديث 10")
    )

    private fun showNextFaithContent() {
        if (faithContents.isEmpty()) return
        faithContentIndex = (faithContentIndex + 1) % faithContents.size
        val item = faithContents[faithContentIndex]
        duaTextView.text = item.text
        duaSourceView.text = item.source
        contentKindView.text = if (item.isHadith) "📖\nحديث نبوي" else "🤲\nدعاء"
        contentKindView.contentDescription = if (item.isHadith) "المعروض حديث نبوي" else "المعروض دعاء"
    }

    private val duaRotationTask = object : Runnable {
        override fun run() {
            if (::duaTextView.isInitialized && duaTextView.visibility == View.VISIBLE) {
                showNextFaithContent()
            }
            handler.postDelayed(this, 25_000L)
        }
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
                    if (System.currentTimeMillis() - lastPositionSaveAt >= 5000L) savePlaybackPosition()
                }
            }
            updateDownloadProgress()
            handler.postDelayed(this, 900)
        }
    }

    private val prayerCountdownTask = object : Runnable {
        override fun run() {
            updatePrayerCountdown()
            handler.postDelayed(this, 30_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(5, 23, 20)
        window.navigationBarColor = Color.rgb(5, 23, 20)
        val prefs = getSharedPreferences("qisas", MODE_PRIVATE)
        downloadId = prefs.getLong("download_id", -1L)
        registerReceiver(completeReceiver, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE))
        buildInterface()
        refreshEpisodes()
        connectPlayback()
        handler.post(progressTask)
        handler.post(duaRotationTask)
        if (downloadId > 0) updateDownloadProgress()
        refreshLocationInfo()
        handler.post(prayerCountdownTask)
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION), 741)
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
            orientation = LinearLayout.VERTICAL
            setPadding(22.dp(), 12.dp(), 22.dp(), 10.dp())
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 23, 20), Color.rgb(10, 39, 32), Color.rgb(5, 22, 20)))
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(label("قصص الأنبياء", 24f, GOLD, true))
        brand.addView(label("مكتبة نبيل العوضي الصوتية", 11f, MUTED))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        downloadButton = TextView(this).apply {
            text = "⬇ تنزيل المكتبة"
            isFocusable = true
            textSize = 13f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(14, 39, 30))
            setPadding(15.dp(), 10.dp(), 15.dp(), 10.dp())
            background = rounded(GOLD, 22, Color.rgb(245, 220, 163))
            minHeight = 58.dp()
            isFocusable = true
            isFocusableInTouchMode = true
            contentDescription = "تنزيل مكتبة قصص الأنبياء"
            setOnFocusChangeListener { v, focused ->
                background = rounded(
                    if (focused) Color.rgb(255, 224, 145) else GOLD,
                    22,
                    if (focused) Color.WHITE else Color.rgb(245, 220, 163)
                )
                setTextColor(Color.rgb(14, 39, 30))
                v.scaleX = if (focused) 1.06f else 1f
                v.scaleY = if (focused) 1.06f else 1f
                v.elevation = if (focused) 14.dp().toFloat() else 4.dp().toFloat()
            }
            setOnClickListener { startLibraryDownload() }
        }
        header.addView(downloadButton)
        root.addView(header, LinearLayout.LayoutParams(-1, -2))
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(GOLD)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(51, 82, 68))
        }
        root.addView(progressBar, LinearLayout.LayoutParams(-1, 5.dp()).apply { topMargin = 8.dp() })
        statusView = label("اضغط «تنزيل المكتبة» لتحميل القصص وحفظها للاستماع دون إنترنت", 11f, MUTED)
        root.addView(statusView, LinearLayout.LayoutParams(-1, 25.dp()))
        root.addView(View(this).apply { setBackgroundColor(Color.rgb(42, 79, 65)) },
            LinearLayout.LayoutParams(-1, 1.dp()).apply { topMargin = 3.dp(); bottomMargin = 8.dp() })

        val main = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val infoColumn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; setPadding(2.dp(), 4.dp(), 2.dp(), 4.dp()) }
        locationInfo = label("هولولا\nالطقس: جارٍ التحديث...\nمواقيت الصلاة\nالفجر   --:--\nالظهر   --:--\nالعصر   --:--\nالمغرب   --:--\nالعشاء   --:--", 13f, Color.WHITE)
        locationInfo.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        locationInfo.setLineSpacing(2.dp().toFloat(), 1f)
        infoColumn.addView(locationInfo, LinearLayout.LayoutParams(-1, -2))
        countdownInfo = label("الصلاة القادمة: جارٍ الحساب...\nالمتبقي: --:--:--", 14f, GOLD, true).apply {
            gravity = Gravity.CENTER
            setLineSpacing(5.dp().toFloat(), 1f)
        }
        infoColumn.addView(countdownInfo, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 6.dp() })
        main.addView(infoColumn, LinearLayout.LayoutParams(0, -2, 0.90f))
        val art = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        art.addView(TextView(this).apply {
            text = "۞"; textSize = 78f; gravity = Gravity.CENTER; setTextColor(GOLD)
            typeface = Typeface.create("serif", Typeface.NORMAL)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(36, 83, 65), Color.rgb(10, 38, 31), Color.rgb(21, 59, 47))).apply {
                shape = GradientDrawable.OVAL; setStroke(2.dp(), Color.rgb(174, 139, 75))
            }
            elevation = 10.dp().toFloat()
        }, LinearLayout.LayoutParams(172.dp(), 172.dp()))
        art.addView(label("حكايات وعِبر", 14f, GOLD, true).apply { gravity = Gravity.CENTER; setPadding(0, 8.dp(), 0, 0) })
        main.addView(art, LinearLayout.LayoutParams(0, -1, 0.55f))

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(12.dp(), 10.dp(), 12.dp(), 8.dp())
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(20, 52, 43), Color.rgb(9, 31, 27), Color.rgb(17, 44, 36))).apply {
                cornerRadius = 22.dp().toFloat()
                setStroke(1.dp(), Color.rgb(112, 137, 101))
            }
            elevation = 8.dp().toFloat()
        }
        val playerHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        playerHeader.addView(label("♫  مشغّل القصص", 13f, GOLD, true),
            LinearLayout.LayoutParams(0, -2, 1f))
        playerHeader.addView(label("نبيل العوضي", 10f, MUTED))
        card.addView(playerHeader, LinearLayout.LayoutParams(-1, -2))

        val albumStage = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(39, 91, 67), Color.rgb(12, 42, 34), Color.rgb(31, 69, 53))).apply {
                cornerRadius = 18.dp().toFloat()
                setStroke(1.dp(), Color.rgb(150, 125, 75))
            }
        }
        val disc = TextView(this).apply {
            text = "۞"
            textSize = 48f
            gravity = Gravity.CENTER
            setTextColor(GOLD)
            typeface = Typeface.create("serif", Typeface.NORMAL)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(10, 34, 28))
                setStroke(3.dp(), Color.rgb(174, 139, 75))
            }
            elevation = 5.dp().toFloat()
        }
        discView = disc\n        albumStage.addView(disc, FrameLayout.LayoutParams(76.dp(), 76.dp(), Gravity.CENTER))
        val equalizer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(5.dp(), 3.dp(), 5.dp(), 3.dp())
            background = rounded(Color.rgb(8, 29, 24), 12, Color.rgb(66, 104, 79))
        }
        listOf(9, 17, 12, 22, 14, 19, 8).forEachIndexed { index, h ->
            val bar = View(this).apply {
                background = rounded(GOLD, 4, GOLD)
                pivotY = h.dp().toFloat()
            }
            equalizer.addView(bar, LinearLayout.LayoutParams(3.dp(), h.dp()).apply {
                marginStart = 2.dp(); marginEnd = 2.dp()
            })
            equalizerAnimations.add(ObjectAnimator.ofFloat(bar, "scaleY", 0.35f, 1.0f, 0.45f).apply {
                duration = 420L + index * 75L
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
            })
        }
        albumStage.addView(equalizer, FrameLayout.LayoutParams(-2, 28.dp(), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = 7.dp()
        })
        card.addView(albumStage, LinearLayout.LayoutParams(-1, 112.dp()).apply {
            topMargin = 8.dp(); bottomMargin = 7.dp()
        })

        numberView = label("المكتبة الصوتية", 10f, GOLD, true).apply { gravity = Gravity.CENTER }
        titleView = label("أهلاً بك في قصص الأنبياء", 19f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, 3.dp(), 0, 2.dp())
            maxLines = 2
        }
        card.addView(numberView, LinearLayout.LayoutParams(-1, -2))
        card.addView(titleView, LinearLayout.LayoutParams(-1, -2))
        playerStateView = label("● جاهز للاستماع", 10f, GOLD, true).apply {
            gravity = Gravity.CENTER
            setPadding(10.dp(), 4.dp(), 10.dp(), 4.dp())
            background = rounded(Color.rgb(8, 34, 27), 16, Color.rgb(82, 125, 89))
        }
        card.addView(playerStateView, LinearLayout.LayoutParams(-2, -2).apply {
            topMargin = 4.dp(); bottomMargin = 2.dp()
        })
        seekBar = SeekBar(this).apply {
            progressTintList = android.content.res.ColorStateList.valueOf(GOLD)
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.rgb(246, 220, 160))
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(73, 104, 89))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(bar: SeekBar) { seeking = true }
                override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {}
                override fun onStopTrackingTouch(bar: SeekBar) { controller?.seekTo(bar.progress.toLong()); seeking = false }
            })
        }
        card.addView(seekBar, LinearLayout.LayoutParams(-1, 30.dp()).apply { topMargin = 2.dp() })
        val times = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        elapsed = label("00:00", 10f, MUTED)
        duration = label("00:00", 10f, MUTED).apply { gravity = Gravity.END }
        times.addView(elapsed, LinearLayout.LayoutParams(0, -2, 1f))
        times.addView(duration, LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(times)
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setPadding(0, 8.dp(), 0, 2.dp())
        }
        controls.addView(roundControl("⏮", 40, false) { playEpisode(currentIndex - 1, false) })
        controls.addView(space(4))
        controls.addView(roundControl("−10", 28, false) { seekBy(-10_000L) })
        controls.addView(space(5))
        playButton = roundControl("▶", 58, true) {
            val p = controller
            if (p == null) statusView.text = "يتم تجهيز مشغل الصوت..."
            else if (p.isPlaying) p.pause()
            else if (p.mediaItemCount > 0) p.play()
            else playEpisode(currentIndex)
        }
        controls.addView(playButton)
        controls.addView(space(5))
        controls.addView(roundControl("+10", 28, false) { seekBy(10_000L) })
        controls.addView(space(4))
        controls.addView(roundControl("⏭", 40, false) { playEpisode(currentIndex + 1, false) })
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

        val duaFooter = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(6.dp(), 3.dp(), 6.dp(), 3.dp())
            background = rounded(Color.rgb(13, 43, 34), 16, Color.rgb(95, 119, 83))
            elevation = 4.dp().toFloat()
        }
        val duaPrefs = getSharedPreferences("qisas", MODE_PRIVATE)
        val duaSwitch = Switch(this).apply {
            text = "عرض"
            textSize = 10f
            setTextColor(GOLD)
            isChecked = duaPrefs.getBoolean("dua_display_enabled", true)
        }
        contentKindView = label("🤲\\nدعاء", 13f, GOLD, true).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            setPadding(4.dp(), 4.dp(), 4.dp(), 4.dp())
            background = rounded(Color.rgb(35, 75, 57), 12, Color.rgb(180, 145, 83))
            minWidth = 82.dp()
        }
        val faithTextPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(10.dp(), 2.dp(), 10.dp(), 2.dp())
        }
        duaTextView = label("", 19f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            setShadowLayer(1.5f, 0f, 1f, Color.rgb(0, 0, 0))
        }
        duaSourceView = label("", 9f, GOLD).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(0, 2.dp(), 0, 0)
        }
        faithTextPanel.addView(duaTextView, LinearLayout.LayoutParams(-1, 0, 1f))
        faithTextPanel.addView(duaSourceView, LinearLayout.LayoutParams(-1, -2))
        duaFooter.addView(contentKindView, LinearLayout.LayoutParams(86.dp(), -1))
        duaFooter.addView(faithTextPanel, LinearLayout.LayoutParams(0, -1, 1f))
        duaFooter.addView(duaSwitch, LinearLayout.LayoutParams(-2, -1))
        duaSwitch.setOnCheckedChangeListener { _, enabled ->
            duaPrefs.edit().putBoolean("dua_display_enabled", enabled).apply()
            val visibility = if (enabled) View.VISIBLE else View.GONE
            contentKindView.visibility = visibility
            duaTextView.visibility = visibility
            duaSourceView.visibility = visibility
        }
        showNextFaithContent()
        val initialVisibility = if (duaSwitch.isChecked) View.VISIBLE else View.GONE
        contentKindView.visibility = initialVisibility
        duaTextView.visibility = initialVisibility
        duaSourceView.visibility = initialVisibility
        root.addView(duaFooter, LinearLayout.LayoutParams(-1, 76.dp()).apply { topMargin = 4.dp() })
        setContentView(root)
        root.post { downloadButton.requestFocus() }
    }


    private fun updatePrayerCountdown() {
        if (!::countdownInfo.isInitialized) return
        val remaining = nextPrayerAtMillis - System.currentTimeMillis()
        if (nextPrayerAtMillis <= 0L || remaining <= 0L) {
            countdownInfo.text = if (nextPrayerName.isBlank()) "الصلاة القادمة: جارٍ الحساب..." else "الصلاة القادمة: $nextPrayerName\nالمتبقي: جارٍ التحديث..."
            return
        }
        val totalSeconds = remaining / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        countdownInfo.text = "الصلاة القادمة: $nextPrayerName\nالمتبقي للصلاة: " +
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    private fun refreshLocationInfo() {
        if (Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            locationInfo.text = "هولولا\nالطقس: --\nمواقيت الصلاة\nالفجر   --:--\nالظهر   --:--\nالعصر   --:--\nالمغرب   --:--\nالعشاء   --:--"
            return
        }
        try {
            val lm = getSystemService(LOCATION_SERVICE) as LocationManager
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            val loc = providers.mapNotNull { p -> try { lm.getLastKnownLocation(p) } catch (_: Exception) { null } }.maxByOrNull { it.time }
            if (loc != null) loadLocationData(loc) else {
                locationInfo.text = "هولولا\nالطقس: جارٍ تحديد الحالة...\nمواقيت الصلاة\nالفجر   --:--\nالظهر   --:--\nالعصر   --:--\nالمغرب   --:--\nالعشاء   --:--"
                val provider = providers.firstOrNull { try { lm.isProviderEnabled(it) } catch (_: Exception) { false } }
                if (provider != null) try {
                    lm.requestSingleUpdate(provider, object : LocationListener {
                        override fun onLocationChanged(location: Location) { loadLocationData(location) }
                        @Deprecated("Deprecated") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                        override fun onProviderEnabled(provider: String) {}
                        override fun onProviderDisabled(provider: String) {}
                    }, Looper.getMainLooper())
                } catch (_: Exception) {}
            }
        } catch (_: Exception) {
            locationInfo.text = "هولولا\nتعذّر تحديد الطقس والمواقيت\nتحقق من GPS والإنترنت"
        }
    }

    private fun loadLocationData(location: Location) {
        worker.execute {
            try {
                val lat = location.latitude
                val lon = location.longitude
                val date = java.text.SimpleDateFormat("dd-MM-yyyy", Locale.US).format(java.util.Date())
                val prayer = JSONObject(readUrl(URL("https://api.aladhan.com/v1/timings/" + date + "?latitude=" + lat + "&longitude=" + lon + "&method=3"))).getJSONObject("data").getJSONObject("timings")
                val weather = JSONObject(readUrl(URL("https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon + "&current=temperature_2m,weather_code&timezone=auto"))).getJSONObject("current")
                val temp = weather.optDouble("temperature_2m", Double.NaN)
                val code = weather.optInt("weather_code", -1)
                val condition = when (code) {
                    0 -> "صحو"
                    1, 2 -> "غائم جزئياً"
                    3 -> "غائم"
                    45, 48 -> "ضباب"
                    51, 53, 55, 61, 63, 65, 80, 81, 82 -> "مطر"
                    71, 73, 75, 77, 85, 86 -> "ثلوج"
                    95, 96, 99 -> "عواصف رعدية"
                    else -> "غير معروف"
                }
                val weatherIcon = when (code) {
                    71, 73, 75, 77, 85, 86 -> "❄"
                    51, 53, 55, 61, 63, 65, 80, 81, 82 -> "🌧"
                    95, 96, 99 -> "⛈"
                    45, 48, 3 -> "☁"
                    1, 2 -> "🌤"
                    0 -> "☀"
                    else -> "🌡"
                }
                val prayers = listOf(
                    "الفجر" to prayer.optString("Fajr", "--:--"),
                    "الظهر" to prayer.optString("Dhuhr", "--:--"),
                    "العصر" to prayer.optString("Asr", "--:--"),
                    "المغرب" to prayer.optString("Maghrib", "--:--"),
                    "العشاء" to prayer.optString("Isha", "--:--")
                )
                val now = System.currentTimeMillis()
                val upcoming = prayers.mapNotNull { (name, value) ->
                    try {
                        val parts = value.take(5).split(":")
                        val cal = java.util.Calendar.getInstance()
                        cal.set(java.util.Calendar.HOUR_OF_DAY, parts[0].toInt())
                        cal.set(java.util.Calendar.MINUTE, parts[1].toInt())
                        cal.set(java.util.Calendar.SECOND, 0)
                        cal.set(java.util.Calendar.MILLISECOND, 0)
                        if (cal.timeInMillis <= now) cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
                        Pair(name, cal.timeInMillis)
                    } catch (_: Exception) { null }
                }.minByOrNull { it.second }
                val display = buildString {
                    append("هولولا\n")
                    append(weatherIcon + " " + (if (temp.isNaN()) "--" else String.format(Locale.US, "%.0f°", temp)) + "  " + condition + "\n\n")
                    append("مواقيت الصلاة\n")
                    prayers.forEach { (name, value) ->
                        append(name + "      " + formatPrayerTime(value) + "\n")
                    }
                }.trimEnd()
                handler.post {
                    if (!isFinishing) {
                        nextPrayerName = upcoming?.first ?: ""
                        nextPrayerAtMillis = upcoming?.second ?: 0L
                        locationInfo.text = display
                        updatePrayerCountdown()
                    }
                }
            } catch (_: Exception) {
                handler.post {
                    if (!isFinishing) {
                        locationInfo.text = "هولولا\nتعذّر تحديث الطقس والمواقيت\nتحقق من الإنترنت وGPS"
                        nextPrayerName = ""
                        nextPrayerAtMillis = 0L
                        updatePrayerCountdown()
                    }
                }
            }
        }
    }

    // عرض مواقيت الصلاة بنظام 12 ساعة مع ص/م.
    private fun formatPrayerTime(value: String): String {
        return try {
            val parts = value.trim().take(5).split(":")
            val hour24 = parts[0].toInt()
            val minute = parts[1].toInt()
            val marker = if (hour24 < 12) "ص" else "م"
            val hour12 = when (val h = hour24 % 12) { 0 -> 12; else -> h }
            String.format(Locale.US, "%02d:%02d %s", hour12, minute, marker)
        } catch (_: Exception) { value.take(5) }
    }

    private fun readUrl(url: URL): String {
        val c = url.openConnection() as HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 10000
        return try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 741 && grantResults.any { it == PackageManager.PERMISSION_GRANTED }) refreshLocationInfo()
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

    // ترتيب العناوين كما ورد في قائمة سلسلة نبيل العوضي.
    // عند كون الملفات مرقمة، نعرض الاسم الأصلي بدلاً من رقم الملف.
    private val officialTitles = listOf(
        "قصة آدم عليه السلام",
        "قصة إدريس ونوح عليهما السلام",
        "قصة إبراهيم عليه السلام",
        "قصة الخضر عليه السلام",
        "قصة أيوب عليه السلام",
        "قصة داوود عليه السلام",
        "قصة زكريا ويحيى عليهما السلام",
        "قصة سليمان والعزير عليهما السلام",
        "قصة شعيب عليه السلام",
        "قصة صالح عليه السلام",
        "قصة عيسى عليه السلام",
        "قصة لوط عليه السلام",
        "قصة محمد ﷺ",
        "قصة مريم عليها السلام",
        "قصة موسى عليه السلام",
        "قصة هود عليه السلام",
        "قصة يوسف عليه السلام",
        "قصة يوشع بن نون عليه السلام",
        "قصة يونس عليه السلام"
    )

    private fun titleForFile(file: File, sortedIndex: Int): String {
        val numericName = file.nameWithoutExtension.toIntOrNull()
        val titleIndex = if (numericName != null && numericName in 1..officialTitles.size) numericName - 1 else sortedIndex
        return officialTitles.getOrNull(titleIndex)
            ?: file.nameWithoutExtension.replace('_', ' ').replace('-', ' ').trim()
    }

    private fun refreshEpisodes() {
        val audioFiles = (audioDir.listFiles()?.filter { it.isFile && it.extension.equals("mp3", true) } ?: emptyList())
            .sortedWith(compareBy<File> { it.name.filter(Char::isDigit).toIntOrNull() ?: Int.MAX_VALUE }.thenBy { it.name.lowercase(Locale.ROOT) })
        episodes = audioFiles.mapIndexed { index, file -> Episode(titleForFile(file, index), file) }.toMutableList()
        list.removeAllViews()
        episodes.forEachIndexed { index, ep ->
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                setPadding(10.dp(), 7.dp(), 10.dp(), 7.dp())
                background = rounded(if (index == currentIndex) Color.rgb(44, 83, 62) else Color.rgb(14, 43, 35), 13, if (index == currentIndex) GOLD else Color.rgb(39, 75, 61))
                isFocusable = true
                isClickable = true
                setOnFocusChangeListener { v, focused ->
                    v.background = GradientDrawable().apply {
                        setColor(if (focused || index == currentIndex) Color.rgb(44, 83, 62) else Color.rgb(14, 43, 35))
                        cornerRadius = 13.dp().toFloat()
                        setStroke(if (focused) 3.dp() else 1.dp(), if (focused) Color.WHITE else if (index == currentIndex) GOLD else Color.rgb(39, 75, 61))
                    }
                    v.scaleX = if (focused) 1.08f else 1f
                    v.scaleY = if (focused) 1.08f else 1f
                    v.elevation = if (focused) 12.dp().toFloat() else 2.dp().toFloat()
                }
                setOnClickListener { playEpisode(index) }
            }
            tile.addView(label("♫", 18f, GOLD, true).apply { gravity = Gravity.CENTER })
            tile.addView(label(ep.title, 11f, Color.WHITE, true).apply { gravity = Gravity.CENTER; maxLines = 2 })
            list.addView(tile, LinearLayout.LayoutParams(190.dp(), 82.dp()).apply { marginStart = 8.dp(); marginEnd = 8.dp() })
        }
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
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        playButton.text = if (isPlaying) "Ⅱ" else "▶"
                        if (::playerStateView.isInitialized) {
                            playerStateView.text = if (isPlaying) "● يُشغّل الآن" else "Ⅱ متوقف مؤقتاً"
                            playerStateView.setTextColor(if (isPlaying) GOLD else MUTED)
                        }
                        setPlayerMotion(isPlaying)
                        if (!isPlaying) savePlaybackPosition()
                    }
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_ENDED) {
                            savePlaybackPosition()
                            controller?.pause()
                            controller?.seekTo(0L)
                            if (currentIndex in episodes.indices) {
                                getSharedPreferences("qisas", MODE_PRIVATE).edit()
                                    .putLong("position_" + episodes[currentIndex].file.name, 0L).apply()
                            }
                            seekBar.progress = 0
                            elapsed.text = "00:00"
                            playButton.text = "▶"
                            if (::playerStateView.isInitialized) {
                                playerStateView.text = "✓ انتهت القصة • اختر قصة أخرى"
                                playerStateView.setTextColor(GOLD)
                            }
                            statusView.text = "انتهى التسجيل • المكتبة جاهزة"
                        }
                    }
                })
                promptLastEpisodeOnLaunch()
            } catch (_: Exception) { statusView.text = "تعذر تشغيل مشغل الصوت" }
        }, Executor { it.run() })
    }

    private fun setPlayerMotion(playing: Boolean) {
        if (playing) {
            equalizerAnimations.forEach { if (!it.isStarted) it.start() }
            if (discPulse == null) {
                discPulse = ObjectAnimator.ofFloat(discView, "scaleX", 1.0f, 1.045f, 1.0f).apply {
                    duration = 1500L
                    repeatCount = ValueAnimator.INFINITE
                    repeatMode = ValueAnimator.RESTART
                }
            }
            if (discPulse?.isStarted != true) discPulse?.start()
        } else {
            equalizerAnimations.forEach { it.cancel() }
            discPulse?.cancel()
            discView?.scaleX = 1f
            discView?.scaleY = 1f
        }
    }

    private fun promptLastEpisodeOnLaunch() {
        if (resumePromptShown || episodes.isEmpty()) return
        val prefs = getSharedPreferences("qisas", MODE_PRIVATE)
        val savedName = prefs.getString("last_episode", null) ?: return
        val index = episodes.indexOfFirst { it.file.name == savedName }
        if (index < 0) return
        val savedPosition = prefs.getLong("position_" + savedName, 0L)
        if (savedPosition < 5_000L) return
        resumePromptShown = true
        currentIndex = index
        AlertDialog.Builder(this)
            .setTitle(episodes[index].title)
            .setMessage("وجدنا أنك توقفت عند هذه القصة. هل تريد إكمال الاستماع من حيث توقفت أم البدء من جديد؟")
            .setPositiveButton("إكمال من حيث توقفت") { _, _ -> startEpisode(index, savedPosition) }
            .setNegativeButton("ابدأ من جديد") { _, _ -> startEpisode(index, 0L) }
            .setOnCancelListener { resumePromptShown = true }
            .show()
    }

    private fun playEpisode(index: Int, askResume: Boolean = true) {
        if (index !in episodes.indices) return
        val ep = episodes[index]
        val savedPosition = getSharedPreferences("qisas", MODE_PRIVATE).getLong("position_" + ep.file.name, 0L)
        if (askResume && savedPosition >= 5000L) {
            AlertDialog.Builder(this)
                .setTitle(ep.title)
                .setMessage("هل تريد إكمال الاستماع من حيث توقفت؟")
                .setPositiveButton("إكمال من حيث توقفت") { _, _ -> startEpisode(index, savedPosition) }
                .setNegativeButton("ابدأ من جديد") { _, _ -> startEpisode(index, 0L) }
                .show()
        } else startEpisode(index, if (askResume) savedPosition else 0L)
    }

    private fun startEpisode(index: Int, resumePosition: Long) {
        if (index !in episodes.indices) return
        savePlaybackPosition()
        currentIndex = index
        showEpisode()
        val p = controller ?: run { statusView.text = "يتم تجهيز مشغل الصوت..."; return }
        val ep = episodes[index]
        val metadata = MediaMetadata.Builder().setTitle(ep.title).setArtist("قصص الأنبياء - نبيل العوضي").build()
        p.setMediaItem(MediaItem.Builder().setUri(Uri.fromFile(ep.file)).setMediaMetadata(metadata).build())
        p.prepare()
        if (resumePosition > 0L) p.seekTo(resumePosition)
        p.play()
        getSharedPreferences("qisas", MODE_PRIVATE).edit().putString("last_episode", ep.file.name).apply()
        statusView.text = "يعمل الآن • استمع وتدبّر"
        if (::playerStateView.isInitialized) {
            playerStateView.text = "● يُشغّل الآن"
            playerStateView.setTextColor(GOLD)
        }
        refreshTileSelection()
    }

    private fun seekBy(deltaMs: Long) {
        controller?.let { p ->
            if (p.mediaItemCount > 0) p.seekTo((p.currentPosition + deltaMs).coerceIn(0L, p.duration.takeIf { it > 0L } ?: Long.MAX_VALUE))
        }
    }

    private fun savePlaybackPosition() {
        val p = controller ?: return
        if (p.mediaItemCount <= 0 || currentIndex !in episodes.indices) return
        getSharedPreferences("qisas", MODE_PRIVATE).edit()
            .putLong("position_" + episodes[currentIndex].file.name, p.currentPosition.coerceAtLeast(0L))
            .putString("last_episode", episodes[currentIndex].file.name)
            .apply()
        lastPositionSaveAt = System.currentTimeMillis()
    }

    private fun refreshTileSelection() {
        for (i in 0 until list.childCount) {
            val tile = list.getChildAt(i)
            tile.background = rounded(if (i == currentIndex) Color.rgb(44, 83, 62) else Color.rgb(14, 43, 35), 13, if (i == currentIndex) GOLD else Color.rgb(39, 75, 61))
        }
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
            text = symbol; isFocusable = true; isFocusableInTouchMode = true; textSize = if (primary) 30f else if (symbol == "−10" || symbol == "+10") 13f else 21f; gravity = Gravity.CENTER
            contentDescription = when (symbol) { "▶" -> "تشغيل أو إيقاف مؤقت"; "⏮" -> "القصة السابقة"; "⏭" -> "القصة التالية"; "−10" -> "رجوع عشر ثوانٍ"; "+10" -> "تقديم عشر ثوانٍ"; else -> symbol }
            setTextColor(if (primary) Color.rgb(14, 39, 30) else Color.WHITE)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (primary) GOLD else Color.rgb(38, 83, 65)); if (primary) setStroke(2.dp(), Color.rgb(244, 220, 163)) }
            elevation = if (primary) 7.dp().toFloat() else 2.dp().toFloat()
            setOnFocusChangeListener { v, focused ->
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (focused) Color.rgb(255, 224, 145) else if (primary) GOLD else Color.rgb(38, 83, 65))
                    setStroke(if (focused) 3.dp() else if (primary) 2.dp() else 1.dp(), if (focused) Color.WHITE else Color.rgb(244, 220, 163))
                }
                setTextColor(if (focused || primary) Color.rgb(14, 39, 30) else Color.WHITE)
                v.scaleX = if (focused) 1.12f else 1f
                v.scaleY = if (focused) 1.12f else 1f
                v.elevation = if (focused) 14.dp().toFloat() else 3.dp().toFloat()
            }
            setOnClickListener { action() }; layoutParams = LinearLayout.LayoutParams(size.dp(), size.dp())
        }
    private fun rounded(color: Int, radius: Int, stroke: Int) = GradientDrawable().apply { setColor(color); cornerRadius = radius.dp().toFloat(); setStroke(1.dp(), stroke) }
    private fun space(width: Int) = View(this).apply { layoutParams = LinearLayout.LayoutParams(width.dp(), 1) }
    private fun Int.dp() = (this * resources.displayMetrics.density).toInt()
    private fun time(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return String.format(Locale.US, "%02d:%02d", s / 60, s % 60) }
    private fun formatMb(bytes: Long) = String.format(Locale.US, "%.0f MB", bytes / (1024.0 * 1024.0))

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_SPACE -> {
                    val p = controller
                    if (p?.isPlaying == true) p.pause() else if (p?.mediaItemCount ?: 0 > 0) p?.play() else playEpisode(currentIndex)
                    return true
                }
                KeyEvent.KEYCODE_MEDIA_NEXT -> { playEpisode(currentIndex + 1); return true }
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> { playEpisode(currentIndex - 1); return true }
                KeyEvent.KEYCODE_MEDIA_STOP -> { controller?.stop(); return true }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onPause() {
        savePlaybackPosition()
        super.onPause()
    }

    override fun onDestroy() {
        savePlaybackPosition()
        handler.removeCallbacks(progressTask)
        handler.removeCallbacks(duaRotationTask)
        handler.removeCallbacks(prayerCountdownTask)
        try { unregisterReceiver(completeReceiver) } catch (_: Exception) {}
        setPlayerMotion(false)\n        equalizerAnimations.forEach { it.cancel() }\n        discPulse?.cancel()\n        controller?.release(); controller = null; controllerFuture = null
        worker.shutdown()
        super.onDestroy()
    }
    companion object {
        private val GOLD = Color.rgb(224, 190, 119)
        private val MUTED = Color.rgb(166, 190, 177)
    }
}
