package com.cloudauto.launcher;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Color;
import android.graphics.Typeface;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebSettings;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String PREFS = "cloud_auto_settings";
    private SharedPreferences prefs;
    private int theme = 0, gauge = 0;
    private boolean mph = false;
    private int speed = 0;
    private TextView speedValue, speedUnit, clock, date, gpsStatus, themeLabel, gaugeLabel, adhkarText;
    private int adhkarIndex;
    private WebView mapWebView;
    private final String[] adhkarList = {
        "سبحان الله وبحمده، سبحان الله العظيم",
        "أستغفر الله وأتوب إليه",
        "لا إله إلا الله وحده لا شريك له",
        "اللهم صل وسلم على نبينا محمد",
        "سبحان الله، والحمد لله، ولا إله إلا الله، والله أكبر",
        "لا حول ولا قوة إلا بالله",
        "حسبي الله ونعم الوكيل",
        "اللهم اغفر لي وارحمني واهدني وارزقني",
        "رب اغفر لي ولوالدي وللمؤمنين",
        "رضيت بالله رباً، وبالإسلام ديناً، وبمحمد نبياً",
        "اللهم أنت السلام ومنك السلام تباركت يا ذا الجلال والإكرام",
        "أستغفر الله العظيم الذي لا إله إلا هو الحي القيوم وأتوب إليه"
    };
    private GaugeView gaugeView;
    private LocationManager locationManager;
    private LocationListener locationListener;
    private final int gold = Color.rgb(238, 190, 83);
    private final int red = Color.rgb(196, 25, 30);
    private int accent() { return theme == 1 ? Color.rgb(71, 166, 255) : theme == 2 ? Color.rgb(235, 65, 65) : gold; }
    private int background() { return theme == 1 ? Color.rgb(8, 20, 35) : theme == 2 ? Color.rgb(27, 8, 12) : Color.rgb(8, 11, 18); }
    private int panel() { return theme == 1 ? Color.rgb(18, 42, 66) : theme == 2 ? Color.rgb(55, 20, 24) : Color.rgb(22, 31, 47); }
    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        theme = prefs.getInt("theme", 0); gauge = prefs.getInt("gauge", 0); mph = prefs.getBoolean("mph", false); adhkarIndex = prefs.getInt("adhkar_index", 0);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        buildDashboard(); updateClock(); requestGps();
    }
    private TextView label(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.CENTER); if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return t;
    }
    private LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); return l; }
    private LinearLayout col() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout.LayoutParams lp(int w, int h, float weight) { return new LinearLayout.LayoutParams(w < 0 ? w : dp(w), h < 0 ? h : dp(h), weight); }
    private void card(LinearLayout parent, View child, float weight) {
        child.setBackground(new android.graphics.drawable.GradientDrawable() {{
            setColor(panel()); setCornerRadius(dp(18)); setStroke(dp(1), 0xFF53627A);
        }});
        child.setPadding(dp(9), dp(7), dp(9), dp(7));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, weight);
        p.setMargins(dp(4), dp(4), dp(4), dp(4)); parent.addView(child, p);
    }
    private void buildDashboard() {
        LinearLayout root = col(); root.setPadding(dp(8), dp(10), dp(8), dp(7)); root.setBackgroundColor(background()); setContentView(root);
        LinearLayout head = row();
        TextView brand = label("CLOUD AUTO", 20, accent(), true); brand.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        head.addView(brand, lp(0, 42, 1));
        clock = label("--:--", 21, Color.WHITE, true); head.addView(clock, lp(78, 42, 0));
        date = label("--", 11, 0xFFB8C4D5, false); head.addView(date, lp(92, 42, 0)); root.addView(head, lp(-1, 44, 0));

        LinearLayout main = row(); LinearLayout speedCard = col();
        speedCard.addView(label("GPS SPEED", 12, 0xFFB8C4D5, true), lp(-1, 23, 0));
        gaugeView = new GaugeView(); speedCard.addView(gaugeView, lp(-1, 0, 1));
        speedValue = label("0", 42, Color.WHITE, true); speedCard.addView(speedValue, lp(-1, 48, 0));
        speedUnit = label(mph ? "MPH" : "KM/H", 12, accent(), true); speedCard.addView(speedUnit, lp(-1, 22, 0));
        gpsStatus = label("بانتظار إشارة GPS", 10, 0xFFB8C4D5, false); speedCard.addView(gpsStatus, lp(-1, 22, 0));
        card(main, speedCard, 1.05f);

        LinearLayout map = col(); map.addView(label("الخرائط المدمجة", 17, accent(), true), lp(-1, 35, 0));
        mapWebView = new WebView(this);
        WebSettings mapSettings = mapWebView.getSettings();
        mapSettings.setJavaScriptEnabled(true); mapSettings.setDomStorageEnabled(true);
        mapWebView.setWebViewClient(new WebViewClient());
        mapWebView.setBackgroundColor(0xFF101820);
        mapWebView.loadUrl("https://www.google.com/maps");
        map.addView(mapWebView, lp(-1, 0, 1));
        Button mapBtn = button("فتح الملاحة الكاملة"); mapBtn.setOnClickListener(v -> openMaps()); map.addView(mapBtn, lp(-1, 42, 0));
        card(main, map, 1); root.addView(main, lp(-1, 0, 1.1f));

        LinearLayout infoRow = row();
        LinearLayout media = col(); media.addView(label("MEDIA", 15, accent(), true), lp(-1, 30, 0));
        media.addView(label("الموسيقى والوسائط", 13, Color.WHITE, false), lp(-1, 0, 1));
        Button mediaBtn = button("فتح الموسيقى"); mediaBtn.setOnClickListener(v -> launch("android.intent.action.MUSIC_PLAYER")); media.addView(mediaBtn, lp(-1, 42, 0)); card(infoRow, media, 1);
        LinearLayout adhkar = col(); adhkar.addView(label("أذكار", 15, accent(), true), lp(-1, 30, 0));
        adhkarText = label(adhkarList[adhkarIndex], 14, Color.WHITE, true);
        adhkar.addView(adhkarText, lp(-1, 0, 1));
        Button nextDhikr = button("الذكر التالي"); nextDhikr.setOnClickListener(v -> {
            adhkarIndex = (adhkarIndex + 1) % adhkarList.length;
            prefs.edit().putInt("adhkar_index", adhkarIndex).apply();
            adhkarText.setText(adhkarList[adhkarIndex]);
        });
        adhkar.addView(nextDhikr, lp(-1, 36, 0)); card(infoRow, adhkar, 1);
        LinearLayout weather = col(); weather.addView(label("الطقس", 15, accent(), true), lp(-1, 30, 0));
        weather.addView(label("افتح توقعات الطقس", 13, Color.WHITE, false), lp(-1, 0, 1));
        Button weatherBtn = button("عرض الطقس"); weatherBtn.setOnClickListener(v -> openUrl("https://weather.google.com/")); weather.addView(weatherBtn, lp(-1, 42, 0)); card(infoRow, weather, 1);
        root.addView(infoRow, lp(-1, 0, 1));

        LinearLayout footer = row();
        Button settings = button("الإعدادات"); settings.setOnClickListener(v -> showSettings());
        Button youtube = button("YouTube"); youtube.setOnClickListener(v -> openUrl("https://m.youtube.com"));
        Button phone = button("الهاتف"); phone.setOnClickListener(v -> launch(Intent.ACTION_DIAL));
        footer.addView(phone, lp(0, 46, 1)); footer.addView(youtube, lp(0, 46, 1)); footer.addView(settings, lp(0, 46, 1));
        root.addView(footer, lp(-1, 50, 0));
    }
    private Button button(String text) {
        Button b = new Button(this); b.setText(text); b.setTextSize(11); b.setAllCaps(false); b.setTextColor(Color.WHITE);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF35465D)); return b;
    }
    private void showSettings() {
        String[] options = {"شكل العداد: دائري / قوس / شريطي", "الثيم: ذهبي / أزرق / أحمر", "الوحدة: km/h أو mph"};
        new AlertDialog.Builder(this).setTitle("تخصيص CLOUD AUTO").setItems(options, (d, which) -> {
            if (which == 0) new AlertDialog.Builder(this).setTitle("شكل عداد السرعة")
                .setSingleChoiceItems(new String[]{"دائري","قوس","شريطي"}, gauge, (dialog, selected) -> {
                    gauge = selected; prefs.edit().putInt("gauge", gauge).apply(); gaugeView.invalidate(); dialog.dismiss();
                }).setNegativeButton("إغلاق", null).show();
            if (which == 1) new AlertDialog.Builder(this).setTitle("اختر اللون")
                .setSingleChoiceItems(new String[]{"ذهبي","أزرق","أحمر"}, theme, (dialog, selected) -> {
                    theme = selected; prefs.edit().putInt("theme", theme).apply(); buildDashboard(); dialog.dismiss();
                }).setNegativeButton("إغلاق", null).show();
            if (which == 2) {
                mph = !mph; prefs.edit().putBoolean("mph", mph).apply(); updateSpeed(); speedUnit.setText(mph ? "MPH" : "KM/H"); gaugeView.invalidate();
            }
        }).setNegativeButton("إغلاق", null).show();
    }
    private void updateClock() {
        if (clock == null) return;
        Date now = new Date(); clock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));
        date.setText(new SimpleDateFormat("EEE dd/MM", Locale.getDefault()).format(now));
        clock.postDelayed(this::updateClock, 30000);
    }
    private void requestGps() {
        locationManager = (LocationManager)getSystemService(LOCATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 7); return;
        }
        startGps();
    }
    private void startGps() {
        try {
            if (locationManager == null) return;
            locationListener = new LocationListener() {
                @Override public void onLocationChanged(Location l) {
                    speed = Math.round(l.getSpeed() * 3.6f); updateSpeed();
                    gpsStatus.setText(l.hasAccuracy() ? "GPS دقة ±" + Math.round(l.getAccuracy()) + "m" : "GPS متصل");
                }
                @Override public void onStatusChanged(String p,int s,Bundle b) {}
                @Override public void onProviderEnabled(String p) {}
                @Override public void onProviderDisabled(String p) { gpsStatus.setText("فعّل GPS"); }
            };
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER))
                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500, 1, locationListener);
            else gpsStatus.setText("فعّل GPS لقراءة السرعة");
        } catch (SecurityException e) { gpsStatus.setText("إذن الموقع غير متاح"); }
    }
    private void updateSpeed() { if (speedValue != null) speedValue.setText(String.valueOf(mph ? Math.round(speed * .621371f) : speed)); if (gaugeView != null) gaugeView.invalidate(); }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g) {
        super.onRequestPermissionsResult(r,p,g);
        if (r == 7 && g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) startGps();
        else if (gpsStatus != null) gpsStatus.setText("اسمح بإذن الموقع لتشغيل العداد");
    }
    private void openMaps() { openUrl("https://www.google.com/maps"); }
    private void openUrl(String url) { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception e) { Toast.makeText(this,"تعذر فتح الرابط",Toast.LENGTH_SHORT).show(); } }
    private void launch(String action) { try { startActivity(new Intent(action)); } catch (Exception e) { Toast.makeText(this,"التطبيق غير متوفر",Toast.LENGTH_SHORT).show(); } }
    @Override protected void onDestroy() { super.onDestroy(); if (locationManager != null && locationListener != null) locationManager.removeUpdates(locationListener); if (mapWebView != null) mapWebView.destroy(); }

    private class GaugeView extends View {
        private final Paint p = new Paint(3);
        GaugeView() { super(MainActivity.this); setLayerType(View.LAYER_TYPE_SOFTWARE, null); }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c); float w=getWidth(), h=getHeight(), cx=w/2f, cy=h*.58f, radius=Math.min(w*.38f,h*.48f);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(7)); p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0xFF465367);
            if (gauge == 2) { c.drawRoundRect(new RectF(w*.12f,h*.35f,w*.88f,h*.65f),dp(12),dp(12),p); p.setColor(accent()); p.setStyle(Paint.Style.FILL); c.drawRoundRect(new RectF(w*.12f,h*.35f,w*(.12f+.76f*Math.min(1,speed/(mph?124f:200f))),h*.65f),dp(12),dp(12),p); }
            else { float start=gauge==0?135:180, sweep=gauge==0?270:180; c.drawArc(cx-radius,cy-radius,cx+radius,cy+radius,start,sweep,false,p); p.setColor(accent()); c.drawArc(cx-radius,cy-radius,cx+radius,cy+radius,start,sweep*Math.min(1,speed/(mph?124f:200f)),false,p); }
            p.setStyle(Paint.Style.FILL); p.setColor(0xFFB8C4D5); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(dp(11)); c.drawText("0                         " + (mph?"120 MPH":"200 KM/H"),cx,h-dp(5),p);
        }
    }
}
