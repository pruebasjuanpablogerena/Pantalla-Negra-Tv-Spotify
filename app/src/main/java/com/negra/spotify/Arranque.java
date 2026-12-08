package com.negra.spotify;
import android.content.*;
public class Arranque extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (c.getSharedPreferences("cfg", 0).getBoolean("on", true))
            c.startForegroundService(new Intent(c, Vigia.class));
    }
}
