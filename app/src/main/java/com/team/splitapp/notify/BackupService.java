package com.team.splitapp.notify;

import android.app.Service;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.os.IBinder;

import com.team.splitapp.R;
import com.team.splitapp.data.SplitContract;
import com.team.splitapp.data.SplitProvider;
import com.team.splitapp.logic.Money;
import com.team.splitapp.util.AppExecutors;
import com.team.splitapp.util.Extras;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Started service that exports one group to a CSV file.
 *
 * The work runs on a worker thread (a Service runs on the UI thread by default), reads the
 * group through our own SplitProvider with the ContentResolver (Lecture 9), shows a
 * notification with the result, then calls stopSelf().
 *
 * Progress bar: while it writes, the service sends a broadcast (ACTION_PROGRESS) with the
 * number of expenses written and the total. GroupActivity listens with a dynamic receiver
 * and moves the progress bar on its screen (Lecture 10-11). setPackage() makes sure only
 * our own app receives it.
 *
 * The file goes to the app's own folder on external storage, which needs no permission:
 * Android/data/com.team.splitapp/files/backups/
 */
public class BackupService extends Service {

    /** Broadcast sent while exporting; GroupActivity listens for it. */
    public static final String ACTION_PROGRESS = "com.team.splitapp.BACKUP_PROGRESS";
    public static final String EXTRA_DONE = "done";
    public static final String EXTRA_TOTAL = "total";
    /** true in the last broadcast: the export is over and the bar can be hidden. */
    public static final String EXTRA_FINISHED = "finished";
    /** In the last broadcast: true if the file was saved, false if writing failed. */
    public static final String EXTRA_SUCCESS = "success";

    private static final int NOTIFICATION_ID_BASE = 5000;
    /** Send a progress broadcast at most this often, so a big group does not flood the screen. */
    private static final long PROGRESS_INTERVAL_MS = 300;
    /** The progress bar takes at least this long to fill, even for a tiny group. */
    private static final long MIN_PROGRESS_MS = 1500;
    /** How long the full bar stays on screen before it is hidden. */
    private static final long FULL_BAR_MS = 400;

