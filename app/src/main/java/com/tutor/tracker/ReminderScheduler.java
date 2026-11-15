package com.tutor.tracker;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

/**
 * Keeps one alarm per weekly routine slot. When an alarm fires, the receiver shows the
 * notification and calls scheduleAll() again, which books the same slot for next week.
 */
public final class ReminderScheduler {

    static final String PREFS = "reminders";
    static final String KEY_SLOTS = "slots";
    static final String KEY_MINUTES = "minutes";
    static final String KEY_COUNT = "scheduledCount";
    static final String CHANNEL_ID = "class_reminders";
    static final String EXTRA_INDEX = "slotIndex";

    private ReminderScheduler() {
    }

    static void save(Context ctx, String slotsJson, int minutesBefore) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_SLOTS, slotsJson)
                .putInt(KEY_MINUTES, minutesBefore)
                .apply();
    }

    static JSONArray slots(Context ctx) {
        try {
            return new JSONArray(ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_SLOTS, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    static int minutes(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_MINUTES, 0);
    }

    static void ensureChannel(Context ctx) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = ctx.getSystemService(NotificationManager.class);
            if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
                NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Class reminders", NotificationManager.IMPORTANCE_HIGH);
                ch.setDescription("A reminder before each tuition class");
                nm.createNotificationChannel(ch);
            }
        }
    }

    private static PendingIntent pending(Context ctx, int index) {
        Intent i = new Intent(ctx, ReminderReceiver.class);
        i.setAction("com.tutor.tracker.REMINDER");
        i.putExtra(EXTRA_INDEX, index);
        return PendingIntent.getBroadcast(ctx, 1000 + index, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Next time (millis) this slot's reminder should fire, strictly in the future. */
    static long nextTrigger(int day, int hour, int minute, int minutesBefore, long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        // JS day: 0 = Sunday ... 6 = Saturday. Calendar: SUNDAY = 1 ... SATURDAY = 7.
        int targetDow = day + 1;
        int diff = (targetDow - c.get(Calendar.DAY_OF_WEEK) + 7) % 7;
        c.add(Calendar.DAY_OF_YEAR, diff);
        c.add(Calendar.MINUTE, -minutesBefore);
        while (c.getTimeInMillis() <= now + 30_000L) {
            c.add(Calendar.DAY_OF_YEAR, 7);
        }
        return c.getTimeInMillis();
    }

    static void scheduleAll(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        // Cancel everything booked previously.
        int old = sp.getInt(KEY_COUNT, 0);
        for (int i = 0; i < old; i++) am.cancel(pending(ctx, i));

        JSONArray arr = slots(ctx);
        int mins = minutes(ctx);
        if (mins <= 0) {
            sp.edit().putInt(KEY_COUNT, 0).apply();
            return;
        }
        ensureChannel(ctx);
        long now = System.currentTimeMillis();
        boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            long at = nextTrigger(o.optInt("day"), o.optInt("hour"), o.optInt("minute"), mins, now);
            PendingIntent pi = pending(ctx, i);
            try {
                if (exact) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                }
            } catch (SecurityException e) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        }
        sp.edit().putInt(KEY_COUNT, arr.length()).apply();
    }
}
