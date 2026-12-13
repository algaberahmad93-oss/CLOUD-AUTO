package com.basilauto.floatingplayer;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.*;
public class MainActivity extends Activity {
 EditText source; static final int PICK=41;
 @Override public void onCreate(Bundle b){super.onCreate(b);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(24,24,24,24);root.setGravity(Gravity.CENTER_VERTICAL);
  TextView title=new TextView(this);title.setText("مشغّل الفيديو العائم");title.setTextSize(25);root.addView(title);
  source=new EditText(this);source.setSingleLine(true);source.setHint("رابط فيديو مباشر MP4 أو HLS");root.addView(source);
  Button browse=new Button(this);browse.setText("اختيار فيديو من الجهاز");browse.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("video/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK);});root.addView(browse);
  Button play=new Button(this);play.setText("تشغيل في نافذة عائمة");play.setOnClickListener(v->{if(!Settings.canDrawOverlays(this)){startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));return;}String s=source.getText().toString().trim();if(s.isEmpty()){source.setError("اختر فيديو أولاً");return;}Intent i=new Intent(this,FloatingPlayerService.class);i.putExtra("source",s);startService(i);moveTaskToBack(true);});root.addView(play);setContentView(root);
 }
 @Override protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r==PICK&&c==RESULT_OK&&d!=null){Uri u=d.getData();getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);source.setText(u.toString());}}
}
