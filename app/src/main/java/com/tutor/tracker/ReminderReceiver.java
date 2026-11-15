package com.tutor.tracker;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.json.JSONArray;
import org.json.JSONObject;

public class ReminderReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context ctx, Intent intent) {
        String action = intent.getAction();
        if ("com.tutor.tracker.REMINDER".equals(action)) {
            int index = intent.getIntExtra(ReminderScheduler.EXTRA_INDEX, -1);
            JSONArray arr = ReminderScheduler.slots(ctx);
            JSONObject slot = index >= 0 ? arr.optJSONObject(index) : null;
            if (slot != null && ReminderScheduler.minutes(ctx) > 0) {
                showNotification(ctx, index, slot.optString("title", "Class soon"), slot.optString("text", ""));
            }
        }
        // For reminders, boot, app update and clock changes: book the next round of alarms.
        ReminderScheduler.scheduleAll(ctx);
    }

    private void showNotification(Context ctx, int index, String title, String text) {
        ReminderScheduler.ensureChannel(ctx);
        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        int mins = ReminderScheduler.minutes(ctx);
        String when = mins >= 60 ? "in 1 hour" : "in " + mins + " minutes";
        Notification n = new Notification.Builder(ctx, ReminderScheduler.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText("Starts " + when + (text.isEmpty() ? "" : " · " + text))
                .setColor(0xFF0F6B5C)
                .setCategory(Notification.CATEGORY_REMINDER)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            try {
                nm.notify(2000 + index, n);
            } catch (SecurityException ignored) {
                // Notification permission not granted.
            }
        }
    }
}
