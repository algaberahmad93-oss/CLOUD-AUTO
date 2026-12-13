package com.basilauto.floatingplayer;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(28, 28, 28, 28);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(0xFF101820);

        TextView title = new TextView(this);
        title.setText("مشغّل YouTube العائم");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(25);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView note = new TextView(this);
        note.setText("يفتح YouTube داخل نافذة مستقلة فوق التطبيقات. اسمح بالظهور فوق التطبيقات عند الطلب.");
        note.setTextColor(0xFFD8E1E8);
        note.setTextSize(16);
        note.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.setMargins(0, 20, 0, 24);
        root.addView(note, np);

        Button start = new Button(this);
        start.setText("فتح YouTube في نافذة عائمة");
        start.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Intent permission = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
                startActivity(permission);
                Toast.makeText(this, "فعّل السماح بالظهور فوق التطبيقات ثم ارجع واضغط الزر", Toast.LENGTH_LONG).show();
                return;
            }
            startService(new Intent(this, FloatingPlayerService.class));
            moveTaskToBack(true);
        });
        root.addView(start, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
    }
}