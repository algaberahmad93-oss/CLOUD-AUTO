package com.basilauto.qisas
import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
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
 data class Episode(val title:String,val resource:String)
 private val episodes=listOf(
  Episode("قصة آدم عليه السلام","adam"),Episode("قصة نوح عليه السلام","nooh"),
  Episode("قصة هود وصالح عليهما السلام","hood_saleh"),Episode("قصة إبراهيم عليه السلام","ibrahim"),
  Episode("قصة لوط وشعيب وإسماعيل وإسحاق عليهم السلام","loot_shoaib_ismail_ishaq"),
  Episode("قصة يوسف عليه السلام","yusuf"),Episode("قصة أيوب ويونس وموسى عليهم السلام","ayoub_younes_mousa"),
  Episode("بقية قصة موسى عليه السلام","mousa_part2"),
  Episode("قصة يوشع وداود وسليمان وزكريا ويحيى عليهم السلام","yosha_dawood_suleiman_zakaria_yahya"),
  Episode("قصة عيسى عليه السلام","issa")
 )
 private var controllerFuture:ListenableFuture<MediaController>?=null
 private var controller:MediaController?=null
 private var currentIndex=0
 private lateinit var titleView:TextView
 private lateinit var numberView:TextView
 private lateinit var statusView:TextView
 private lateinit var playButton:Button
 private lateinit var seekBar:SeekBar
 private lateinit var elapsed:TextView
 private lateinit var duration:TextView
 private val handler=Handler(Looper.getMainLooper())
 private var seeking=false
 private val progressTask=object:Runnable {
  override fun run() {
   val p=controller
   if(p!=null && !seeking) {
    val total=p.duration.takeIf{it>0}?:0L
    val pos=p.currentPosition.coerceAtLeast(0L)
    seekBar.max=total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt().coerceAtLeast(1)
    seekBar.progress=pos.coerceAtMost(seekBar.max.toLong()).toInt()
    elapsed.text=time(pos); duration.text=if(total>0) time(total) else "00:00"
    playButton.text=if(p.isPlaying) "Ⅱ" else "▶"
   }
   handler.postDelayed(this,700)
  }
 }
 override fun onCreate(savedInstanceState:Bundle?) {
  super.onCreate(savedInstanceState)
  window.statusBarColor=Color.rgb(9,30,25); window.navigationBarColor=Color.rgb(9,30,25)
  val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER; setPadding(30,18,30,18); setBackgroundColor(Color.rgb(9,30,25)); layoutDirection=View.LAYOUT_DIRECTION_RTL }
  root.addView(TextView(this).apply { text="قصص الأنبياء"; textSize=30f; gravity=Gravity.CENTER; setTextColor(Color.rgb(225,201,142)); setPadding(8,8,8,2) },LinearLayout.LayoutParams(-1,-2))
  root.addView(TextView(this).apply { text="مكتبة صوتية"; textSize=15f; gravity=Gravity.CENTER; setTextColor(Color.rgb(174,190,181)); setPadding(0,0,0,24) })
  val panel=LinearLayout(this).apply {
   orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER; setPadding(20,18,20,18)
   background=android.graphics.drawable.GradientDrawable().apply { setColor(Color.rgb(20,55,46)); cornerRadius=22f; setStroke(1,Color.rgb(67,112,91)) }
  }
  numberView=TextView(this).apply { text="الحلقة ١ من ١٠"; textSize=15f; gravity=Gravity.CENTER; setTextColor(Color.rgb(215,195,145)) }
  titleView=TextView(this).apply { text=episodes[0].title; textSize=24f; gravity=Gravity.CENTER; setTextColor(Color.WHITE); setPadding(8,12,8,18) }
  statusView=TextView(this).apply { text="ملفات الحلقات الصوتية غير مضافة بعد."; textSize=13f; gravity=Gravity.CENTER; setTextColor(Color.rgb(205,215,208)); setPadding(4,0,4,10) }
  panel.addView(numberView,LinearLayout.LayoutParams(-1,-2)); panel.addView(titleView,LinearLayout.LayoutParams(-1,-2)); panel.addView(statusView,LinearLayout.LayoutParams(-1,-2))
  seekBar=SeekBar(this).apply {
   progressTintList=ColorStateList.valueOf(Color.rgb(220,190,117)); thumbTintList=ColorStateList.valueOf(Color.rgb(238,216,157))
   setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
    override fun onStartTrackingTouch(bar:SeekBar){seeking=true}
    override fun onProgressChanged(bar:SeekBar,value:Int,fromUser:Boolean){}
    override fun onStopTrackingTouch(bar:SeekBar){controller?.seekTo(bar.progress.toLong());seeking=false}
   })
  }
  panel.addView(seekBar,LinearLayout.LayoutParams(-1,-2))
  val times=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
  elapsed=TextView(this).apply{text="00:00";setTextColor(Color.LTGRAY)}
  duration=TextView(this).apply{text="00:00";setTextColor(Color.LTGRAY);gravity=Gravity.END}
  times.addView(elapsed,LinearLayout.LayoutParams(0,-2,1f));times.addView(duration,LinearLayout.LayoutParams(0,-2,1f));panel.addView(times)
  val controls=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER;layoutDirection=View.LAYOUT_DIRECTION_LTR;setPadding(0,18,0,6)}
  controls.addView(controlButton("⏮",54){playEpisode(currentIndex-1)})
  controls.addView(View(this).apply{layoutParams=LinearLayout.LayoutParams(18.dp(),1)})
  playButton=controlButton("▶",76){
   val p=controller
   if(p==null) statusView.text="جارٍ تجهيز المشغّل..."
   else if(p.isPlaying) p.pause()
   else if(p.mediaItemCount>0) p.play()
   else playEpisode(currentIndex)
  }
  controls.addView(playButton)
  controls.addView(View(this).apply{layoutParams=LinearLayout.LayoutParams(18.dp(),1)})
  controls.addView(controlButton("⏭",54){playEpisode(currentIndex+1)})
  panel.addView(controls)
  root.addView(panel,LinearLayout.LayoutParams(-1,0,1f))
  root.addView(TextView(this).apply{text="السابق • تشغيل وإيقاف • التالي";textSize=12f;gravity=Gravity.CENTER;setTextColor(Color.rgb(154,174,162));setPadding(0,14,0,0)})
  setContentView(root);connectPlayback();handler.post(progressTask)
 }
 private fun controlButton(label:String,size:Int,onTap:()->Unit):Button {
  return Button(this).apply {
   text=label;textSize=if(size>60)30f else 23f;isAllCaps=false;setTextColor(Color.WHITE)
   background=android.graphics.drawable.GradientDrawable().apply{shape=android.graphics.drawable.GradientDrawable.OVAL;setColor(if(size>60)Color.rgb(190,151,78) else Color.rgb(38,88,70))}
   setOnClickListener{onTap()};layoutParams=LinearLayout.LayoutParams(size.dp(),size.dp())
  }
 }
 private fun Int.dp()=(this*resources.displayMetrics.density).toInt()
 private fun connectPlayback(){
  val token=SessionToken(this,android.content.ComponentName(this,PlaybackService::class.java))
  val future=MediaController.Builder(this,token).buildAsync();controllerFuture=future
  future.addListener({
   try {
    controller=future.get()
    controller?.addListener(object:Player.Listener{
     override fun onMediaItemTransition(item:MediaItem?,reason:Int){val i=controller?.currentMediaItemIndex?:currentIndex;if(i in episodes.indices){currentIndex=i;showEpisode()}}
     override fun onIsPlayingChanged(isPlaying:Boolean){playButton.text=if(isPlaying)"Ⅱ" else "▶"}
     override fun onPlaybackStateChanged(state:Int){if(state==Player.STATE_ENDED && currentIndex<episodes.lastIndex)playEpisode(currentIndex+1)}
    })
    statusView.text="المشغّل جاهز. اضغط تشغيل."
   }catch(_:Exception){statusView.text="تعذر الاتصال بمشغّل الصوت."}
  },Executor{it.run()})
 }
 private fun playEpisode(index:Int){
  if(index !in episodes.indices)return
  currentIndex=index;showEpisode()
  val p=controller
  if(p==null){statusView.text="انتظر اتصال مشغّل الصوت.";return}
  val ep=episodes[index]
  val id=resources.getIdentifier(ep.resource,"raw",packageName)
  if(id==0){statusView.text="ملف الصوت غير مضمّن: "+ep.resource+".mp3";p.pause();playButton.text="▶";return}
  val uri="android.resource://"+packageName+"/"+id
  val meta=MediaMetadata.Builder().setTitle(ep.title).setArtist("قصص الأنبياء").build()
  p.setMediaItem(MediaItem.Builder().setUri(uri).setMediaMetadata(meta).build());p.prepare();p.play()
  statusView.text="يعمل الآن"
 }
 private fun showEpisode(){titleView.text=episodes[currentIndex].title;numberView.text="الحلقة "+(currentIndex+1)+" من "+episodes.size;seekBar.progress=0;elapsed.text="00:00";duration.text="00:00"}
 private fun time(ms:Long):String{val s=(ms/1000).coerceAtLeast(0);return String.format(Locale.US,"%02d:%02d",s/60,s%60)}
 override fun onDestroy(){handler.removeCallbacks(progressTask);controller?.release();controller=null;controllerFuture=null;super.onDestroy()}
}