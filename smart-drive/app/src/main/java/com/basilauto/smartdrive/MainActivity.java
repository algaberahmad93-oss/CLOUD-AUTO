package com.basilauto.smartdrive;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity implements LocationListener {
    private static final int GOLD = Color.rgb(255, 215, 0);
    private static final int BG = Color.rgb(8, 15, 29);
    private static final int PANEL = Color.rgb(17, 29, 48);
    private static final int MUTED = Color.rgb(164, 179, 198);
    private LinearLayout root, content;
    private TextView clock, date, speedValue, speedHint;
    private LocationManager locationManager;
    private final Handler handler = new Handler();
    private String currentPage = "home";
    private SharedPreferences prefs;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        prefs = getSharedPreferences("smart_drive", MODE_PRIVATE);
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        render();
        updateClock();
        handler.post(clockTick);
        startGps();
    }

    private final Runnable clockTick = new Runnable() {
        @Override public void run() { updateClock(); handler.postDelayed(this, 1000); }
    };

    private void updateClock() {
        if (clock == null) return;
        Date now = new Date();
        clock.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));
        date.setText(new SimpleDateFormat("EEEE، d MMMM", new Locale("ar")).format(now));
    }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable shape(int color, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(2), stroke);
        return d;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.CENTER); t.setFontFeatureSettings("kern");
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setPadding(dp(6), dp(4), dp(6), dp(4));
        return t;
    }

    private Button action(String label, Runnable click) {
        Button b = new Button(this);
        b.setText(label); b.setTextSize(15); b.setAllCaps(false);
        b.setTextColor(Color.WHITE); b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setFocusable(true); b.setFocusableInTouchMode(true);
        b.setPadding(dp(10), dp(5), dp(10), dp(5));
        b.setBackground(shape(PANEL, Color.rgb(44, 64, 88), 14));
        b.setOnFocusChangeListener((v, focused) -> {
            b.setBackground(shape(focused ? GOLD : PANEL, focused ? Color.WHITE : Color.rgb(44,64,88), 14));
            b.setTextColor(focused ? BG : Color.WHITE);
        });
        b.setOnClickListener(v -> click.run());
        return b;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l;
    }
    private LinearLayout.LayoutParams weight(int w) {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, w);
    }

    private void render() {
        root = column(); root.setPadding(dp(16), dp(10), dp(16), dp(10)); root.setBackgroundColor(BG);
        setContentView(root);
        LinearLayout header = row();
        LinearLayout brand = column();
        TextView title = text("SMART DRIVE", 17, GOLD, true); title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        TextView subtitle = text("مركز القيادة الذكي", 12, MUTED, false); subtitle.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        brand.addView(title); brand.addView(subtitle);
        header.addView(brand, new LinearLayout.LayoutParams(0, dp(54), 1));
        LinearLayout timeBox = column();
        clock = text("00:00", 30, Color.WHITE, true);
        date = text("", 11, MUTED, false);
        timeBox.addView(clock); timeBox.addView(date);
        header.addView(timeBox, new LinearLayout.LayoutParams(dp(180), dp(58)));
        root.addView(header, new LinearLayout.LayoutParams(-1, dp(64)));
        View line = new View(this); line.setBackgroundColor(Color.rgb(38,54,76));
        root.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));

        content = column();
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, 0, 1);
        cp.topMargin = dp(10); cp.bottomMargin = dp(8);
        root.addView(content, cp);
        if ("home".equals(currentPage)) showHome(); else showPage(currentPage);
        LinearLayout nav = row();
        String[][] navItems = {{"الرئيسية","home"},{"القيادة","drive"},{"الطقس","weather"},{"الصلاة","prayer"},{"الصوتيات","audio"},{"الإعدادات","settings"}};
        for (String[] item : navItems) {
            Button b = action(item[0], () -> { currentPage = item[1]; render(); });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(48), 1);
            p.setMargins(dp(3), 0, dp(3), 0); nav.addView(b, p);
        }
        root.addView(nav, new LinearLayout.LayoutParams(-1, dp(52)));
    }

    private LinearLayout card(String heading, String value, String note) {
        LinearLayout c = column(); c.setGravity(Gravity.CENTER);
        c.setPadding(dp(10), dp(8), dp(10), dp(8));
        c.setBackground(shape(PANEL, Color.rgb(38,55,78), 18));
        TextView h = text(heading, 14, GOLD, true);
        TextView v = text(value, 23, Color.WHITE, true);
        TextView n = text(note, 11, MUTED, false);
        c.addView(h); c.addView(v); c.addView(n);
        return c;
    }

    private void showHome() {
        content.removeAllViews();
        LinearLayout row1 = row(); row1.setGravity(Gravity.CENTER);
        LinearLayout speed = card("السرعة الحالية", "—", "بانتظار إشارة GPS");
        speedValue = (TextView)speed.getChildAt(1); speedHint = (TextView)speed.getChildAt(2);
        LinearLayout weather = card("الطقس", "—", "يتطلب اتصال الإنترنت والموقع");
        LinearLayout prayer = card("الصلاة القادمة", "—", "سيتم جلب المواقيت حسب الموقع");
        addWeighted(row1, speed, 1); addWeighted(row1, weather, 1); addWeighted(row1, prayer, 1);
        content.addView(row1, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout row2 = row(); row2.setGravity(Gravity.CENTER);
        LinearLayout audio = card("الصوتيات", "♫", "مشغل ملفات الجهاز");
        LinearLayout apps = card("التطبيقات", "▦", "اختصارات التطبيقات المثبتة");
        LinearLayout settings = card("التخصيص", "⚙", "الألوان والخلفية والتحكم");
        addWeighted(row2, audio, 1); addWeighted(row2, apps, 1); addWeighted(row2, settings, 1);
        content.addView(row2, new LinearLayout.LayoutParams(-1, 0, 1));
        Button start = action("افتح لوحة القيادة", () -> { currentPage = "drive"; render(); });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(46)); bp.topMargin = dp(8);
        content.addView(start, bp);
    }

    private void addWeighted(LinearLayout parent, View child, int w) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, w);
        p.setMargins(dp(5), dp(5), dp(5), dp(5)); parent.addView(child, p);
    }

    private void showPage(String page) {
        content.removeAllViews();
        String heading, description;
        if ("drive".equals(page)) { heading="لوحة القيادة"; description="تعرض السرعة الحقيقية عند توفر GPS. لا يتم تخمين السرعة أو توليد بيانات وهمية."; }
        else if ("weather".equals(page)) { heading="الطقس"; description="سيتم ربط الطقس المباشر ومعلومات المطر والثلوج بعد تفعيل خدمة الموقع والإنترنت."; }
        else if ("prayer".equals(page)) { heading="مواقيت الصلاة"; description="سيتم حساب المواقيت وفق موقعك وطريقة الحساب التي تختارها."; }
        else if ("audio".equals(page)) { heading="الصوتيات"; description="المرحلة التالية: استعراض ملفات الصوت المحلية، قوائم التشغيل، واستكمال آخر موضع."; }
        else if ("apps".equals(page)) { heading="التطبيقات"; description="المرحلة التالية: عرض التطبيقات المثبتة واختيار اختصارات الشاشة الرئيسية."; }
        else { heading="الإعدادات"; description="تفضيلات العرض محفوظة على الجهاز. اختر مظهر الواجهة."; }
        TextView h = text(heading, 27, GOLD, true); h.setGravity(Gravity.CENTER);
        content.addView(h, new LinearLayout.LayoutParams(-1, dp(70)));
        TextView d = text(description, 17, Color.WHITE, false);
        d.setBackground(shape(PANEL, Color.rgb(38,55,78), 18));
        d.setPadding(dp(24), dp(22), dp(24), dp(22));
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(-1, 0, 1);
        dp.setMargins(dp(4), dp(8), dp(4), dp(8)); content.addView(d, dp);
        if ("settings".equals(page)) {
            Button toggle = action("تبديل لون الواجهة", () -> {
                boolean gold = prefs.getBoolean("gold_theme", true);
                prefs.edit().putBoolean("gold_theme", !gold).apply();
                d.setText(gold ? "تم حفظ تفضيل المظهر الداكن." : "تم حفظ تفضيل اللمسات الذهبية.");
            });
            content.addView(toggle, new LinearLayout.LayoutParams(-1, dp(50)));
        }
        Button back = action("العودة إلى الرئيسية", () -> { currentPage="home"; render(); });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(52)); p.topMargin = dp(8);
        content.addView(back, p);
    }

    private void startGps() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 71);
            return;
        }
        try {
            if (locationManager != null && locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 1, this);
                Location last = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
                if (last != null) onLocationChanged(last);
            } else if (speedHint != null) speedHint.setText("فعّل GPS للحصول على السرعة");
        } catch (SecurityException ignored) { }
    }

    @Override public void onLocationChanged(Location location) {
        if (speedValue != null) speedValue.setText(String.format(Locale.getDefault(), "%.0f", location.getSpeed() * 3.6f) + " km/h");
        if (speedHint != null) speedHint.setText("سرعة GPS فعلية");
    }
    @Override public void onStatusChanged(String provider, int status, Bundle extras) { }
    @Override public void onProviderEnabled(String provider) { }
    @Override public void onProviderDisabled(String provider) {
        if (speedHint != null) speedHint.setText("GPS غير مفعّل");
    }
    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == 71 && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) startGps();
        else if (speedHint != null) speedHint.setText("اسمح بالوصول إلى GPS لعرض السرعة");
    }
    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && !"home".equals(currentPage)) {
            currentPage="home"; render(); return true;
        }
        return super.onKeyDown(keyCode, event);
    }
    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (locationManager != null) locationManager.removeUpdates(this);
        super.onDestroy();
    }
}