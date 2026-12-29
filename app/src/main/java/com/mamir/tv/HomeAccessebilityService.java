package com.mamir.tv;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;

public class HomeAccessibilityService extends AccessibilityService {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private long lastLaunch = 0;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null ||
            event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return;
        }

        CharSequence packageName = event.getPackageName();
        if (packageName == null) return;

        String pkg = packageName.toString();

        if (!pkg.equals("com.google.android.apps.tv.launcherx")
                && !pkg.equals("com.google.android.tvlauncher")) {
            return;
        }

        long now = android.os.SystemClock.elapsedRealtime();
        if (now - lastLaunch < 2000) return;
        lastLaunch = now;

        handler.post(() -> {
            Intent intent = new Intent(
                HomeAccessibilityService.this,
                MainActivity.class
            );
            intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                Intent.FLAG_ACTIVITY_CLEAR_TOP |
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            );
            try {
                startActivity(intent);
            } catch (Exception ignored) {
            }
        });
    }

    @Override
    public void onInterrupt() {
    }
}
