package com.basilauto.smartdrive;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ApplicationInfo;
import android.media.MediaPlayer;
import android.net.Uri;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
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
import android.widget.ScrollView;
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
    private MediaPlayer mediaPlayer;
    private TextView audioStatus;
    private View speedGaugeView;
    private static final int PICK_AUDIO = 82;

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
        String[][] navItems = {{"الرئيسية","home"},{"القيادة","drive"},{"الطقس","weather"},{"الصلاة","prayer"},{"الصوتيات","audio"},{"التطبيقات","apps"},{"الإعدادات","settings"}};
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
        c.setBackground(shape(PANEL, Color.rgb(52,76,105), 20));
        TextView icon = text(value, 31, GOLD, true);
        icon.setBackground(shape(Color.rgb(25,43,66), Color.rgb(68,94,126), 50));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(62), dp(62));
        ip.bottomMargin = dp(7); c.addView(icon, ip);
        TextView h = text(heading, 15, Color.WHITE, true);
        TextView n = text(note, 11, MUTED, false);
        c.addView(h); c.addView(n);
        return c;
    }

    private class SpeedGauge extends View {
        private final Paint paint = new Paint(3);
        SpeedGauge(Context context) { super(context); setLayerType(View.LAYER_TYPE_SOFTWARE, null); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cx=getWidth()/2f, cy=getHeight()/2f, radius=Math.min(getWidth(),getHeight())*.36f;
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(dp(13)); paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(Color.rgb(40,58,80));
            RectF arc=new RectF(cx-radius,cy-radius,cx+radius,cy+radius);
            canvas.drawArc(arc,135,270,false,paint);
            paint.setColor(GOLD); canvas.drawArc(arc,135,195,false,paint);
            paint.setStyle(Paint.Style.FILL); paint.setColor(Color.WHITE); paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD));
            paint.setTextSize(dp(31)); canvas.drawText(speedValue==null?"—":speedValue.getText().toString().replace(" km/h",""),cx,cy+dp(3),paint);
            paint.setColor(MUTED); paint.setTextSize(dp(12)); canvas.drawText("KM/H",cx,cy+dp(26),paint);
            paint.setColor(GOLD); paint.setTextSize(dp(12)); canvas.drawText("GPS SPEED",cx,cy+radius+dp(22),paint);
        }
    }

    private void showHome() {
        content.removeAllViews();
        LinearLayout row1 = row(); row1.setGravity(Gravity.CENTER);
        LinearLayout speed = column(); speed.setGravity(Gravity.CENTER);
        speed.setBackground(shape(PANEL, Color.rgb(52,76,105), 22));
        TextView speedTitle = text("عداد السرعة", 15, GOLD, true);
        speed.addView(speedTitle, new LinearLayout.LayoutParams(-1, dp(30)));
        speedValue = text("—", 1, Color.WHITE, true);
        speedHint = text("بانتظار إشارة GPS", 11, MUTED, false);
        SpeedGauge gauge = new SpeedGauge(this);
        speedGaugeView = gauge;
        speed.addView(gauge, new LinearLayout.LayoutParams(-1, 0, 1));
        speed.addView(speedHint, new LinearLayout.LayoutParams(-1, dp(24)));
        LinearLayout weather = card("الطقس", "☀", "المعلومات المباشرة");
        LinearLayout prayer = card("الصلاة القادمة", "☾", "المواقيت حسب الموقع");
        addWeighted(row1, speed, 2); addWeighted(row1, weather, 1); addWeighted(row1, prayer, 1);
        content.addView(row1, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout row2 = row(); row2.setGravity(Gravity.CENTER);
        LinearLayout audio = card("الصوتيات", "♫", "مشغل ملفات الجهاز");
        LinearLayout apps = card("التطبيقات", "▦", "التطبيقات المثبتة");
        LinearLayout settings = card("الإعدادات", "⚙", "المظهر والتحكم");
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
        else if ("audio".equals(page)) { showAudioPage(); return; }
        else if ("apps".equals(page)) { showAppsPage(); return; }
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

    private void showAudioPage() {
        content.removeAllViews();
        TextView h = text("مشغل الصوتيات", 27, GOLD, true);
        content.addView(h, new LinearLayout.LayoutParams(-1, dp(64)));
        audioStatus = text("اختر ملفاً صوتياً من ذاكرة الجهاز", 18, Color.WHITE, false);
        audioStatus.setBackground(shape(PANEL, Color.rgb(38,55,78), 18));
        content.addView(audioStatus, new LinearLayout.LayoutParams(-1, 0, 1));
        Button choose = action("اختيار ملف صوتي", () -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("audio/*");
            startActivityForResult(i, PICK_AUDIO);
        });
        content.addView(choose, new LinearLayout.LayoutParams(-1, dp(52)));
        Button play = action("تشغيل / إيقاف مؤقت", () -> {
            if (mediaPlayer == null) { audioStatus.setText("اختر ملفاً صوتياً أولاً"); return; }
            if (mediaPlayer.isPlaying()) { mediaPlayer.pause(); audioStatus.setText("متوقف مؤقتاً"); }
            else { mediaPlayer.start(); audioStatus.setText("يعمل الآن"); }
        });
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, dp(52)); pp.topMargin = dp(8);
        content.addView(play, pp);
        Button stop = action("إيقاف الصوت", () -> {
            if (mediaPlayer != null) { mediaPlayer.stop(); mediaPlayer.release(); mediaPlayer = null; }
            audioStatus.setText("تم إيقاف الصوت");
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, dp(52)); sp.topMargin = dp(8);
        content.addView(stop, sp);
        addBackButton();
    }

    private void showAppsPage() {
        content.removeAllViews();
        TextView h = text("التطبيقات المثبتة", 25, GOLD, true);
        content.addView(h, new LinearLayout.LayoutParams(-1, dp(58)));
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = column();
        java.util.List<ApplicationInfo> apps = getPackageManager().getInstalledApplications(0);
        java.util.Collections.sort(apps, (a,b) -> getPackageManager().getApplicationLabel(a).toString()
                .compareToIgnoreCase(getPackageManager().getApplicationLabel(b).toString()));
        int shown = 0;
        for (ApplicationInfo app : apps) {
            if (getPackageManager().getLaunchIntentForPackage(app.packageName) == null) continue;
            if ((app.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
            String name = getPackageManager().getApplicationLabel(app).toString();
            Button launch = action("فتح  " + name, () -> {
                Intent launchIntent = getPackageManager().getLaunchIntentForPackage(app.packageName);
                if (launchIntent != null) startActivity(launchIntent);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(48));
            lp.setMargins(dp(4), dp(3), dp(4), dp(3)); list.addView(launch, lp);
            shown++;
        }
        if (shown == 0) list.addView(text("لا توجد تطبيقات قابلة للتشغيل", 17, MUTED, false));
        scroll.addView(list);
        content.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        addBackButton();
    }

    private void addBackButton() {
        Button back = action("العودة إلى الرئيسية", () -> { currentPage="home"; render(); });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(50));
        p.topMargin = dp(7); content.addView(back, p);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_AUDIO && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                if (mediaPlayer != null) { mediaPlayer.release(); mediaPlayer = null; }
                mediaPlayer = new MediaPlayer();
                mediaPlayer.setDataSource(this, uri);
                mediaPlayer.setOnPreparedListener(mp -> {
                    mp.start();
                    if (audioStatus != null) audioStatus.setText("يعمل الآن: " + uri.getLastPathSegment());
                });
                mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                    if (audioStatus != null) audioStatus.setText("تعذر تشغيل هذا الملف الصوتي");
                    return true;
                });
                mediaPlayer.prepareAsync();
                if (audioStatus != null) audioStatus.setText("جارٍ تجهيز الملف الصوتي...");
            } catch (Exception e) {
                if (audioStatus != null) audioStatus.setText("تعذر فتح الملف الصوتي");
            }
        }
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
        if (speedValue != null) speedValue.setText(String.format(Locale.getDefault(), "%.0f", location.getSpeed() * 3.6f));
        if (speedHint != null) speedHint.setText("سرعة GPS فعلية");
        if (speedGaugeView != null) speedGaugeView.invalidate();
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
        if (mediaPlayer != null) { mediaPlayer.release(); mediaPlayer = null; }
        super.onDestroy();
    }
}