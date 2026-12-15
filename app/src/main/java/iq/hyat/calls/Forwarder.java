package iq.hyat.calls;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.telephony.*;
import java.util.concurrent.atomic.AtomicBoolean;

final class Forwarder {
    static final String CHANNEL = "hyat_events";
    /** kind: 0 = وصل رد من الشبكة، 1 = يلزم تنفيذ يدوي، 2 = خطأ */
    interface Fin { void done(String message, int kind); }

    static String code(Context c, boolean on) { return on ? "*21*" + Planner.p(c).getString("number", "") + "#" : "##21#"; }
    static boolean valid(String n) { return n.matches("\\+?[0-9]{7,15}"); }

    static void channel(Context c) {
        c.getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL, "حالة تحويل المكالمات", NotificationManager.IMPORTANCE_HIGH));
    }

    static void addLog(Context c, boolean on, String s, int kind) {
        SharedPreferences p = Planner.p(c);
        String old = p.getString("log", "");
        String line = System.currentTimeMillis() + "|" + (on ? "1" : "0") + "|" + kind + "|" + s.replace('\n', ' ').replace('|', '/');
        String[] parts = old.isEmpty() ? new String[0] : old.split("\n");
        StringBuilder b = new StringBuilder(line);
        for (int i = 0; i < parts.length && i < 39; i++) b.append('\n').append(parts[i]);
        p.edit().putString("log", b.toString()).apply();
    }

    static void report(Context c, boolean on, String s, int kind) {
        String title = on ? "تفعيل تحويل المكالمات" : "إلغاء تحويل المكالمات";
        SharedPreferences.Editor e = Planner.p(c).edit().putString("last", title + "\n" + s).putLong("lastTime", System.currentTimeMillis());
        if (kind == 0) e.putInt("state", on ? 1 : 0);
        e.apply();
        addLog(c, on, s, kind);
        channel(c);
        Intent i = new Intent(c, MainActivity.class).putExtra("manual", kind == 1).putExtra("on", on);
        PendingIntent pi = PendingIntent.getActivity(c, 21, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;
        c.getSystemService(NotificationManager.class).notify(30, new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_tile).setContentTitle(title).setContentText(s).setStyle(new Notification.BigTextStyle().bigText(s)).setAutoCancel(true).setContentIntent(pi).build());
    }

    static void run(Context original, boolean on, Runnable done) {
        Context c = original.getApplicationContext();
        Handler h = new Handler(Looper.getMainLooper());
        AtomicBoolean ended = new AtomicBoolean(false);
        Fin finish = (s, kind) -> { if (ended.compareAndSet(false, true)) { try { report(c, on, s, kind); } finally { done.run(); } } };
        if (on && !valid(Planner.p(c).getString("number", ""))) { finish.done("رقم التحويل غير صالح", 2); return; }
        if (c.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED || c.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            finish.done("صلاحيات الهاتف غير متاحة. افتح التطبيق للتنفيذ اليدوي.", 1); return;
        }
        int id = Planner.p(c).getInt("sim", -1);
        try {
            SubscriptionInfo info = c.getSystemService(SubscriptionManager.class).getActiveSubscriptionInfo(id);
            if (info == null) { finish.done("الشريحة المختارة غير متاحة. تحقق من الإعدادات.", 1); return; }
            TelephonyManager tm = c.getSystemService(TelephonyManager.class).createForSubscriptionId(id);
            h.postDelayed(() -> finish.done("لم يصل رد مؤكد من الشبكة. تحقق يدوياً.", 1), 8000);
            tm.sendUssdRequest(code(c, on), new TelephonyManager.UssdResponseCallback() {
                @Override public void onReceiveUssdResponse(TelephonyManager t, String request, CharSequence response) { finish.done("رد الشبكة (تحقق من مضمونه): " + response, 0); }
                @Override public void onReceiveUssdResponseFailed(TelephonyManager t, String request, int error) { finish.done("تعذر التنفيذ التلقائي (" + error + "). اضغط للتنفيذ اليدوي.", 1); }
            }, h);
        } catch (RuntimeException e) {
            finish.done("منع النظام الطلب أو تعذرت الشبكة. اضغط للتنفيذ اليدوي.", 1);
        }
    }
}
