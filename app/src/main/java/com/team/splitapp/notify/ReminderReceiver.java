package com.team.splitapp.notify;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.team.splitapp.R;
import com.team.splitapp.data.SplitRepository;
import com.team.splitapp.model.Group;
import com.team.splitapp.ui.group.GroupActivity;
import com.team.splitapp.util.AppExecutors;
import com.team.splitapp.util.Extras;

/**
 * Receives the reminder alarm and shows a notification that opens the group. Owner: Ahmed.
 * Registered statically in AndroidManifest.xml (Lecture 10-11).
 */
public class ReminderReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(final Context context, Intent intent) {
        final long groupId = intent.getLongExtra(Extras.GROUP_ID, Extras.NO_ID);
        if (groupId == Extras.NO_ID) {
            return;
        }

        // onReceive runs on the main thread and must be short. goAsync() lets us finish
        // the database work on a worker thread.
        final PendingResult result = goAsync();
        final Context appContext = context.getApplicationContext();
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                try {
                    SplitRepository repository = SplitRepository.getInstance(appContext);
                    Group group = repository.getGroups().getById(groupId);
                    // The reminder has fired, so forget it (BootReceiver must not set it again).
                    repository.getSettlements().clearReminders(groupId);
                    // Edge case: if everyone has settled up since the reminder was set, stay quiet.
                    boolean stillOwing = group != null && repository.computeTransfers(groupId).size() > 0;
                    if (stillOwing) {
                        showNotification(appContext, group);
                    }
                } finally {
                    result.finish();
                }
            }
        });
    }

    private void showNotification(Context context, Group group) {
        // Tapping the notification opens the right group.
        Intent open = GroupActivity.newIntent(context, group.getId());
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(context, (int) group.getId(), open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationHelper.show(context, (int) group.getId(),
                context.getString(R.string.reminder_title),
                context.getString(R.string.reminder_text, group.getName()),
                pendingIntent);
    }
}
