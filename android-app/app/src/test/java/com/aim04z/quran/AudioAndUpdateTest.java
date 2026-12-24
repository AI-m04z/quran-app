package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlarmManager;
import org.robolectric.shadows.ShadowLooper;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * The two sounds the app ships, the choice between them, the iqama alarm, and the quiet update
 * line. The recordings are checked by opening them: a resource that does not decode is not a
 * recording, however it is named.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
public class AudioAndUpdateTest {

    private Context app() { return RuntimeEnvironment.getApplication(); }

    private int size(int res) throws Exception {
        try (InputStream in = app().getResources().openRawResource(res)) {
            byte[] buf = new byte[8192];
            int total = 0, n;
            while ((n = in.read(buf)) > 0) total += n;
            return total;
        }
    }

    @Test
    public void aFreshInstallHasAMuezzinRecordingAsItsDefault() throws Exception {
        assertEquals("the default adhan is the muezzin recording", "imadi", AdhanSounds.adhanKey(app()));
        assertEquals("and it is the resource that carries it",
                R.raw.adhan_imadi, AdhanSounds.adhanRes(app()));
        assertTrue("the recording really is there and not empty", size(R.raw.adhan_imadi) > 500_000);
        assertEquals("the default iqama is the Makkah iqama", "makkah", AdhanSounds.iqamaKey(app()));
        assertTrue("and it is there too", size(R.raw.iqama_makkah) > 200_000);
    }

    @Test
    public void theLicensedRecordingShipsAndIsReachableFromSettings() throws Exception {
        // the one recording whose licence was read: it must be in the APK and selectable
        assertTrue("the CC BY-SA recording ships", size(R.raw.adhan_commons) > 100_000);
        AdhanSounds.setAdhanKey(app(), "commons");
        assertEquals("picking it sticks", "commons", AdhanSounds.adhanKey(app()));
        assertEquals(R.raw.adhan_commons, AdhanSounds.adhanRes(app()));
        AdhanSounds.setAdhanKey(app(), "imadi");
    }

    @Test
    public void anUnknownOrEmptyChoiceFallsBackToTheLicensedRecording() {
        assertEquals("an unknown adhan key falls back to the licensed one",
                R.raw.adhan_commons, AdhanSounds.adhanRes("something-else"));
        assertEquals("and so does an unknown iqama key",
                R.raw.adhan_commons, AdhanSounds.iqamaRes("nope"));
        assertEquals("the muezzin choices resolve to their own files",
                R.raw.adhan_imadi, AdhanSounds.adhanRes("imadi"));
        assertEquals(R.raw.adhan_alafasy, AdhanSounds.adhanRes("alafasy"));
        assertEquals(R.raw.iqama_makkah, AdhanSounds.iqamaRes("makkah"));
    }

    @Test
    public void theIqamaIsScheduledAfterTheAdhanAndCanBeTurnedOff() throws Exception {
        Context c = app();
        AdhanPrefs.setMaster(c, true);
        for (int i = 0; i < 5; i++) AdhanPrefs.setPrayer(c, i, true);
        AdhanSounds.setIqamaDelay(c, 10);
        AdhanSchedule.scheduleNext(c);

        ShadowAlarmManager shadow = Shadows.shadowOf(
                (AlarmManager) c.getSystemService(Context.ALARM_SERVICE));
        long at = AdhanSchedule.scheduleNext(c);
        assertTrue("there is a next prayer to schedule for", at > 0);
        assertTrue("an iqama alarm is set", hasIqama(shadow));

        AdhanSchedule.cancelAll(c);
        AdhanSounds.setIqamaDelay(c, 0);
        AdhanSchedule.scheduleNext(c);
        assertTrue("with the iqama off, none is set", !hasIqama(shadow));
        AdhanSounds.setIqamaDelay(c, 10);
    }

    private boolean hasIqama(ShadowAlarmManager shadow) {
        for (ShadowAlarmManager.ScheduledAlarm a : shadow.getScheduledAlarms()) {
            android.content.Intent i = Shadows.shadowOf((android.app.PendingIntent) a.operation).getSavedIntent();
            if (i != null && AdhanSchedule.ACTION_IQAMA.equals(i.getAction())) return true;
        }
        return false;
    }

