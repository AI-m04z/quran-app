package com.aim04z.quran;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlarmManager;
import org.robolectric.shadows.ShadowLooper;

import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * The adhan: the next prayer is found, an exact alarm is set for it, the receiver either sounds
 * the adhan or stays quiet, and the reminder lands ahead of it.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
public class AdhanTest {

    private Context app() { return RuntimeEnvironment.getApplication(); }

    private void setPlace() {
        app().getSharedPreferences("quran", Context.MODE_PRIVATE).edit()
                .putFloat("placeLat", 31.2001f).putFloat("placeLon", 29.9187f)
                .putInt("methodId", 5).commit();
    }

    private long at(int hour, int minute) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("Africa/Cairo"));
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    @Test
    public void theNextAdhanIsTheNextPrayerOfTheDay() {
        setPlace();
        long now = at(9, 0);   // after sunrise, before dhuhr
        long[] next = AdhanTimes.next(app(), now);
        assertNotNull(next);
        assertTrue("the next adhan must be in the future", next[0] > now);
        assertEquals("at 09:00 the next adhan is dhuhr", 1, (int) next[1]);
        assertTrue("dhuhr is after 11:00", next[0] > at(11, 0));
        assertTrue("dhuhr is before 13:00", next[0] < at(13, 0));
    }

    @Test
    public void afterIshaTheNextAdhanIsTomorrowsFajr() {
        setPlace();
        long now = at(23, 30);
        long[] next = AdhanTimes.next(app(), now);
        assertNotNull(next);
        assertEquals("the next adhan is fajr", 0, (int) next[1]);
        assertTrue("fajr comes after midnight", next[0] > now + 3600000L);
    }

    @Test
    public void theFiveAdhansAreInOrderAndNoneIsMissing() {
        setPlace();
        long[] day = AdhanTimes.day(app(), at(12, 0));
        assertEquals(5, day.length);
        for (int i = 0; i < 5; i++) {
            assertTrue(AdhanTimes.NAMES_AR[i] + " should have a time", day[i] > 0);
            if (i > 0) assertTrue(AdhanTimes.NAMES_AR[i] + " must be after the one before it",
                    day[i] > day[i - 1]);
        }
    }

    @Test
    public void anExactAlarmIsSetForTheNextAdhan() {
        setPlace();
        AlarmManager am = (AlarmManager) app().getSystemService(Context.ALARM_SERVICE);
        long at = AdhanSchedule.scheduleNext(app());
        ShadowAlarmManager shadow = Shadows.shadowOf(am);
        List<ShadowAlarmManager.ScheduledAlarm> alarms = shadow.getScheduledAlarms();
        assertTrue("an alarm must be set", alarms.size() >= 1);
        assertEquals("the alarm fires at the next adhan", at, alarms.get(0).triggerAtTime);
        assertTrue("the next adhan is in the future", at > System.currentTimeMillis());
    }

    @Test
    public void theReminderAlarmLandsBeforeTheAdhan() {
        setPlace();
        AdhanPrefs.setReminder(app(), 15);
        AlarmManager am = (AlarmManager) app().getSystemService(Context.ALARM_SERVICE);
        AdhanSounds.setIqamaDelay(app(), 10);
        long at = AdhanSchedule.scheduleNext(app());
        List<ShadowAlarmManager.ScheduledAlarm> alarms = Shadows.shadowOf(am).getScheduledAlarms();
        // the adhan, its reminder fifteen minutes before it, and the iqama ten minutes after
        assertEquals("the adhan, its reminder and the iqama", 3, alarms.size());
        java.util.Set<Long> times = new java.util.HashSet<>();
        for (ShadowAlarmManager.ScheduledAlarm a : alarms) times.add(a.triggerAtTime);
        assertTrue("the adhan is at its own time", times.contains(at));
        assertTrue("the reminder is fifteen minutes early", times.contains(at - 15 * 60000L));
        assertTrue("the iqama is ten minutes after", times.contains(at + 10 * 60000L));
        AdhanPrefs.setReminder(app(), 0);
        AdhanSounds.setIqamaDelay(app(), 10);
    }

    @Test
    public void theReceiverStartsTheAdhanAndSetsTheNextAlarm() {
        setPlace();
        AdhanPrefs.setMaster(app(), true);
        AdhanPrefs.setPrayer(app(), 1, true);
        new AdhanReceiver().onReceive(app(),
                new Intent(AdhanSchedule.ACTION_ADHAN).putExtra("prayer", 1));
        Intent started = Shadows.shadowOf((android.app.Application) app()).getNextStartedService();
        assertNotNull("the adhan service must be started", started);
        assertEquals(AdhanService.class.getName(), started.getComponent().getClassName());

        AlarmManager am = (AlarmManager) app().getSystemService(Context.ALARM_SERVICE);
        assertTrue("the next prayer must be scheduled after this one",
                Shadows.shadowOf(am).getScheduledAlarms().size() >= 1);
    }

    @Test
    public void aMutedAdhanStartsNothing() {
        setPlace();
        AdhanPrefs.setMaster(app(), false);
        new AdhanReceiver().onReceive(app(),
                new Intent(AdhanSchedule.ACTION_ADHAN).putExtra("prayer", 1));
        assertEquals("no service when the adhan is muted", null,
                Shadows.shadowOf((android.app.Application) app()).getNextStartedService());
        AdhanPrefs.setMaster(app(), true);
    }

    @Test
    public void aPrayerSwitchedOffDoesNotSound() {
        setPlace();
        AdhanPrefs.setMaster(app(), true);
        AdhanPrefs.setPrayer(app(), 0, false);
        new AdhanReceiver().onReceive(app(),
                new Intent(AdhanSchedule.ACTION_ADHAN).putExtra("prayer", 0));
        assertEquals("no service for a prayer that is off", null,
                Shadows.shadowOf((android.app.Application) app()).getNextStartedService());
        AdhanPrefs.setPrayer(app(), 0, true);
    }

    @Test
    public void theReminderPostsASilentNotification() {
        setPlace();
        AdhanPrefs.setReminder(app(), 10);
        new AdhanReceiver().onReceive(app(),
                new Intent(AdhanSchedule.ACTION_REMINDER).putExtra("prayer", 2));
        NotificationManager nm = (NotificationManager) app().getSystemService(Context.NOTIFICATION_SERVICE);
        assertEquals("one reminder notification", 1, Shadows.shadowOf(nm).getAllNotifications().size());
        AdhanPrefs.setReminder(app(), 0);
    }

    @Test
    public void theSettingsAreRemembered() {
        AdhanPrefs.setMaster(app(), true);
        AdhanPrefs.setPrayer(app(), 3, false);
        AdhanPrefs.setReminder(app(), 30);
        assertTrue(AdhanPrefs.master(app()));
        assertTrue("maghrib is off", !AdhanPrefs.prayer(app(), 3));
        assertTrue("maghrib must not sound", !AdhanPrefs.sounds(app(), 3));
        assertEquals(30, AdhanPrefs.reminder(app()));
        AdhanPrefs.setPrayer(app(), 3, true);
        AdhanPrefs.setReminder(app(), 0);
    }
}
