package com.basilauto.qisas

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.content.Intent
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {
    private val titles = listOf(
        "قصة آدم عليه السلام","قصة نوح عليه السلام","قصة هود وصالح عليهما السلام",
        "قصة إبراهيم عليه السلام","قصة لوط وشعيب وإسماعيل وإسحاق عليهم السلام",
        "قصة يوسف عليه السلام","قصة أيوب ويونس وموسى عليهم السلام",
        "بقية قصة موسى عليه السلام","قصة يوشع وداود وسليمان وزكريا ويحيى عليهم السلام",
        "قصة عيسى عليه السلام"
    )
    private val urls = listOf(
        "https://audio.islamweb.net/audio/info/118695/",
        "https://audio.islamweb.net/audio/lectures/78/"
    )
    private lateinit var status: TextView
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(14,35,30)
        window.navigationBarColor = Color.rgb(14,35,30)
        val root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(22,16,22,12); setBackgroundColor(Color.rgb(12,28,25)) }
        val header = TextView(this).apply { text="قِصَصُ الأَنْبِيَاءِ"; textSize=28f; setTextColor(Color.WHITE); gravity=Gravity.CENTER; setPadding(8,10,8,4) }
        root.addView(header, LinearLayout.LayoutParams(-1,-2))
        val sub = TextView(this).apply { text="الشيخ نبيل العوضي  •  استماع صوتي"; textSize=16f; setTextColor(Color.rgb(205,190,145)); gravity=Gravity.CENTER; setPadding(4,0,4,12) }
        root.addView(sub)
        status = TextView(this).apply { text="اختر القصة للاستماع من المصدر الأصلي"; textSize=15f; setTextColor(Color.LTGRAY); gravity=Gravity.CENTER; setPadding(8,8,8,12) }
        root.addView(status)
        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        titles.forEachIndexed { i, title ->
            val b = Button(this).apply {
                text = "%02d  •  %s".format(i+1,title)
                textSize=17f; isAllCaps=false; setTextColor(Color.WHITE)
                setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(34,75,63)))
                setOnClickListener {
                    status.text = "فتح التسجيل الأصلي: $title"
                    val url = if (i==0) urls[0] else "https://audio.islamweb.net/audio/lectures/78/"
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            }
            val lp = LinearLayout.LayoutParams(-1,-2); lp.setMargins(0,5,0,5); list.addView(b,lp)
        }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
        val foot = TextView(this).apply { text="يتطلب الاتصال بالإنترنت للاستماع من الناشر"; textSize=13f; setTextColor(Color.rgb(190,190,180)); gravity=Gravity.CENTER; setPadding(4,8,4,2) }
        root.addView(foot)
        setContentView(root)
    }
}
