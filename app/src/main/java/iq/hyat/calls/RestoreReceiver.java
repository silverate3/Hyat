package iq.hyat.calls;

import android.content.*;
import java.time.ZonedDateTime;

public class RestoreReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        Planner.schedule(c);
        Planner.restoreTimer(c);
        if (Planner.timerEnd(c) > 0) return;
        if (!Planner.enabled(c)) return;
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) || Intent.ACTION_TIME_CHANGED.equals(i.getAction()) || Intent.ACTION_TIMEZONE_CHANGED.equals(i.getAction())) {
            PendingResult pending = goAsync();
            Forwarder.run(c, Planner.active(c, ZonedDateTime.now()), pending::finish);
        }
    }
}
