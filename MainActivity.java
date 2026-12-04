package com.cloudauto.launcher;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private final int gold = Color.rgb(220, 174, 76);
    private final int panel = Color.rgb(22, 31, 47);
    private TextView speedText, speedHint, clockText, dateText;
    private LocationManager locationManager;
    private LocationListener listener;
    private int speed = 0;
    private boolean metric = true;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        buildDashboard();
        updateClock();
        requestGps();
    }

    private GradientDrawable bg(int color, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(18));
        d.setStroke(dp(1), stroke);
        return d;
    }
    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }
    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }
    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    private LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); return l;
    }
    private LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w < 0 ? w : dp(w), h < 0 ? h : dp(h), weight);
    }
    private void card(LinearLayout parent, View child, float weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, weight);
        p.setMargins(dp(5), dp(5), dp(5), dp(5));
        child.setBackground(bg(panel, Color.rgb(65, 87, 115)));
        child.setPadding(dp(8), dp(8), dp(8), dp(8));
        parent.addView(child, p);
    }
    private void buildDashboard() {
        LinearLayout root = vertical();
        root.setPadding(dp(8), dp(24), dp(8), dp(8));
        root.setBackgroundColor(Color.rgb(8, 11, 18));
        setContentView(root);

        LinearLayout header = horizontal();
        TextView brand = text("✦  CLOUD AUTO", 20, gold, true);
        brand.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        header.addView(brand, lp(0, 42, 1));
        clockText = text("--:--", 22, Color.WHITE, true);
        header.addView(clockText, lp(90, 42, 0));
        dateText = text("--", 11, 0xFFB8C4D5, false);
        header.addView(dateText, lp(105, 42, 0));
        root.addView(header, lp(-1, 44, 0));

        LinearLayout row1 = horizontal();
        LinearLayout speedCard = vertical();
        speedCard.addView(text("GPS SPEED", 12, 0xFFB8C4D5, true), lp(-1, 25, 0));
        speedText = text("0", 54, Color.WHITE, true);
        speedCard.addView(speedText, lp(-1, 65, 0));
        speedHint = text("km/h  •  بانتظار إشارة GPS", 12, gold, false);
        speedCard.addView(speedHint, lp(-1, 28, 0));
        card(row1, speedCard, 1);

        LinearLayout mapCard = vertical();
        mapCard.addView(text("MAP  •  الخرائط", 15, gold, true), lp(-1, 30, 0));
        mapCard.addView(text("سيتم ربط خرائط Google أو مزود خرائط مدعوم\nبعد إضافة مفتاح الخرائط", 13, Color.WHITE, false), lp(-1, 0, 1));
        Button mapButton = new Button(this); mapButton.setText("فتح تطبيق الخرائط");
        mapButton.setOnClickListener(v -> openMaps());
        mapCard.addView(mapButton, lp(-1, 44, 0));
        card(row1, mapCard, 1.5f);
        root.addView(row1, lp(-1, 0, 1.2f));

        LinearLayout row2 = horizontal();
        LinearLayout media = vertical();
        media.addView(text("♫  MEDIA", 16, gold, true), lp(-1, 30, 0));
        media.addView(text("مشغل الموسيقى\nسيتم ربط التحكم بالوسائط", 13, Color.WHITE, false), lp(-1, 0, 1));
        Button play = new Button(this); play.setText("تشغيل / إيقاف");
        media.addView(play, lp(-1, 42, 0));
        card(row2, media, 1);

        LinearLayout info = vertical();
        info.addView(text("☀  WEATHER", 16, gold, true), lp(-1, 30, 0));
        info.addView(text("--°  الطقس\nيتطلب اتصال إنترنت ومصدر طقس", 13, Color.WHITE, false), lp(-1, 0, 1));
        card(row2, info, 1);
        LinearLayout prayer = vertical();
        prayer.addView(text("۞  أذكار وأوقات الصلاة", 15, gold, true), lp(-1, 30, 0));
        prayer.addView(text("سبحان الله وبحمده\nسبحان الله العظيم", 16, Color.WHITE, false), lp(-1, 0, 1));
        card(row2, prayer, 1);
        root.addView(row2, lp(-1, 0, 1));

        LinearLayout footer = horizontal();
        String[] shortcuts = {"الهاتف", "الخرائط", "الموسيقى", "YouTube", "الإعدادات"};
        for (String s : shortcuts) {
            Button b = new Button(this); b.setText(s); b.setTextSize(10);
            b.setTextColor(Color.WHITE); b.setAllCaps(false);
            b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF27364C));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(44), 1);
            p.setMargins(dp(3), dp(5), dp(3), 0); footer.addView(b, p);
            b.setOnClickListener(v -> {
                if (s.equals("الخرائط")) openMaps();
                else if (s.equals("الإعدادات")) showSettings();
                else Toast.makeText(this, "سيتم ربط " + s + " في المرحلة التالية", Toast.LENGTH_SHORT).show();
            });
        }
        root.addView(footer, lp(-1, 50, 0));
    }
    private void updateClock() {
        if (clockText != null) {
            Date now = new Date();
            clockText.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));
            dateText.setText(new SimpleDateFormat("EEE  dd/MM", Locale.getDefault()).format(now));
            clockText.postDelayed(this::updateClock, 30000);
        }
    }
    private void requestGps() {
        locationManager = (LocationManager)getSystemService(LOCATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 7);
            return;
        }
        startGps();
    }
    private void startGps() {
        try {
            if (locationManager == null) return;
            listener = new LocationListener() {
                @Override public void onLocationChanged(Location l) {
                    speed = Math.round(l.getSpeed() * 3.6f);
                    speedText.setText(String.valueOf(speed));
                    speedHint.setText("km/h  •  GPS " + (l.hasAccuracy() ? "±" + Math.round(l.getAccuracy()) + "m" : ""));
                }
                @Override public void onStatusChanged(String p, int s, Bundle e) {}
                @Override public void onProviderEnabled(String p) {}
                @Override public void onProviderDisabled(String p) { speedHint.setText("فعّل GPS لقراءة السرعة"); }
            };
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER))
                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500, 1, listener);
            else speedHint.setText("فعّل GPS لقراءة السرعة");
        } catch (SecurityException e) { speedHint.setText("إذن الموقع غير متاح"); }
    }
    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) {
        super.onRequestPermissionsResult(r,p,g);
        if (r == 7 && g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) startGps();
        else speedHint.setText("يلزم السماح بإذن الموقع");
    }
    private void openMaps() {
        try {
            android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse("https://www.google.com/maps"));
            startActivity(i);
        } catch (Exception e) { Toast.makeText(this, "لم يتم العثور على تطبيق خرائط", Toast.LENGTH_LONG).show(); }
    }
    private void showSettings() {
        String[] items = {"المظهر الذهبي (قريباً)", "المظهر الأزرق (قريباً)", "تخصيص البطاقات (قريباً)", "تبديل ترتيب البطاقات (قريباً)"};
        new android.app.AlertDialog.Builder(this).setTitle("إعدادات CLOUD AUTO")
            .setItems(items, (d,w) -> Toast.makeText(this, "هذه الخاصية ضمن المرحلة التالية", Toast.LENGTH_SHORT).show())
            .setNegativeButton("إغلاق", null).show();
    }
    @Override protected void onDestroy() {
        super.onDestroy();
        if (locationManager != null && listener != null) locationManager.removeUpdates(listener);
    }
}