    public static Intent newIntent(Context context, long groupId) {
        Intent intent = new Intent(context, BackupService.class);
        intent.putExtra(Extras.GROUP_ID, groupId);
        return intent;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, final int startId) {
        final long groupId = intent == null ? Extras.NO_ID : intent.getLongExtra(Extras.GROUP_ID, Extras.NO_ID);
        if (groupId == Extras.NO_ID) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }

        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                String title;
                String text;
                boolean success;
                try {
                    File file = exportGroup(groupId);
                    title = getString(R.string.backup_done_title);
                    text = getString(R.string.backup_done_text, file.getAbsolutePath());
                    success = true;
                } catch (IOException e) {
                    title = getString(R.string.backup_failed_title);
                    text = getString(R.string.backup_failed_text);
                    success = false;
                }
                // Hide the bar on the screen, then show the result as a notification.
                sendFinished(groupId, success);
                NotificationHelper.show(getApplicationContext(),
                        NOTIFICATION_ID_BASE + (int) groupId, title, text, null);
                // Stop only this request; another export started meanwhile keeps running.
                stopSelf(startId);
            }
        });
        // If Android kills the service, do not restart it: the user can export again.
        return START_NOT_STICKY;
    }

    /** Not a bound service. */
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    /** Waits on the worker thread. */
    private void pause(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            // Woken up early: just carry on.
        }
    }

    /** Tells the screen how far the export is (explicit package, so only our app hears it). */
    private void sendProgress(long groupId, int done, int total) {
        Intent intent = new Intent(ACTION_PROGRESS);
        intent.setPackage(getPackageName());
        intent.putExtra(Extras.GROUP_ID, groupId);
        intent.putExtra(EXTRA_DONE, done);
        intent.putExtra(EXTRA_TOTAL, total);
        sendBroadcast(intent);
    }

    /** Tells the screen the export is over, so it hides the bar. */
    private void sendFinished(long groupId, boolean success) {
        Intent intent = new Intent(ACTION_PROGRESS);
        intent.setPackage(getPackageName());
        intent.putExtra(Extras.GROUP_ID, groupId);
        intent.putExtra(EXTRA_FINISHED, true);
        intent.putExtra(EXTRA_SUCCESS, success);
        sendBroadcast(intent);
    }

    /** Writes the CSV and returns the file. Runs on the worker thread. */
    private File exportGroup(long groupId) throws IOException {
        ContentResolver resolver = getContentResolver();
        String groupName = readGroupName(resolver, groupId);

        File folder = new File(getExternalFilesDir(null), "backups");
        if (!folder.exists() && !folder.mkdirs()) {
            throw new IOException("Cannot create " + folder);
        }
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date());
        File file = new File(folder, safeFileName(groupName) + "_" + stamp + ".csv");

        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Writer writer = new OutputStreamWriter(new FileOutputStream(file), "UTF-8");
        try {
            // A byte order mark lets Excel show Arabic names correctly.
            writer.write((char) 0xFEFF);
            writer.write("date,description,paid_by,amount_sar,split,place\n");

            Cursor cursor = resolver.query(SplitProvider.expensesUri(groupId), null, null, null, null);
            if (cursor != null) {
                try {
                    // Progress bar: total = number of expenses, done = lines written so far.
                    int total = cursor.getCount();
                    int done = 0;
                    sendProgress(groupId, done, total);
                    long startTime = System.currentTimeMillis();
                    long lastUpdate = startTime;

                    while (cursor.moveToNext()) {
                        long date = cursor.getLong(cursor.getColumnIndexOrThrow(SplitContract.Expenses.COL_DATE));
                        String description = cursor.getString(cursor.getColumnIndexOrThrow(SplitContract.Expenses.COL_DESCRIPTION));
                        String payer = cursor.getString(cursor.getColumnIndexOrThrow("payer_name"));
                        long amount = cursor.getLong(cursor.getColumnIndexOrThrow(SplitContract.Expenses.COL_AMOUNT));
                        String split = cursor.getString(cursor.getColumnIndexOrThrow(SplitContract.Expenses.COL_SPLIT_MODE));
                        String place = cursor.getString(cursor.getColumnIndexOrThrow(SplitContract.Expenses.COL_PLACE_NAME));

                        writer.write(csv(dateFormat.format(new Date(date))) + ","
                                + csv(description) + ","
                                + csv(payer) + ","
                                + Money.format(amount) + ","
                                + csv(split) + ","
                                + csv(place) + "\n");

                        done++;

                        // Pace the export so the bar fills over at least MIN_PROGRESS_MS.
                        // A small group is written in a few milliseconds, so without this the
                        // bar would jump straight to full. Expense number "done" should not be
                        // finished before (done / total) of that time has passed; if it is, wait.
                        // We are on the worker thread, so sleeping never freezes the screen.
                        long due = startTime + MIN_PROGRESS_MS * done / total;
                        long now = System.currentTimeMillis();
                        if (now < due) {
                            pause(due - now);
                            sendProgress(groupId, done, total);
                            lastUpdate = System.currentTimeMillis();
                        } else if (now - lastUpdate >= PROGRESS_INTERVAL_MS) {
                            // A big group is slower than the pace: just report every 300 ms.
                            sendProgress(groupId, done, total);
                            lastUpdate = now;
                        }
                    }

                    // Show the full bar for a moment before the screen hides it.
                    sendProgress(groupId, done, total);
                    pause(FULL_BAR_MS);
                } finally {
                    cursor.close();
                }
            }
        } finally {
            writer.close();
        }
        return file;
    }

    private String readGroupName(ContentResolver resolver, long groupId) {
        Cursor cursor = resolver.query(
                android.net.Uri.withAppendedPath(SplitProvider.GROUPS_URI, String.valueOf(groupId)),
                new String[]{SplitContract.Groups.COL_NAME}, null, null, null);
        if (cursor == null) {
            return "group";
        }
        try {
            if (cursor.moveToFirst()) {
                return cursor.getString(0);
            }
            return "group";
        } finally {
            cursor.close();
        }
    }

    /** Quotes a CSV field if it contains a comma, quote or new line ("a,b" -> "\"a,b\""). */
    private static String csv(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    /** Keeps letters (any language), digits, '-' and '_'; everything else becomes '_'. */
    private static String safeFileName(String name) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isLetterOrDigit(c) || c == '-' || c == '_') {
                out.append(c);
            } else {
                out.append('_');
            }
        }
        return out.length() == 0 ? "group" : out.toString();
    }
}
