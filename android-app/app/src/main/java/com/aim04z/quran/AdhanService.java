package com.aim04z.quran;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.IBinder;

/**
 * Plays the adhan, in the alarm stream, from a notification the reader can stop. The alarm
 * receiver starts this; the notification stays up while the adhan runs and goes when it ends.
 */
public class AdhanService extends Service {

    public static final String CHANNEL_ADHAN = "adhan";
    public static final String CHANNEL_REMINDER = "adhan_reminder";
    /** Used when the system refuses a foreground service, so the adhan still sounds. */
    public static final String CHANNEL_FALLBACK = "adhan_alarm";
    public static final int NOTIFICATION_ID = 0x0AD4A;

    private static volatile boolean playing = false;
    private MediaPlayer player;
    /** True when the recording that is sounding is the iqama, not the adhan. */
    private boolean iqama = false;

    /** True while an adhan is sounding, so a screen can offer to stop it. */
    public static boolean playing() { return playing; }

    public static void channels(Context c) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel adhan = new NotificationChannel(CHANNEL_ADHAN, "الأذان",
                NotificationManager.IMPORTANCE_HIGH);
        // the sound is the service playing the recording, not the notification
        adhan.setSound(null, null);
        adhan.enableVibration(false);
        adhan.setDescription("تنبيه وقت الصلاة، والصوت بيشتغل من التطبيق");
        nm.createNotificationChannel(adhan);

        NotificationChannel reminder = new NotificationChannel(CHANNEL_REMINDER, "تنبيه قبل الأذان",
                NotificationManager.IMPORTANCE_DEFAULT);
        reminder.setDescription("تنبيه صامت قبل الأذان بدقايق");
        nm.createNotificationChannel(reminder);

        NotificationChannel fallback = new NotificationChannel(CHANNEL_FALLBACK, "الأذان (احتياطي)",
                NotificationManager.IMPORTANCE_HIGH);
        fallback.setDescription("بيشغل الأذان من الإشعار لو النظام رفض يشغل الخدمة في الخلفية");
        fallback.setSound(android.net.Uri.parse("android.resource://" + c.getPackageName() + "/"
                        + AdhanSounds.adhanRes(c)),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
        nm.createNotificationChannel(fallback);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        channels(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && AdhanSchedule.ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        int prayer = intent == null ? -1 : intent.getIntExtra("prayer", -1);
        iqama = intent != null && "iqama".equals(intent.getStringExtra("sound"));
        startForeground(NOTIFICATION_ID, notification(prayer));
        play();
        return START_NOT_STICKY;
    }

    private void play() {
        if (player != null) return;
        try {
            player = new MediaPlayer();
            int res = iqama ? AdhanSounds.iqamaRes(this) : AdhanSounds.adhanRes(this);
            AssetFileDescriptor afd = getResources().openRawResourceFd(res);
            player.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                player.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build());
            }
            player.setOnPreparedListener(mp -> {
                playing = true;
                mp.start();
            });
            player.setOnCompletionListener(mp -> stopSelf());
            player.setOnErrorListener((mp, what, extra) -> { stopSelf(); return true; });
            player.prepareAsync();
        } catch (Exception e) {
            stopSelf();
        }
    }

    private Notification notification(int prayer) {
        return AdhanNotification.build(this, prayer);
    }

    @Override
    public void onDestroy() {
        playing = false;
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) { }
            player.release();
            player = null;
        }
        stopForeground(true);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
