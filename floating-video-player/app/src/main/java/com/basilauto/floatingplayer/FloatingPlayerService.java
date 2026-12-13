package com.basilauto.floatingplayer;
import android.app.Service;import android.content.Intent;import android.graphics.PixelFormat;import android.net.Uri;import android.os.IBinder;import android.view.*;import android.widget.*;import androidx.media3.common.MediaItem;import androidx.media3.exoplayer.ExoPlayer;import androidx.media3.ui.PlayerView;
public class FloatingPlayerService extends Service {
 WindowManager wm;View panel;ExoPlayer player;WindowManager.LayoutParams lp;
 @Override public int onStartCommand(Intent i,int f,int id){String src=i.getStringExtra("source");if(src==null)return START_NOT_STICKY;if(panel!=null)close();
 wm=(WindowManager)getSystemService(WINDOW_SERVICE);LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(0xEE101010);
 LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.RIGHT);TextView drag=new TextView(this);drag.setText("⋮⋮");drag.setTextColor(0xffffffff);drag.setTextSize(20);bar.addView(drag,new LinearLayout.LayoutParams(0,42,1));
 Button x=new Button(this);x.setText("×");bar.addView(x,new LinearLayout.LayoutParams(52,42));root.addView(bar);
 PlayerView view=new PlayerView(this);view.setUseController(true);root.addView(view,new LinearLayout.LayoutParams(-1,0,1));
 player=new ExoPlayer.Builder(this).build();view.setPlayer(player);player.setMediaItem(MediaItem.fromUri(Uri.parse(src)));player.prepare();player.play();
 x.setOnClickListener(v->close());
 lp=new WindowManager.LayoutParams(520,320,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);lp.gravity=Gravity.TOP|Gravity.LEFT;lp.x=30;lp.y=30;
 drag.setOnTouchListener(new View.OnTouchListener(){float sx,sy;int ox,oy;public boolean onTouch(View v,MotionEvent e){if(e.getAction()==0){sx=e.getRawX();sy=e.getRawY();ox=lp.x;oy=lp.y;return true;}if(e.getAction()==2){lp.x=ox+(int)(e.getRawX()-sx);lp.y=oy+(int)(e.getRawY()-sy);wm.updateViewLayout(panel,lp);return true;}return true;}});
 panel=root;wm.addView(panel,lp);return START_NOT_STICKY;}
 void close(){if(player!=null){player.release();player=null;}if(panel!=null){wm.removeView(panel);panel=null;}stopSelf();}
 @Override public void onDestroy(){close();super.onDestroy();}@Override public IBinder onBind(Intent i){return null;}
}