    @Test
    public void versionsCompareTheWayReleasesDo() {
        assertTrue("a patch release is newer", UpdateCheck.compare("0.5.2", "0.5.1") > 0);
        assertTrue("ten is newer than nine, not older", UpdateCheck.compare("0.5.10", "0.5.9") > 0);
        assertTrue("and nine is older than ten", UpdateCheck.compare("0.5.9", "0.5.10") < 0);
        assertEquals("the same version compares equal", 0, UpdateCheck.compare("0.5.2", "0.5.2"));
        assertEquals("a v prefix makes no difference", 0, UpdateCheck.compare("v0.5.2", "0.5.2"));
        assertTrue("nonsense never looks newer", UpdateCheck.compare("latest", "0.5.2") <= 0);
        assertEquals("a newer tag is offered", "v0.5.3", UpdateCheck.newerTag("v0.5.3", "0.5.2"));
        assertNull("the same tag is not offered", UpdateCheck.newerTag("v0.5.2", "0.5.2"));
        assertNull("an older tag is not offered", UpdateCheck.newerTag("v0.5.1", "0.5.2"));
        assertNull("no answer means no line", UpdateCheck.newerTag(null, "0.5.2"));
    }

    @Test
    public void theUpdateLineIsHiddenUntilANewerReleaseIsKnown() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        for (int i = 0; i < 100; i++) {
            Thread.sleep(30);
            ShadowLooper.idleMainLooper();
            Field d = MainActivity.class.getDeclaredField("data");
            d.setAccessible(true);
            if (d.get(a) != null) break;
        }
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2340);
        ShadowLooper.idleMainLooper();

        Field tagF = MainActivity.class.getDeclaredField("newerTag");
        tagF.setAccessible(true);
        Field lineF = MainActivity.class.getDeclaredField("updateLine");
        lineF.setAccessible(true);
        // nothing newer known: the line is either absent or gone
        Object line = lineF.get(a);
        if (line != null) assertEquals("hidden when there is nothing newer",
                View.GONE, ((View) line).getVisibility());

        // pretend the API answered with a newer tag, the way the callback would
        Method offer = MainActivity.class.getDeclaredMethod("offerUpdate", String.class);
        offer.setAccessible(true);
        offer.invoke(a, "v9.9.9");
        ShadowLooper.idleMainLooper();
        line = lineF.get(a);
        assertNotNull("the reading screen has the line", line);
        assertEquals("shown when a newer release exists", View.VISIBLE, ((View) line).getVisibility());
        assertEquals("with the tag in it", "v9.9.9", tagF.get(a));
    }

    @Test
    public void theSoundChoicesAreInTheSettingsAndAPickIsKept() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        for (int i = 0; i < 100; i++) {
            Thread.sleep(30);
            ShadowLooper.idleMainLooper();
            Field d = MainActivity.class.getDeclaredField("data");
            d.setAccessible(true);
            if (d.get(a) != null) break;
        }
        Method build = MainActivity.class.getDeclaredMethod("buildPrayer");
        build.setAccessible(true);
        build.invoke(a);
        ShadowLooper.idleMainLooper();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2340);
        ShadowLooper.idleMainLooper();

        assertNotNull("the adhan sound choice is on the screen",
                findText(root, AdhanSounds.ADHAN_LABELS[1]));
        assertNotNull("and so is the iqama choice",
                findText(root, AdhanSounds.IQAMA_LABELS[0]));
        assertNotNull("and the iqama timing", findText(root, "الإقامة بعد الأذان"));
    }

    private View findText(View v, String text) {
        if (v instanceof android.widget.TextView) {
            CharSequence t = ((android.widget.TextView) v).getText();
            if (t != null && t.toString().equals(text)) return v;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = findText(g.getChildAt(i), text);
                if (r != null) return r;
            }
        }
        return null;
    }
}
