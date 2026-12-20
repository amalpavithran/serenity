package com.serenity.launcher;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.os.Handler;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.content.Intent;

public class FocusService extends AccessibilityService {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Rules rules;
    private String foreground = "";
    private String covered = "";
    private LinearLayout overlay;
    private final Runnable tick = new Runnable() {
        public void run() { check(); handler.postDelayed(this, 1000); }
    };
    @Override protected void onServiceConnected() {
        rules = new Rules(this);
        handler.removeCallbacks(tick);
        handler.post(tick);
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (rules == null || event.getPackageName() == null) return;
        String pkg = event.getPackageName().toString();
        if (pkg.equals("com.android.systemui") || pkg.equals("android")) return;
        foreground = pkg;
        check();
    }
    private void check() {
        if (rules == null || foreground.isEmpty() || !rules.blocked(foreground)) { clear(); return; }
        if (foreground.equals(getPackageName()) || foreground.equals("com.android.settings")) { clear(); return; }
        if (foreground.equals(covered)) return;
        clear();
        covered = foreground;
        overlay = new LinearLayout(this);
        overlay.setOrientation(LinearLayout.VERTICAL);
        overlay.setGravity(Gravity.CENTER);
        int padding = (int)(32 * getResources().getDisplayMetrics().density);
        overlay.setPadding(padding,padding,padding,padding);
        overlay.setBackgroundColor(Color.rgb(23,23,23));
        TextView title = new TextView(this);
        title.setText("Time to pause");
        title.setTextColor(Color.WHITE);
        title.setTextSize(34);
        overlay.addView(title);
        TextView details = new TextView(this);
        details.setText("This app is restricted by your schedule.");
        details.setTextColor(0xffbbbbbb);
        details.setTextSize(17);
        details.setPadding(0,padding/2,0,padding);
        details.setGravity(Gravity.CENTER);
        overlay.addView(details);
        Button home = new Button(this);
        home.setText("Return home");
        home.setOnClickListener(v -> {
            performGlobalAction(GLOBAL_ACTION_HOME);
            foreground = "";
            clear();
        });
        overlay.addView(home);
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
            -1,-1,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.OPAQUE);
        getSystemService(WindowManager.class).addView(overlay,params);
    }
    private void clear() {
        if (overlay != null) {
            getSystemService(WindowManager.class).removeView(overlay);
            overlay = null;
        }
        covered = "";
    }
    @Override public void onInterrupt() { clear(); }
    @Override public boolean onUnbind(Intent intent) { handler.removeCallbacks(tick); clear(); return super.onUnbind(intent); }
    @Override public void onDestroy() { handler.removeCallbacks(tick); clear(); super.onDestroy(); }
}
