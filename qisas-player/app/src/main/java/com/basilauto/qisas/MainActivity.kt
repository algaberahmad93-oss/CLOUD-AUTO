package com.basilauto.qisas

import android.app.Activity
import android.app.DownloadManager
import android.content.*
import android.net.Uri
import android.os.*
import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.TimeZone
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
    private lateinit var numberView: TextView
    private lateinit var statusView: TextView
    private lateinit var playButton: TextView
    private lateinit var seekBar: SeekBar
    private lateinit var elapsed: TextView
    private lateinit var duration: TextView
    private lateinit var downloadButton: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var list: LinearLayout
    private var seeking = false

    private lateinit var clockView: TextView
    private lateinit var dateView: TextView
    private lateinit var prayerView: TextView
    private lateinit var duaView: TextView
    private lateinit var statsView: TextView
    private var prayerLocation: Location? = null
    private var duaIndex = 0
    private val duas = listOf(
        "اللهم اغفر لي وارحمني واهدني وعافني وارزقني",
        "ربنا آتنا في الدنيا حسنة وفي الآخرة حسنة وقنا عذاب النار",
        "رب اشرح لي صدري ويسر لي أمري",
        "رب زدني علماً وارزقني فهماً",
        "اللهم أعني على ذكرك وشكرك وحسن عبادتك",
        "اللهم إني أسألك الهدى والتقى والعفاف والغنى",
        "يا مقلب القلوب ثبت قلبي على دينك",
        "اللهم مصرف القلوب صرف قلوبنا على طاعتك",
        "رب اغفر لي ولوالدي وللمؤمنين يوم يقوم الحساب",
        "ربنا لا تزغ قلوبنا بعد إذ هديتنا وهب لنا من لدنك رحمة",
        "ربنا ظلمنا أنفسنا وإن لم تغفر لنا وترحمنا لنكونن من الخاسرين",
        "رب إني لما أنزلت إلي من خير فقير",
        "رب هب لي من لدنك ذرية طيبة إنك سميع الدعاء",
        "رب اجعلني مقيم الصلاة ومن ذريتي ربنا وتقبل دعاء",
        "ربنا أفرغ علينا صبراً وتوفنا مسلمين",
        "اللهم إني أسألك العفو والعافية في الدنيا والآخرة",
        "اللهم استر عوراتي وآمن روعاتي",
        "اللهم احفظني من بين يدي ومن خلفي وعن يميني وعن شمالي",
        "اللهم إني أعوذ بك من الهم والحزن والعجز والكسل",
        "اللهم إني أعوذ بك من غلبة الدين وقهر الرجال",
        "اللهم ارزقني قلباً سليماً ولساناً صادقاً وعملاً متقبلاً",
        "اللهم اجعل القرآن ربيع قلبي ونور صدري وجلاء حزني",
        "اللهم أصلح لي ديني الذي هو عصمة أمري وأصلح لي دنياي",
        "اللهم أحسن عاقبتنا في الأمور كلها",
        "ربنا هب لنا من أزواجنا وذرياتنا قرة أعين",
        "رب اغفر وارحم وأنت خير الراحمين",
        "ربنا عليك توكلنا وإليك أنبنا وإليك المصير",
        "اللهم إني أسألك علماً نافعاً ورزقاً طيباً وعملاً متقبلاً",
        "اللهم بارك لنا فيما رزقتنا وقنا عذاب النار",
        "اللهم اهدني وسددني",
        "اللهم إني أسألك حبك وحب من يحبك",
        "اللهم اجعلني من التوابين واجعلني من المتطهرين",
        "اللهم طهر قلبي من النفاق وعملي من الرياء ولساني من الكذب",
        "اللهم إني أسألك الجنة وأعوذ بك من النار",
        "ربنا تقبل منا إنك أنت السميع العليم",
        "اللهم اغفر لي خطيئتي وجهلي وإسرافي في أمري",
        "اللهم قني عذابك يوم تبعث عبادك",
        "اللهم إني أسألك الثبات في الأمر والعزيمة على الرشد",
        "اللهم اجعل خير عمري آخره وخير عملي خواتمه",
        "اللهم ارزقني حسن الخاتمة",
        "اللهم اجعلني لك شاكراً لك ذاكراً لك مطواعاً",
        "رب أعوذ بك من همزات الشياطين",
        "ربنا اصرف عنا عذاب جهنم إن عذابها كان غراماً",
        "ربنا اغفر لنا ذنوبنا وإسرافنا في أمرنا وثبت أقدامنا",
        "اللهم إني أعوذ بك من زوال نعمتك وتحول عافيتك",
        "اللهم اقسم لنا من خشيتك ما تحول به بيننا وبين معصيتك",
        "اللهم متعنا بأسماعنا وأبصارنا وقواتنا ما أحييتنا",
        "اللهم اجعل الحياة زيادة لنا في كل خير",
        "اللهم إني أسألك الهدى والسداد",
        "ربنا أتمم لنا نورنا واغفر لنا إنك على كل شيء قدير",
        "اللهم إني أعوذ بك من قلب لا يخشع ومن دعاء لا يسمع",
        "اللهم إني أسألك من الخير كله عاجله وآجله",
        "اللهم إني أعوذ بك من الشر كله عاجله وآجله",
        "اللهم ألهمني رشدي وأعذني من شر نفسي",
        "اللهم اجعلني هيناً ليناً قريباً من الخير",
        "اللهم ارزقني الإخلاص في القول والعمل",
        "اللهم اجعل عملي صالحاً واجعله لوجهك خالصاً",
        "اللهم لا تكلني إلى نفسي طرفة عين",
        "ربنا لا تحملنا ما لا طاقة لنا به واعف عنا واغفر لنا وارحمنا",
        "ربنا أفرغ علينا صبراً وثبت أقدامنا وانصرنا",
        "اللهم اجبر كسري ويسر أمري واشرح صدري",
        "اللهم فرج هم المهمومين ونفس كرب المكروبين",
        "اللهم اشف مرضانا وارحم موتانا وعاف مبتلانا",
        "اللهم احفظ أهلنا وأحبابنا من كل سوء",
        "اللهم اجعل بيوتنا عامرة بالإيمان والسكينة",
        "اللهم ارزقنا بر الوالدين وصلة الأرحام",
        "اللهم جنبنا الفتن ما ظهر منها وما بطن",
        "اللهم اكفنا بحلالك عن حرامك وأغننا بفضلك عمن سواك",
        "اللهم اقض عنا الدين وأغننا من الفقر",
        "اللهم ارزقنا صحبة الصالحين",
        "اللهم اجعلنا من أهل القرآن الذين هم أهلك وخاصتك",
        "اللهم اجعلنا ممن طال عمره وحسن عمله",
        "اللهم اهد قلوبنا وسدد ألسنتنا وأصلح أعمالنا",
        "اللهم ارزقنا لذة النظر إلى وجهك والشوق إلى لقائك",
        "اللهم إنا نسألك رضاك والجنة ونعوذ بك من سخطك والنار",
        "اللهم اجعلنا من عبادك الصابرين الشاكرين",
        "اللهم ارزقنا توبة نصوحاً قبل الموت",
        "اللهم هون علينا سكرات الموت",
        "اللهم ثبتنا عند السؤال واجعل قبورنا روضة من رياض الجنة",
        "اللهم آتنا كتابنا بأيماننا ويسر حسابنا",
        "اللهم اسقنا من حوض نبيك شربة لا نظمأ بعدها أبداً",
        "اللهم ظلنا في ظلك يوم لا ظل إلا ظلك",
        "اللهم اجعلنا من الفائزين يوم القيامة",
        "اللهم ارزقنا الفردوس الأعلى بغير حساب",
        "ربنا آمنا فاغفر لنا وارحمنا وأنت خير الراحمين",
        "اللهم اجعلنا مفاتيح للخير مغاليق للشر",
        "اللهم حبب إلينا الإيمان وزينه في قلوبنا",
        "اللهم كره إلينا الكفر والفسوق والعصيان",
        "اللهم اجعلنا من الراشدين",
        "اللهم ارزقنا الصدق في السر والعلن",
        "اللهم طيب ألسنتنا بذكرك وقلوبنا بخشيتك",
        "اللهم اجعلنا ممن يستمعون القول فيتبعون أحسنه",
        "اللهم ارزقنا قناعة لا تنفد ونعمة لا تزول",
        "اللهم بارك في أوقاتنا وأعمالنا وأرزاقنا",
        "اللهم اجعل هذا اليوم شاهداً لنا لا علينا",
        "اللهم اغفر للمسلمين والمسلمات والمؤمنين والمؤمنات",
        "اللهم إنا نسألك العفو والعافية والمعافاة الدائمة",
        "اللهم صل وسلم على نبينا محمد وعلى آله وصحبه",
        "سبحانك اللهم وبحمدك أشهد أن لا إله إلا أنت أستغفرك وأتوب إليك",
        "ربنا تقبل دعاء إنك سميع قريب مجيب",
        "اللهم إني أسألك رحمة من عندك تهدي بها قلبي وتجمع بها أمري",
        "اللهم اجعلني من عبادك الذين لا خوف عليهم ولا هم يحزنون",
        "ربنا أفض علينا من بركاتك ورحمتك وفضلك ورزقك",
        "اللهم ارزقنا خشيتك في الغيب والشهادة وكلمة الحق في الرضا والغضب",
        "اللهم اجعلنا ممن طال عمره وحسن عمله وطيب أثره",
        "اللهم أعذنا من منكرات الأخلاق والأعمال والأهواء",
        "اللهم وفقنا لما تحب وترضى وخذ بنواصينا للبر والتقوى",
        "ربنا لا تجعل في قلوبنا غلاً للذين آمنوا ربنا إنك رؤوف رحيم",
        "اللهم اجعلنا ممن إذا أحسن استبشر وإذا أساء استغفر",
        "اللهم ارزقنا رحمةً تغنينا بها عن رحمة من سواك"
    )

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
            handler.postDelayed(this, 900)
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
        handler.post(dashboardTask)
        if (downloadId > 0) updateDownloadProgress()
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
            orientation = LinearLayout.VERTICAL
            setPadding(12.dp(), 5.dp(), 12.dp(), 5.dp())
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 23, 20), Color.rgb(10, 39, 32), Color.rgb(5, 22, 20)))
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(label("الرئيسية الإسلامية", 20f, GOLD, true))
        brand.addView(label("قصص الأنبياء • نبيل العوضي", 10f, MUTED))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        downloadButton = TextView(this).apply {
            text = "⬇ تنزيل المكتبة"
            isFocusable = true
            textSize = 13f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(14, 39, 30))
            setPadding(15.dp(), 10.dp(), 15.dp(), 10.dp())
            background = rounded(GOLD, 22, Color.rgb(245, 220, 163))
            minHeight = 42.dp()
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
        root.addView(header, LinearLayout.LayoutParams(-1, 42.dp()))
        val quickBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        quickBar.addView(quickButton("بلوتوث") { toggleBluetooth() }, LinearLayout.LayoutParams(0, 38.dp(), 1f))
        quickBar.addView(quickButton("واي فاي") { toggleWifi() }, LinearLayout.LayoutParams(0, 38.dp(), 1f))
        quickBar.addView(quickButton("المداخل") { openInputs() }, LinearLayout.LayoutParams(0, 38.dp(), 1f))
        quickBar.addView(quickButton("عدادات") { showCounters() }, LinearLayout.LayoutParams(0, 38.dp(), 1f))
        quickBar.addView(quickButton("تعيين HOME") { openHomeSettings() }, LinearLayout.LayoutParams(0, 38.dp(), 1.2f))
        root.addView(quickBar, LinearLayout.LayoutParams(-1, 40.dp()))
        val dashboard = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 7.dp(), 0, 5.dp()) }
        val clockCard = dashboardCard()
        clockView = label("--:--", 28f, GOLD, true).apply { gravity = Gravity.CENTER }
        dateView = label("التاريخ", 11f, MUTED, true).apply { gravity = Gravity.CENTER }
        statsView = label("0 قصة • 0 مكتملة", 10f, GOLD, true).apply { gravity = Gravity.CENTER }
        clockCard.addView(clockView)
        clockCard.addView(dateView)
        clockCard.addView(statsView)
        dashboard.addView(clockCard, LinearLayout.LayoutParams(0, 62.dp(), 0.9f))
        val prayerCard = dashboardCard()
        prayerCard.addView(label("مواقيت الصلاة • حسب الموقع", 11f, GOLD, true).apply { gravity = Gravity.CENTER })
        prayerView = label("اضغط للسماح بالموقع", 11f, Color.WHITE, true).apply { gravity = Gravity.CENTER; maxLines = 3 }
        prayerCard.addView(prayerView, LinearLayout.LayoutParams(-1, 0, 1f))
        prayerCard.isFocusable = true
        prayerCard.setOnClickListener { requestPrayerLocation() }
        dashboard.addView(prayerCard, LinearLayout.LayoutParams(0, 62.dp(), 1.6f).apply { marginStart = 7.dp() })
        root.addView(dashboard, LinearLayout.LayoutParams(-1, -2))
        duaView = label(duas[0], 12f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; setPadding(10.dp(), 5.dp(), 10.dp(), 5.dp())
            background = rounded(Color.argb(28, 255, 255, 255), 10, Color.TRANSPARENT); maxLines = 2
        }
        root.addView(duaView, LinearLayout.LayoutParams(-1, 34.dp()).apply { bottomMargin = 1.dp() })
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(GOLD)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(51, 82, 68))
        }
        root.addView(progressBar, LinearLayout.LayoutParams(-1, 5.dp()).apply { topMargin = 8.dp() })
        statusView = label("اضغط «تنزيل المكتبة» لتحميل القصص وحفظها للاستماع دون إنترنت", 11f, MUTED)
        root.addView(statusView, LinearLayout.LayoutParams(-1, 18.dp()))
        root.addView(View(this).apply { setBackgroundColor(Color.rgb(42, 79, 65)) },
            LinearLayout.LayoutParams(-1, 1.dp()).apply { topMargin = 3.dp(); bottomMargin = 8.dp() })

        val main = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val art = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        art.addView(TextView(this).apply {
            text = "۞"; textSize = 78f; gravity = Gravity.CENTER; setTextColor(GOLD)
            typeface = Typeface.create("serif", Typeface.NORMAL)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(36, 83, 65), Color.rgb(10, 38, 31), Color.rgb(21, 59, 47))).apply {
                shape = GradientDrawable.OVAL
            }
            elevation = 10.dp().toFloat()
        }, LinearLayout.LayoutParams(88.dp(), 88.dp()))
        art.addView(label("حكايات وعِبر", 11f, GOLD, true).apply { gravity = Gravity.CENTER; setPadding(0, 2.dp(), 0, 0) })
        main.addView(art, LinearLayout.LayoutParams(0, -1, 0.85f))

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(8.dp(), 4.dp(), 8.dp(), 3.dp())
            background = rounded(Color.argb(25, 255, 255, 255), 12, Color.TRANSPARENT)
            elevation = 0f
        }
        numberView = label("المكتبة الصوتية", 12f, GOLD, true).apply { gravity = Gravity.CENTER }
        titleView = label("أهلاً بك في قصص الأنبياء", 16f, Color.WHITE, true).apply { gravity = Gravity.CENTER; setPadding(0, 5.dp(), 0, 3.dp()) }
        card.addView(numberView, LinearLayout.LayoutParams(-1, -2))
        card.addView(titleView, LinearLayout.LayoutParams(-1, -2))
        card.addView(label("اختر قصة للاستماع", 9f, MUTED).apply { gravity = Gravity.CENTER })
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
        card.addView(seekBar, LinearLayout.LayoutParams(-1, 20.dp()))
        val times = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutDirection = View.LAYOUT_DIRECTION_LTR }
        elapsed = label("00:00", 10f, MUTED)
        duration = label("00:00", 10f, MUTED).apply { gravity = Gravity.END }
        times.addView(elapsed, LinearLayout.LayoutParams(0, -2, 1f))
        times.addView(duration, LinearLayout.LayoutParams(0, -2, 1f))
        // إخفاء مدد التسجيلات لتوفير مساحة للواجهة
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; layoutDirection = View.LAYOUT_DIRECTION_LTR; setPadding(0, 7.dp(), 0, 2.dp()) }
        controls.addView(roundControl("⏮", 38, false) { playEpisode(currentIndex - 1) })
        controls.addView(space(14))
        playButton = roundControl("▶", 66, true) {
            val p = controller
            if (p == null) statusView.text = "يتم تجهيز مشغل الصوت..."
            else if (p.isPlaying) p.pause()
            else if (p.mediaItemCount > 0) p.play()
            else playEpisode(currentIndex)
        }
        controls.addView(playButton)
        controls.addView(space(14))
        controls.addView(roundControl("⏭", 38, false) { playEpisode(currentIndex + 1) })
        card.addView(controls)
        main.addView(card, LinearLayout.LayoutParams(0, -1, 1.55f))
        root.addView(main, LinearLayout.LayoutParams(-1, 0, 1f))

        val listHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(2.dp(), 8.dp(), 2.dp(), 6.dp()) }
        listHeader.addView(label("حلقات المكتبة", 14f, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
        listHeader.addView(label("اسحب جانبياً لاستعراض الحلقات", 10f, MUTED))
        root.addView(listHeader, LinearLayout.LayoutParams(-1, 24.dp()))
        val horizontal = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = true; setFillViewport(false) }
        list = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        horizontal.addView(list)
        root.addView(horizontal, LinearLayout.LayoutParams(-1, 58.dp()))
        root.addView(label("تطبيقاتك", 10f, GOLD, true).apply { setPadding(3.dp(), 1.dp(), 3.dp(), 0.dp()) })
        val appScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        appScroll.addView(buildAppDock())
        root.addView(appScroll, LinearLayout.LayoutParams(-1, 58.dp()))
        setContentView(root)
        refreshDashboard()
        requestPrayerLocation()
        root.post { downloadButton.requestFocus() }
    }




    private fun toggleBluetooth() {
        try {
            @Suppress("DEPRECATION")
            val adapter = android.bluetooth.BluetoothAdapter.getDefaultAdapter()
            if (adapter == null) { openSystemPanel("android.settings.BLUETOOTH_SETTINGS"); return }
            @Suppress("DEPRECATION")
            val ok = if (adapter.isEnabled) adapter.disable() else adapter.enable()
            if (!ok) openSystemPanel("android.settings.BLUETOOTH_SETTINGS")
            else Toast.makeText(this, if (adapter.isEnabled) "تم طلب إيقاف البلوتوث" else "تم طلب تشغيل البلوتوث", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) { openSystemPanel("android.settings.BLUETOOTH_SETTINGS") }
    }

    private fun toggleWifi() {
        try {
            val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as android.net.wifi.WifiManager
            @Suppress("DEPRECATION")
            val ok = wifi.setWifiEnabled(!wifi.isWifiEnabled)
            if (!ok) openSystemPanel(android.provider.Settings.ACTION_WIFI_SETTINGS)
            else Toast.makeText(this, "تم إرسال أمر تبديل الواي فاي", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) { openSystemPanel(android.provider.Settings.ACTION_WIFI_SETTINGS) }
    }

    private fun recordCompletedEpisode() {
        val prefs = getSharedPreferences("qisas", MODE_PRIVATE)
        val done = prefs.getStringSet("completed_episodes", emptySet())?.toMutableSet() ?: mutableSetOf()
        done.add(currentIndex.toString())
        prefs.edit().putStringSet("completed_episodes", done).putInt("completed_count", done.size).apply()
        refreshDashboard()
    }

    private fun quickButton(textValue: String, action: () -> Unit): TextView =
        TextView(this).apply {
            text = textValue; textSize = 10f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); isFocusable = true; isFocusableInTouchMode = true
            setPadding(2.dp(), 2.dp(), 2.dp(), 2.dp())
            background = rounded(Color.argb(35, 255, 255, 255), 9, Color.TRANSPARENT)
            setOnFocusChangeListener { v, focused ->
                v.background = rounded(if (focused) Color.argb(100, 224, 190, 119) else Color.argb(35, 255, 255, 255), 9, Color.TRANSPARENT)
                v.scaleX = if (focused) 1.05f else 1f; v.scaleY = if (focused) 1.05f else 1f
            }
            setOnClickListener { action() }
        }

    private fun openSystemPanel(action: String) {
        try { startActivity(Intent(action)) } catch (_: Exception) {
            try { startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) } catch (_: Exception) {}
        }
    }

    private fun openInputs() {
        for (action in listOf("android.settings.HDMI_SETTINGS", "android.settings.TV_INPUT_SETTINGS", "android.settings.SETTINGS")) {
            try { startActivity(Intent(action)); return } catch (_: Exception) {}
        }
    }

    private fun openHomeSettings() {
        try { startActivity(Intent(android.provider.Settings.ACTION_HOME_SETTINGS)) }
        catch (_: Exception) { openSystemPanel(android.provider.Settings.ACTION_SETTINGS) }
    }

    private fun showCounters() {
        val completed = getSharedPreferences("qisas", MODE_PRIVATE).getInt("completed_count", 0)
        android.app.AlertDialog.Builder(this).setTitle("عدادات المكتبة")
            .setMessage("عدد التسجيلات المتوفرة: ${episodes.size}\nعدد القصص المكتملة: $completed")
            .setPositiveButton("إغلاق", null).show()
    }

    private fun dashboardCard() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        setPadding(8.dp(), 5.dp(), 8.dp(), 5.dp())
        background = rounded(Color.argb(25, 255, 255, 255), 8, Color.TRANSPARENT)
    }

    private fun buildAppDock(): LinearLayout {
        val dock = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL }
        val apps = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(packageManager).toString() }
        apps.forEach { info ->
            val tile = TextView(this).apply {
                text = info.loadLabel(packageManager).toString(); textSize = 10f; gravity = Gravity.CENTER; maxLines = 2
                setTextColor(Color.WHITE); setPadding(5.dp(), 4.dp(), 5.dp(), 3.dp())
                isFocusable = true; isFocusableInTouchMode = true
                val appIcon = info.loadIcon(packageManager); appIcon.setBounds(0, 0, 25.dp(), 25.dp())
                setCompoundDrawables(null, appIcon, null, null); compoundDrawablePadding = 3.dp()
                background = rounded(Color.argb(28, 255, 255, 255), 8, Color.TRANSPARENT)
                setOnFocusChangeListener { v, focused ->
                    v.background = rounded(if (focused) Color.argb(105, 51, 101, 75) else Color.argb(28, 255, 255, 255), 8, Color.TRANSPARENT)
                    v.scaleX = if (focused) 1.08f else 1f; v.scaleY = if (focused) 1.08f else 1f
                }
                setOnClickListener { packageManager.getLaunchIntentForPackage(info.activityInfo.packageName)?.let { try { startActivity(it) } catch (_: Exception) {} } }
            }
            dock.addView(tile, LinearLayout.LayoutParams(68.dp(), 54.dp()).apply { marginStart = 4.dp(); marginEnd = 4.dp() })
        }
        return dock
    }

    private val dashboardTask = object : Runnable {
        override fun run() { refreshDashboard(); handler.postDelayed(this, 30_000) }
    }

    private fun refreshDashboard() {
        val now = Date()
        clockView.text = SimpleDateFormat("hh:mm a", Locale("ar")).format(now)
        dateView.text = SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar")).format(now)
        val completed = getSharedPreferences("qisas", MODE_PRIVATE).getInt("completed_count", 0)
        statsView.text = episodes.size.toString() + " قصة • " + completed + " مكتملة"
        duaView.text = duas[duaIndex]
        duaIndex = (duaIndex + 1) % duas.size
        prayerLocation?.let { prayerView.text = calculatePrayerTimes(it.latitude, it.longitude) }
    }

    private fun requestPrayerLocation() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 741)
            prayerView.text = "اسمح باستخدام الموقع لعرض الصلاة"
            return
        }
        try {
            val lm = getSystemService(LOCATION_SERVICE) as LocationManager
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            for (provider in providers) {
                val last = try { lm.getLastKnownLocation(provider) } catch (_: Exception) { null }
                if (last != null && (prayerLocation == null || last.time > (prayerLocation?.time ?: 0L))) prayerLocation = last
            }
            prayerLocation?.let { prayerView.text = calculatePrayerTimes(it.latitude, it.longitude) }
                ?: run { prayerView.text = "بانتظار إشارة الموقع…" }
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    prayerLocation = location
                    prayerView.text = calculatePrayerTimes(location.latitude, location.longitude)
                }
            }
            providers.forEach { provider ->
                try { if (lm.isProviderEnabled(provider)) lm.requestLocationUpdates(provider, 600000L, 1000f, listener, Looper.getMainLooper()) } catch (_: Exception) {}
            }
        } catch (_: Exception) { prayerView.text = "تعذر قراءة الموقع • اضغط للمحاولة" }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 741 && grantResults.any { it == PackageManager.PERMISSION_GRANTED }) requestPrayerLocation()
        else if (requestCode == 741) prayerView.text = "الموقع غير مفعّل • اضغط للسماح"
    }

    private fun calculatePrayerTimes(latitude: Double, longitude: Double): String {
        val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        val decl = Math.toRadians(23.45 * kotlin.math.sin(2.0 * Math.PI * (284 + day) / 365.0))
        val b = 2.0 * Math.PI * (day - 81) / 364.0
        val equation = 9.87 * kotlin.math.sin(2*b) - 7.53 * kotlin.math.cos(b) - 1.5 * kotlin.math.sin(b)
        val zone = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3600000.0
        val noon = 12.0 + zone - longitude / 15.0 - equation / 60.0
        val lat = Math.toRadians(latitude)
        fun angle(alt: Double): Double {
            val a = Math.toRadians(alt)
            val c = (kotlin.math.sin(a) - kotlin.math.sin(lat) * kotlin.math.sin(decl)) / (kotlin.math.cos(lat) * kotlin.math.cos(decl))
            return if (c !in -1.0..1.0) Double.NaN else Math.toDegrees(kotlin.math.acos(c)) / 15.0
        }
        fun fmt(h: Double): String {
            if (h.isNaN()) return "--:--"
            val m = ((h * 60).toInt() % 1440 + 1440) % 1440
            return String.format(Locale.US, "%02d:%02d", m / 60, m % 60)
        }
        val sunset = angle(-0.833)
        val sunriseHour = noon - sunset
        val sunsetHour = noon + sunset
        val nightLength = if (sunset.isNaN()) 0.0 else (24.0 - 2.0 * sunset).coerceIn(0.0, 24.0)
        val rawDawn = angle(-18.0)
        val rawNight = angle(-17.5)
        // High-latitude fallback: use one seventh of the night when twilight angles do not occur.
        val dawn = if (rawDawn.isNaN() && !sunset.isNaN()) sunriseHour - nightLength / 7.0 else noon - rawDawn
        val isha = if (rawNight.isNaN() && !sunset.isNaN()) sunsetHour + nightLength / 7.0 else noon + rawNight
        val asrAlt = Math.toDegrees(kotlin.math.atan(1.0 / (1.0 + kotlin.math.tan(kotlin.math.abs(lat - decl)))))
        val asr = angle(asrAlt)
        return "الفجر " + fmt(dawn) + "  الظهر " + fmt(noon) + "  العصر " + fmt(noon+asr) +
            "\nالمغرب " + fmt(sunsetHour) + "  العشاء " + fmt(isha)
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
                background = rounded(if (index == currentIndex) Color.argb(85, 44, 83, 62) else Color.argb(22, 255, 255, 255), 8, Color.TRANSPARENT)
                isFocusable = true
                isClickable = true
                setOnFocusChangeListener { v, focused ->
                    v.background = GradientDrawable().apply {
                        setColor(if (focused || index == currentIndex) Color.argb(90, 44, 83, 62) else Color.argb(22, 255, 255, 255))
                        cornerRadius = 13.dp().toFloat()
                        if (focused) setStroke(2.dp(), Color.WHITE)
                    }
                    v.scaleX = if (focused) 1.08f else 1f
                    v.scaleY = if (focused) 1.08f else 1f
                    v.elevation = if (focused) 12.dp().toFloat() else 2.dp().toFloat()
                }
                setOnClickListener { playEpisode(index) }
            }
            tile.addView(label("♫", 18f, GOLD, true).apply { gravity = Gravity.CENTER })
            tile.addView(label(ep.title, 11f, Color.WHITE, true).apply { gravity = Gravity.CENTER; maxLines = 2 })
            list.addView(tile, LinearLayout.LayoutParams(142.dp(), 52.dp()).apply { marginStart = 8.dp(); marginEnd = 8.dp() })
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
                    override fun onIsPlayingChanged(isPlaying: Boolean) { playButton.text = if (isPlaying) "Ⅱ" else "▶" }
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_ENDED) {
                            recordCompletedEpisode()
                            if (currentIndex < episodes.lastIndex) playEpisode(currentIndex + 1)
                        }
                    }
                })
            } catch (_: Exception) { statusView.text = "تعذر تشغيل مشغل الصوت" }
        }, Executor { it.run() })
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
        statusView.text = "يعمل الآن • استمع وتدبّر"
        refreshTileSelection()
    }

    private fun refreshTileSelection() {
        for (i in 0 until list.childCount) {
            val tile = list.getChildAt(i)
            tile.background = rounded(if (i == currentIndex) Color.argb(85, 44, 83, 62) else Color.argb(22, 255, 255, 255), 8, Color.TRANSPARENT)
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
            text = symbol; isFocusable = true; isFocusableInTouchMode = true; textSize = if (primary) 30f else 23f; gravity = Gravity.CENTER
            contentDescription = when (symbol) { "▶" -> "تشغيل أو إيقاف مؤقت"; "⏮" -> "القصة السابقة"; "⏭" -> "القصة التالية"; else -> symbol }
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
    private fun rounded(color: Int, radius: Int, stroke: Int) = GradientDrawable().apply { setColor(color); cornerRadius = radius.dp().toFloat(); if (stroke != Color.TRANSPARENT) setStroke(1.dp(), stroke) }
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

    override fun onDestroy() {
        handler.removeCallbacks(progressTask)
        handler.removeCallbacks(dashboardTask)
        try { unregisterReceiver(completeReceiver) } catch (_: Exception) {}
        controller?.release(); controller = null; controllerFuture = null
        worker.shutdown()
        super.onDestroy()
    }
    companion object {
        private val GOLD = Color.rgb(224, 190, 119)
        private val MUTED = Color.rgb(166, 190, 177)
    }
}
