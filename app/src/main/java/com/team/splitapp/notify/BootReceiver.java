package com.team.splitapp.notify;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.team.splitapp.data.SplitRepository;
import com.team.splitapp.util.AppExecutors;

import java.util.HashMap;
import java.util.Map;

/**
 * Alarms are deleted when the phone restarts. This receiver gets BOOT_COMPLETED
 * (one of the system broadcasts a manifest receiver may still get, Lecture 10-11)
 * and sets every saved reminder again. Owner: Ahmed.
 */
public class BootReceiver extends BroadcastReceiver {

    /** A reminder that was due while the phone was off fires this long after boot. */
    private static final long LATE_DELAY_MS = 30 * 1000;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            return;
        }
        final PendingResult result = goAsync();
        final Context appContext = context.getApplicationContext();
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                try {
                    HashMap<Long, Long> reminders =
                            SplitRepository.getInstance(appContext).getSettlements().getReminders();
                    long now = System.currentTimeMillis();
                    for (Map.Entry<Long, Long> entry : reminders.entrySet()) {
                        long when = entry.getValue();
                        if (when < now) {
                            when = now + LATE_DELAY_MS;
                        }
                        ReminderScheduler.schedule(appContext, entry.getKey(), when);
                    }
                } finally {
                    result.finish();
                }
            }
        });
    }
}
