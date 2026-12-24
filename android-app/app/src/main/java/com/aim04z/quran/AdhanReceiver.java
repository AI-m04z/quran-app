package com.aim04z.quran;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * The alarm going off. It either starts the adhan, or posts the silent reminder before it, then
 * sets the alarm for the next prayer. It runs whether the app is open or not.
 */
public class AdhanReceiver extends BroadcastReceiver {

    public static final int REMINDER_ID = 0x0AD4B;

    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (intent == null) return;
        int prayer = intent.getIntExtra("prayer", -1);
        String action = intent.getAction();
        AdhanService.channels(ctx);

        if (prayer >= 0 && AdhanPrefs.sounds(ctx, prayer)) {
            if (AdhanSchedule.ACTION_REMINDER.equals(action)) {
                remind(ctx, prayer);
            } else {
                boolean iqama = AdhanSchedule.ACTION_IQAMA.equals(action);
                Intent play = new Intent(ctx, AdhanService.class)
                        .setAction(AdhanSchedule.ACTION_ADHAN)
                        .putExtra("prayer", prayer)
                        .putExtra("sound", iqama ? "iqama" : "adhan");
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        ctx.startForegroundService(play);
                    } else {
                        ctx.startService(play);
                    }
                } catch (Exception e) {
                    // Android 12 and later refuse a foreground service started from the background
                    // unless the alarm was exact. The adhan still sounds, from the notification.
                    postFallback(ctx, prayer);
                }
                // the iqama is the same prayer's second alarm; the next prayer's alarm is already set
            }
        }
        // whatever happened, the next prayer needs its alarm
        AdhanSchedule.scheduleNext(ctx);
    }

    /** The adhan as a notification with the recording as its sound, when the service is refused. */
    private void postFallback(Context ctx, int prayer) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent open = PendingIntent.getActivity(ctx, 4, new Intent(ctx, MainActivity.class), flags);
        String name = prayer >= 0 && prayer < AdhanTimes.NAMES_AR.length ? AdhanTimes.NAMES_AR[prayer] : "";
        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(ctx, AdhanService.CHANNEL_FALLBACK)
                : new Notification.Builder(ctx);
        b.setContentTitle("حان الآن وقت أذان " + name)
                .setContentText("الله أكبر")
                .setSmallIcon(R.drawable.ic_adhan)
                .setContentIntent(open)
                .setAutoCancel(true);
        nm.notify(0x0AD4C + Math.max(0, prayer), b.build());
    }

    private void remind(Context ctx, int prayer) {
        int mins = AdhanPrefs.reminder(ctx);
        if (mins <= 0) return;
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent open = PendingIntent.getActivity(ctx, 3, new Intent(ctx, MainActivity.class), flags);

        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(ctx, AdhanService.CHANNEL_REMINDER)
                : new Notification.Builder(ctx);
        b.setContentTitle("فاضل " + MainActivity.arabicNumber(mins) + " دقيقة على " + AdhanTimes.NAMES_AR[prayer])
                .setContentText("استعد للصلاة")
                .setSmallIcon(R.drawable.ic_adhan)
                .setContentIntent(open)
                .setAutoCancel(true);
        nm.notify(REMINDER_ID + prayer, b.build());
    }
}
