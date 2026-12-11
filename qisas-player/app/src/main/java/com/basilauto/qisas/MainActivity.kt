package com.basilauto.qisas
import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.Executor
class MainActivity : Activity() {
 private val titles = listOf("قصة آدم عليه السلام","قصة نوح عليه السلام","قصة هود وصالح عليهما السلام","قصة إبراهيم عليه السلام","قصة لوط وشعيب وإسماعيل وإسحاق عليهم السلام","قصة يوسف عليه السلام","قصة أيوب ويونس وموسى عليهم السلام","بقية قصة موسى عليه السلام","قصة يوشع وداود وسليمان وزكريا ويحيى عليهم السلام","قصة عيسى عليه السلام")
 // لا تستخدم صفحات ويب كرابط صوت؛ يلزم رابط MP3/M4A مباشر وموثوق لكل حلقة.
 private val audioUrls = emptyList<String>()
 private var controllerFuture: ListenableFuture<MediaController>? = null
 private var controller: MediaController? = null
 private lateinit var status: TextView
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  window.statusBarColor=Color.rgb(14,35,30); window.navigationBarColor=Color.rgb(14,35,30)
  val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(20,12,20,10); setBackgroundColor(Color.rgb(12,28,25)) }
  root.addView(TextView(this).apply { text="قِصَصُ الأَنْبِيَاءِ"; textSize=29f; setTextColor(Color.WHITE); gravity=Gravity.CENTER; setPadding(8,8,8,2) },LinearLayout.LayoutParams(-1,-2))
  root.addView(TextView(this).apply { text="استمع إلى قصص الأنبياء"; textSize=16f; setTextColor(Color.rgb(205,190,145)); gravity=Gravity.CENTER; setPadding(4,0,4,8) })
  status=TextView(this).apply { text="مشغّل صوت يدعم الاستمرار بالخلفية عند توفر التسجيلات المباشرة."; textSize=14f; setTextColor(Color.LTGRAY); gravity=Gravity.CENTER; setPadding(8,6,8,8) }; root.addView(status)
  root.addView(Button(this).apply { text="تشغيل / إيقاف مؤقت"; isAllCaps=false; setOnClickListener { val p=controller; if(p==null) status.text="المشغّل غير متصل بعد" else if(p.isPlaying) p.pause() else p.play() } },LinearLayout.LayoutParams(-1,-2))
  val scroll=ScrollView(this); val list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
  titles.forEachIndexed { index,title ->
   val b=Button(this).apply { text="%02d  •  %s".format(index+1,title); textSize=16f; isAllCaps=false; setTextColor(Color.WHITE); setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(34,75,63))); setOnClickListener { playEpisode(index) } }
   val lp=LinearLayout.LayoutParams(-1,-2); lp.setMargins(0,4,0,4); list.addView(b,lp)
  }
  scroll.addView(list); root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f)); setContentView(root); connectPlayback()
 }
 private fun connectPlayback() {
  val token=SessionToken(this,android.content.ComponentName(this,PlaybackService::class.java))
  val future=MediaController.Builder(this,token).buildAsync(); controllerFuture=future
  future.addListener({ try { controller=future.get(); status.text="تم تجهيز خدمة مشغّل الصوت." } catch(_:Exception) { status.text="تعذر الاتصال بخدمة الصوت." } },Executor { it.run() })
 }
 private fun playEpisode(index:Int) {
  val url=audioUrls.getOrNull(index)
  if(url.isNullOrBlank()) { status.text="الحلقة: ${titles[index]} — رابط التسجيل الصوتي المباشر غير متوفر بعد."; return }
  val p=controller
  if(p==null) { status.text="انتظر اتصال مشغّل الصوت."; return }
  val metadata=MediaMetadata.Builder().setTitle(titles[index]).setArtist("قصص الأنبياء").build()
  p.setMediaItem(MediaItem.Builder().setUri(url).setMediaMetadata(metadata).build()); p.prepare(); p.play()
  status.text="يعمل الآن: ${titles[index]}"
 }
 override fun onDestroy() { controller?.release(); controller=null; controllerFuture=null; super.onDestroy() }
}