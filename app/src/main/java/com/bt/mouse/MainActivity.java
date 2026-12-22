package com.bt.mouse;
import android.app.Activity;
import android.bluetooth.*;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
public class MainActivity extends Activity {
    static final UUID ID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    BluetoothAdapter bt; PrintWriter out; TextView status;
    Handler ui = new Handler(Looper.getMainLooper());
    boolean dragOn = false;
    void say(String s) { ui.post(() -> status.setText(s)); }
    synchronized void send(String s) { if (out != null) { out.println(s); out.flush(); } }
    Button btn(LinearLayout l, String t, View.OnClickListener c) {
        Button b = new Button(this); b.setText(t); b.setOnClickListener(c); l.addView(b); return b;
    }
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        bt = BluetoothAdapter.getDefaultAdapter();
        if (bt != null && !bt.isEnabled()) startActivity(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE));
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL); l.setPadding(30, 30, 30, 30);
        status = new TextView(this); status.setTextSize(18);
        status.setText("اختر دور هذا الجهاز"); l.addView(status);
        btn(l, "هذا الجهاز مستقبِل (الجديد)", v -> receiver(l));
        btn(l, "هذا الجهاز مرسِل (القديم / لوحة لمس)", v -> sender(l));
        setContentView(l);
    }
    void receiver(LinearLayout l) {
        l.removeAllViews(); l.addView(status);
        btn(l, "1) تفعيل خدمة إمكانية الوصول BT Mouse", v ->
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        btn(l, "2) السماح بالظهور فوق التطبيقات", v -> {
            if (Build.VERSION.SDK_INT >= 23)
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
        });
        btn(l, "3) جعل الجهاز مرئياً للبلوتوث", v -> {
            Intent i = new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE);
            i.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300);
            startActivity(i);
        });
        say("فعّل الخطوات، ثم انتظر اتصال المرسِل...");
        new Thread(() -> {
            try {
                BluetoothServerSocket ss = bt.listenUsingRfcommWithServiceRecord("btmouse", ID);
                while (true) {
                    BluetoothSocket s = ss.accept();
                    say("متصل: " + s.getRemoteDevice().getName());
                    BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream()));
                    String line;
                    while ((line = r.readLine()) != null) {
                        final String f = line;
                        ui.post(() -> { if (MouseService.instance != null) MouseService.instance.handle(f); });
                    }
                    say("انقطع الاتصال، بانتظار اتصال جديد...");
                }
            } catch (Exception e) { say("خطأ: " + e.getMessage()); }
        }).start();
    }
    void sender(LinearLayout l) {
        l.removeAllViews(); l.addView(status);
        say("اختر جهاز المستقبِل (لازم يكون مقترناً من إعدادات البلوتوث أولاً):");
        if (bt == null) { say("لا يوجد بلوتوث"); return; }
        for (BluetoothDevice d : bt.getBondedDevices()) {
            btn(l, d.getName() + "  " + d.getAddress(), v -> connect(l, d));
        }
    }
    void connect(LinearLayout l, BluetoothDevice d) {
        say("جاري الاتصال بـ " + d.getName() + "...");
        new Thread(() -> {
            try {
                BluetoothSocket s = d.createRfcommSocketToServiceRecord(ID);
                bt.cancelDiscovery(); s.connect();
                out = new PrintWriter(s.getOutputStream());
                ui.post(() -> touchpad(l));
            } catch (Exception e) { say("فشل الاتصال: " + e.getMessage()); }
        }).start();
    }
    void touchpad(LinearLayout l) {
        l.removeAllViews(); l.addView(status);
        say("متصل. حرّك إصبعك بالمساحة الرمادية، وانقر للنقر.");
        View pad = new View(this);
        pad.setBackgroundColor(Color.LTGRAY);
        pad.setLayoutParams(new LinearLayout.LayoutParams(-1, 900));
        final float[] last = new float[3];
        pad.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                last[0] = e.getX(); last[1] = e.getY(); last[2] = System.currentTimeMillis();
            } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                int dx = (int) ((e.getX() - last[0]) * 2);
                int dy = (int) ((e.getY() - last[1]) * 2);
                if (dx != 0 || dy != 0) send("M " + dx + " " + dy);
                last[0] = e.getX(); last[1] = e.getY();
            } else if (e.getAction() == MotionEvent.ACTION_UP) {
                if (System.currentTimeMillis() - last[2] < 250) send("T");
            }
            return true;
        });
        l.addView(pad);
        LinearLayout row = new LinearLayout(this);
        btn(row, "نقرة", v -> send("T"));
        btn(row, "سحب", v -> { dragOn = !dragOn; send(dragOn ? "D" : "U");
            say(dragOn ? "السحب شغّال، حرّك المؤشر ثم اضغط سحب للإفلات" : "تم الإفلات"); });
        btn(row, "تمرير ↑", v -> send("S -500"));
        btn(row, "تمرير ↓", v -> send("S 500"));
        l.addView(row);
        LinearLayout row2 = new LinearLayout(this);
        btn(row2, "رجوع", v -> send("B"));
        btn(row2, "الرئيسية", v -> send("H"));
        l.addView(row2);
    }
}
