package iq.hyat.calls;
import android.content.*;
import java.time.ZonedDateTime;
public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        if(!Planner.EVENT.equals(i.getAction())||!Planner.enabled(c))return;
        Planner.schedule(c); PendingResult pending=goAsync();
        Forwarder.run(c,Planner.active(c,ZonedDateTime.now()),pending::finish);
    }
}
