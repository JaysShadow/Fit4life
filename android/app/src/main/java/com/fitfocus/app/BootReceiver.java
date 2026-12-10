package com.fitfocus.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (!Alerts.prefs(c).getString("code", "").isEmpty()) Alerts.schedule(c);
    }
}
