package com.aim04z.quran;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/**
 * One ayah of recitation, with the controls a reader expects: play, pause, resume, stop. It takes
 * audio focus so it does not fight whatever else is playing, and it keeps a copy of every ayah it
 * has played on the device, so playing it again needs no network.
 */
public class Recitation {

    /** Where the next or previous ayah is, asked of the reader's own mushaf order. */
    public interface Queue {
        /** step +1 for the next ayah, -1 for the previous; null at the ends. */
        int[] next(int surah, int ayah, int step);
    }

    public interface Listener {
        /** loading, playing, paused, ended, error, stopped */
        void onState(String state);
    }

    private final Context ctx;
    private final AudioManager audio;
    private MediaPlayer player;
    private Object focus;             // AudioFocusRequest on 26+, ignored below
    private boolean playing, paused, loading;
    private int surah, ayah;
    private String url;
    private Listener listener;
    private Queue queue;
    private boolean continuous;

    public Recitation(Context c) {
        ctx = c;
        audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
    }

    /** The reciter the reader picked, kept in the same settings file as everything else. */
    private String reciter() {
        return ctx.getSharedPreferences("quran", Context.MODE_PRIVATE)
                .getString("reciter", "Alafasy_128kbps");
    }

    public void setListener(Listener l) { listener = l; }

    public void setQueue(Queue q) { queue = q; }

    /** True when finishing an ayah carries on to the next one. */
    public void setContinuous(boolean on) { continuous = on; }

    public boolean isContinuous() { return continuous; }

    /** Moves to the neighbouring ayah, if there is one. */
    public void step(int dir) {
        if (queue == null) return;
        int[] n = queue.next(surah, ayah, dir);
        if (n != null) play(n[0], n[1]);
    }

    /** Which copy the last play used: "cache", "bundle" or "network". For the tests, and for logs. */
    private String sourceKind = "";

    public String sourceKind() { return sourceKind; }

    /** The ayahs the app carries inside itself, so they play with no network at all. */
    public static String bundledAsset(int surah, int ayah, String reciter) {
        return String.format(Locale.US, "recitation/%s/%03d%03d.mp3", reciter, surah, ayah);
    }

    /** True when this ayah ships with the app. */
    public static boolean isBundled(Context c, int surah, int ayah, String reciter) {
        try (java.io.InputStream in = c.getAssets().open(bundledAsset(surah, ayah, reciter))) {
            return in.read() >= 0;
        } catch (Exception e) {
            return false;
        }
    }

    /** Copies a bundled ayah into the cache once, so it plays like any other ayah afterwards. */
    private boolean copyFromAssets(int surah, int ayah, File to) {
        String asset = bundledAsset(surah, ayah, reciter());
        File part = new File(to.getPath() + ".part");
        try (InputStream in = ctx.getAssets().open(asset);
             FileOutputStream out = new FileOutputStream(part)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            if (part.length() > 1024 && part.renameTo(to)) return true;
        } catch (Exception ignored) { }
        if (part.isFile()) part.delete();
        return false;
    }

    /** Where the copy of one ayah lives once it has been played. */
    public static File cacheFile(Context c, int surah, int ayah) {
        return cacheFile(c, surah, ayah, "Alafasy_128kbps");
    }

    /** One file per reciter and ayah: the same ayah from two reciters is two recordings. */
    public static File cacheFile(Context c, int surah, int ayah, String reciter) {
        File dir = new File(c.getCacheDir(), "recitation");
        if (!dir.isDirectory()) dir.mkdirs();
        return new File(dir, String.format(Locale.US, "%s-%03d%03d.mp3", reciter, surah, ayah));
    }

    public boolean isActive() { return player != null; }
    public boolean isPlaying() { return playing; }
    public boolean isPaused() { return paused; }
    public boolean isLoading() { return loading; }
    public int surah() { return surah; }
    public int ayah() { return ayah; }
    public String url() { return url; }

    /** Plays one ayah, replacing whatever was playing. */
    public void play(int surah, int ayah) {
        stop();
        this.surah = surah;
        this.ayah = ayah;
        this.url = Data.audioUrl(surah, ayah, reciter());
        if (!requestFocus()) { fire("error"); return; }
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA).build());
            player.setOnPreparedListener(mp -> {
                loading = false;
                playing = true;
                mp.start();
                fire("playing");
            });
            player.setOnCompletionListener(mp -> {
                playing = false;
                paused = false;
                if (continuous && queue != null) {
                    int[] n = queue.next(surah, ayah, 1);
                    if (n != null) { play(n[0], n[1]); return; }
                }
                fire("ended");
                stop();
            });
            player.setOnErrorListener((mp, what, extra) -> {
                fire("error");
                stop();
                return true;
            });
            File cached = cacheFile(ctx, surah, ayah, reciter());
            if (cached.isFile() && cached.length() > 1024) {
                player.setDataSource(cached.getPath());
                sourceKind = "cache";
            } else if (copyFromAssets(surah, ayah, cached)) {
                // Al-Fatiha ships inside the app: it plays with no network, and it is there on the
                // first launch rather than after a download.
                player.setDataSource(cached.getPath());
                sourceKind = "bundle";
            } else {
                player.setDataSource(url);
                sourceKind = "network";
                copyInBackground(url, cached);
            }
            loading = true;
            fire("loading");
            player.prepareAsync();
        } catch (Exception e) {
            fire("error");
            stop();
        }
    }

    public void pause() {
        if (player != null && playing) {
            try { player.pause(); } catch (Exception ignored) { }
            playing = false;
            paused = true;
            fire("paused");
        }
    }

    public void resume() {
        if (player != null && paused) {
            try { player.start(); } catch (Exception ignored) { }
            playing = true;
            paused = false;
            fire("playing");
        }
    }

    /** Pause when playing, resume when paused: what one button on the bar does. */
    public void toggle() {
        if (playing) pause();
        else if (paused) resume();
    }

    public void stop() {
        if (player != null) {
            try { player.release(); } catch (Exception ignored) { }
            player = null;
        }
        boolean was = playing || paused || loading;
        playing = false;
        paused = false;
        loading = false;
        abandonFocus();
        if (was) fire("stopped");
    }

    /** Keeps a copy of the ayah on the device so the next play needs no network. */
    private void copyInBackground(final String from, final File to) {
        new Thread(() -> {
            File part = new File(to.getPath() + ".part");
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(from).openConnection();
                c.setConnectTimeout(20000);
                c.setReadTimeout(60000);
                c.setInstanceFollowRedirects(true);
                try (InputStream in = c.getInputStream();
                     FileOutputStream out = new FileOutputStream(part)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                if (part.length() > 1024 && !part.renameTo(to)) part.delete();
            } catch (Exception e) {
                if (part.isFile()) part.delete();
            }
        }).start();
    }

    private boolean requestFocus() {
        if (audio == null) return true;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioFocusRequest r = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .setUsage(AudioAttributes.USAGE_MEDIA).build())
                    .setOnAudioFocusChangeListener(change -> {
                        if (change == AudioManager.AUDIOFOCUS_LOSS
                                || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                            pause();
                        }
                    })
                    .build();
            focus = r;
            return audio.requestAudioFocus(r) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        }
        return audio.requestAudioFocus(null, AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    private void abandonFocus() {
        if (audio == null || focus == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audio.abandonAudioFocusRequest((AudioFocusRequest) focus);
        } else {
            audio.abandonAudioFocus(null);
        }
        focus = null;
    }

    private void fire(String state) {
        if (listener != null) listener.onState(state);
    }
}
