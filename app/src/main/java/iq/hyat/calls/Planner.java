package iq.hyat.calls;

import android.app.*;
import android.content.*;
import android.os.Build;
import java.time.*;

final class Planner {
    static final String PREF = "hyat", EVENT = "iq.hyat.calls.TRANSITION", TIMER_EVENT = "iq.hyat.calls.TIMER";

    static SharedPreferences p(Context c) { return c.getSharedPreferences(PREF, 0); }
    static boolean enabled(Context c) { return p(c).getBoolean("enabled", false); }
    static boolean day(int mask, LocalDate d) { return (mask & (1 << (d.getDayOfWeek().getValue() - 1))) != 0; }
    static ZonedDateTime at(LocalDate d, int minutes, ZoneId zone) { return d.atTime(minutes / 60, minutes % 60).atZone(zone); }

    static boolean active(Context c, ZonedDateTime now) {
        int start = p(c).getInt("start", 1320), end = p(c).getInt("end", 480), mask = p(c).getInt("days", 127);
        if (start == end) return false;
        for (int i = -1; i <= 0; i++) {
            LocalDate d = now.toLocalDate().plusDays(i);
            if (!day(mask, d)) continue;
            ZonedDateTime a = at(d, start, now.getZone()), b = at(start > end ? d.plusDays(1) : d, end, now.getZone());
            if (!now.isBefore(a) && now.isBefore(b)) return true;
        }
        return false;
    }

    static long next(Context c) {
        ZonedDateTime now = ZonedDateTime.now(), best = null;
        int start = p(c).getInt("start", 1320), end = p(c).getInt("end", 480), mask = p(c).getInt("days", 127);
        if (start == end) return 0;
        for (int i = -1; i <= 7; i++) {
            LocalDate d = now.toLocalDate().plusDays(i);
            if (!day(mask, d)) continue;
            for (ZonedDateTime t : new ZonedDateTime[]{at(d, start, now.getZone()), at(start > end ? d.plusDays(1) : d, end, now.getZone())})
                if (t.isAfter(now) && (best == null || t.isBefore(best))) best = t;
        }
        return best == null ? 0 : best.toInstant().toEpochMilli();
    }

    static PendingIntent alarm(Context c) {
        return PendingIntent.getBroadcast(c, 10, new Intent(c, AlarmReceiver.class).setAction(EVENT), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static PendingIntent timerAlarm(Context c) {
        return PendingIntent.getBroadcast(c, 11, new Intent(c, AlarmReceiver.class).setAction(TIMER_EVENT), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static boolean exact(Context c) { return Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager.class).canScheduleExactAlarms(); }

    static void setAlarm(Context c, long t, PendingIntent pi) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        try { if (exact(c)) { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi); return; } } catch (SecurityException ignored) { }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
    }

    static void schedule(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = alarm(c);
        am.cancel(pi);
        if (!enabled(c)) return;
        long t = next(c);
        if (t == 0) return;
        setAlarm(c, t, pi);
    }

    // ---- المؤقت السريع ----
    static long timerEnd(Context c) { return p(c).getLong("timerEnd", 0); }
    static boolean timerActive(Context c) { long t = timerEnd(c); return t > 0 && t > System.currentTimeMillis(); }

    static void startTimer(Context c, int minutes) {
        long t = System.currentTimeMillis() + minutes * 60000L;
        p(c).edit().putLong("timerEnd", t).apply();
        setAlarm(c, t, timerAlarm(c));
    }

    static void clearTimer(Context c) {
        c.getSystemService(AlarmManager.class).cancel(timerAlarm(c));
        p(c).edit().remove("timerEnd").apply();
    }

    static void restoreTimer(Context c) {
        long t = timerEnd(c);
        if (t <= 0) return;
        setAlarm(c, Math.max(t, System.currentTimeMillis() + 1500), timerAlarm(c));
    }

    /** الحالة المطلوبة الآن بحسب الجدولة فقط (بدون المؤقت). */
    static boolean targetState(Context c) { return enabled(c) && active(c, ZonedDateTime.now()); }
}
