package com.foxfox.foxdash;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.view.accessibility.AccessibilityEvent;

public class TapAccessibilityService extends AccessibilityService {
    public static volatile TapAccessibilityService instance;
    @Override public void onServiceConnected() { super.onServiceConnected(); instance = this; }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }
    @Override public void onInterrupt() { }
    @Override public void onDestroy() { if (instance == this) instance = null; super.onDestroy(); }
    public boolean tapCenter() {
        if (getResources().getDisplayMetrics() == null) return false;
        float x = getResources().getDisplayMetrics().widthPixels / 2f;
        float y = getResources().getDisplayMetrics().heightPixels / 2f;
        return tapAt(x, y);
    }
    public boolean tapAt(float x, float y) {
        Path path = new Path(); path.moveTo(x, y);
        GestureDescription.StrokeDescription stroke = new GestureDescription.StrokeDescription(path, 0, 60);
        return dispatchGesture(new GestureDescription.Builder().addStroke(stroke).build(), null, null);
    }
}
