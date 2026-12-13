package com.basilauto.floatingplayer;

import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class FloatingPlayerService extends Service {
    private WindowManager windowManager;
    private View floatingWindow;
    private WebView webView;
    private WindowManager.LayoutParams params;

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (floatingWindow != null) return START_NOT_STICKY;
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(Color.BLACK);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(0xFF202A33);

        TextView move = new TextView(this);
        move.setText("  YouTube  •  اسحب لتحريك النافذة");
        move.setTextColor(Color.WHITE);
        move.setTextSize(14);
        move.setPadding(10, 0, 8, 0);
        top.addView(move, new LinearLayout.LayoutParams(0, dp(42), 1));

        Button close = new Button(this);
        close.setText("×");
        close.setTextSize(20);
        top.addView(close, new LinearLayout.LayoutParams(dp(54), dp(42)));
        container.addView(top, new LinearLayout.LayoutParams(-1, dp(42)));

        webView = new WebView(this);
        webView.setBackgroundColor(Color.BLACK);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient());
        webView.loadUrl("https://m.youtube.com/");
        container.addView(webView, new LinearLayout.LayoutParams(-1, 0, 1));

        int windowType = Build.VERSION.SDK_INT >= 26
            ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            : WindowManager.LayoutParams.TYPE_PHONE;
        params = new WindowManager.LayoutParams(
            dp(470), dp(285), windowType,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.x = dp(20);
        params.y = dp(20);

        move.setOnTouchListener(new View.OnTouchListener() {
            private int startX, startY;
            private float downX, downY;
            @Override public boolean onTouch(View view, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    startX = params.x;
                    startY = params.y;
                    downX = event.getRawX();
                    downY = event.getRawY();
                    return true;
                }
                if (event.getAction() == MotionEvent.ACTION_MOVE) {
                    params.x = startX + (int)(event.getRawX() - downX);
                    params.y = startY + (int)(event.getRawY() - downY);
                    try { windowManager.updateViewLayout(floatingWindow, params); }
                    catch (Exception ignored) {}
                    return true;
                }
                return true;
            }
        });

        close.setOnClickListener(v -> stopPlayer());
        floatingWindow = container;
        windowManager.addView(floatingWindow, params);
        return START_NOT_STICKY;
    }

    private int dp(int value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void stopPlayer() {
        if (webView != null) {
            webView.stopLoading();
            webView.loadUrl("about:blank");
            webView.destroy();
            webView = null;
        }
        if (floatingWindow != null && windowManager != null) {
            try { windowManager.removeView(floatingWindow); } catch (Exception ignored) {}
            floatingWindow = null;
        }
        stopSelf();
    }

    @Override public void onDestroy() {
        stopPlayer();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}