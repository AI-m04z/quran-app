package com.aim04z.quran;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * The phone restarted, the clock changed, the app was updated, or the user granted exact alarms:
 * in every one of those cases the adhan alarms have to be set again, because the system drops
 * them.
 */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (intent == null) return;
        AdhanService.channels(ctx);
        AdhanSchedule.scheduleNext(ctx);
    }
}
