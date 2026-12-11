package com.aim04z.quran;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.widget.RemoteViews;

/** The adhan notification: what it says, and the button that stops the sound. */
public class AdhanNotification {

    public static String title(int prayer) {
        return prayer >= 0 ? "حان وقت صلاة " + AdhanTimes.NAMES_AR[prayer] : "الأذان";
    }

    public static final String BODY = "الأذان شغال · اضغط على إيقاف لو عايز تسكته";

    public static RemoteViews view(Context c, int prayer) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.notification_adhan);
        rv.setTextViewText(R.id.adhan_title, title(prayer));
        rv.setTextViewText(R.id.adhan_body, BODY);
        rv.setTextViewText(R.id.adhan_stop, "إيقاف الأذان");
        rv.setOnClickPendingIntent(R.id.adhan_stop, stopIntent(c));
        return rv;
    }

    public static PendingIntent stopIntent(Context c) {
        Intent stop = new Intent(c, AdhanService.class).setAction(AdhanSchedule.ACTION_STOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getService(c, 1, stop, flags);
    }

    public static Notification build(Context c, int prayer) {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent open = PendingIntent.getActivity(c, 2, new Intent(c, MainActivity.class), flags);

        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(c, AdhanService.CHANNEL_ADHAN)
                : new Notification.Builder(c);
        b.setContentTitle(title(prayer))
                .setContentText(BODY)
                .setSmallIcon(R.drawable.ic_adhan)
                .setContentIntent(open)
                .setOngoing(true)
                .setAutoCancel(false)
                .setCustomContentView(view(c, prayer))
                .addAction(new Notification.Action.Builder(
                        android.graphics.drawable.Icon.createWithResource(c, R.drawable.ic_adhan),
                        "إيقاف الأذان", stopIntent(c)).build());
        return b.build();
    }
}
