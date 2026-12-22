package com.bt.mouse;
import android.accessibilityservice.*;
import android.graphics.*;
import android.os.Build;
import android.view.*;
import android.widget.TextView;
public class MouseService extends AccessibilityService {
    public static MouseService instance;
    WindowManager wm; TextView cursor;
    WindowManager.LayoutParams lp;
    int x = 400, y = 800, dragX, dragY;
    boolean dragging = false;
    GestureDescription.StrokeDescription stroke;
    public void onServiceConnected() {
        instance = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        cursor = new TextView(this);
        cursor.setText("↖"); cursor.setTextSize(36);
        cursor.setTextColor(Color.RED);
        int type = Build.VERSION.SDK_INT >= 26 ?
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY :
            WindowManager.LayoutParams.TYPE_PHONE;
        lp = new WindowManager.LayoutParams(90, 90, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.x = x; lp.y = y;
        try { wm.addView(cursor, lp); } catch (Exception e) {}
    }
    void moveCursor() { lp.x = x; lp.y = y;
        try { wm.updateViewLayout(cursor, lp); } catch (Exception e) {} }
    void tap() {
        Path p = new Path(); p.moveTo(x, y);
        dispatchGesture(new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(p, 0, 60)).build(), null, null);
    }
    void scroll(int dy) {
        Path p = new Path(); p.moveTo(x, y); p.lineTo(x, y + dy);
        dispatchGesture(new GestureDescription.Builder()
            .addStroke(new GestureDescription.StrokeDescription(p, 0, 200)).build(), null, null);
    }
    public void handle(String s) {
        try {
            String[] a = s.trim().split(" ");
            if (a[0].equals("M")) {
                x += Integer.parseInt(a[1]); y += Integer.parseInt(a[2]);
                if (x < 0) x = 0; if (y < 0) y = 0;
                moveCursor();
                if (dragging && stroke != null) {
                    Path p = new Path(); p.moveTo(dragX, dragY); p.lineTo(x, y);
                    stroke = stroke.continueStroke(p, 0, 60, true);
                    dispatchGesture(new GestureDescription.Builder().addStroke(stroke).build(), null, null);
                    dragX = x; dragY = y;
                }
            } else if (a[0].equals("T")) tap();
            else if (a[0].equals("S")) scroll(Integer.parseInt(a[1]));
            else if (a[0].equals("B")) performGlobalAction(GLOBAL_ACTION_BACK);
            else if (a[0].equals("H")) performGlobalAction(GLOBAL_ACTION_HOME);
            else if (a[0].equals("D")) {
                dragging = true; dragX = x; dragY = y;
                Path p = new Path(); p.moveTo(x, y); p.lineTo(x + 1, y + 1);
                stroke = new GestureDescription.StrokeDescription(p, 0, 500, true);
                dispatchGesture(new GestureDescription.Builder().addStroke(stroke).build(), null, null);
            } else if (a[0].equals("U")) {
                dragging = false;
                if (stroke != null) {
                    Path p = new Path(); p.moveTo(dragX, dragY); p.lineTo(x, y);
                    stroke = stroke.continueStroke(p, 0, 60, false);
                    dispatchGesture(new GestureDescription.Builder().addStroke(stroke).build(), null, null);
                    stroke = null;
                }
            }
        } catch (Exception e) {}
    }
    public void onAccessibilityEvent(android.view.accessibility.AccessibilityEvent e) {}
    public void onInterrupt() {}
}
