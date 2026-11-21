package com.team.splitapp.notify;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import com.team.splitapp.util.Extras;

/**
 * Sets and cancels the "time to settle up" alarm of a group. Owner: Ahmed.
 *
 * When the alarm goes off, Android sends a broadcast to {@link ReminderReceiver}.
 * There is one alarm per group: the group id is used as the request code.
 * Alarms are lost when the phone restarts, so {@link BootReceiver} sets them again.
 */
public class ReminderScheduler {

    public static void schedule(Context context, long groupId, long triggerAtMillis) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }
        // Inexact but battery friendly, and works in Doze mode. Needs no extra permission.
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis,
                createPendingIntent(context, groupId));
    }

    public static void cancel(Context context, long groupId) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            alarmManager.cancel(createPendingIntent(context, groupId));
        }
    }

    private static PendingIntent createPendingIntent(Context context, long groupId) {
        // Explicit intent: only our ReminderReceiver can receive it.
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.putExtra(Extras.GROUP_ID, groupId);
        return PendingIntent.getBroadcast(context, (int) groupId, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
