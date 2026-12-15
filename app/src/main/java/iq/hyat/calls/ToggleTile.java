package iq.hyat.calls;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public class ToggleTile extends TileService {
    @Override public void onStartListening() { refreshTile(); }

    void refreshTile() {
        Tile t = getQsTile();
        if (t == null) return;
        int s = Planner.p(this).getInt("state", -1);
        t.setState(s == 1 ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.setLabel("تحويل المكالمات");
        t.updateTile();
    }

    @Override public void onClick() {
        boolean on = Planner.p(this).getInt("state", -1) != 1;
        Forwarder.run(getApplicationContext(), on, this::refreshTile);
    }
}
