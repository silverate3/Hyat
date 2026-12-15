package iq.hyat.calls;

import android.content.*;
import java.time.ZonedDateTime;

public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (Planner.TIMER_EVENT.equals(a)) {
            long end = Planner.timerEnd(c);
            if (end <= 0) return;
            if (end > System.currentTimeMillis() + 2000) { Planner.restoreTimer(c); return; }
            Planner.p(c).edit().remove("timerEnd").apply();
            PendingResult pending = goAsync();
            Forwarder.run(c, Planner.targetState(c), pending::finish);
            return;
        }
        if (!Planner.EVENT.equals(a) || !Planner.enabled(c)) return;
        Planner.schedule(c);
        if (Planner.timerActive(c)) return;
        PendingResult pending = goAsync();
        Forwarder.run(c, Planner.active(c, ZonedDateTime.now()), pending::finish);
    }
}
