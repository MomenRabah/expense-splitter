package com.team.splitapp.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.team.splitapp.data.SplitContract.Members;
import com.team.splitapp.data.SplitContract.Settlements;
import com.team.splitapp.model.Settlement;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Reads and writes payments between members. Owner: Fadhlallah.
 *
 * "paid" rows are real payments and change balances.
 * "pending" rows are only used to remember a reminder time (remind_at).
 * Call every method from a background thread (AppExecutors.runInBackground).
 */
public class SettlementDao {

    private SplitDbHelper dbHelper;

    public SettlementDao(SplitDbHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    /** Inserts a settlement and returns its id (-1 if it failed). */
    public long insert(Settlement settlement) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(Settlements.COL_GROUP_ID, settlement.getGroupId());
        values.put(Settlements.COL_FROM_MEMBER, settlement.getFromMember());
        values.put(Settlements.COL_TO_MEMBER, settlement.getToMember());
        values.put(Settlements.COL_AMOUNT, settlement.getAmount());
        values.put(Settlements.COL_STATUS, settlement.getStatus());
        if (settlement.getPaidAt() > 0) {
            values.put(Settlements.COL_PAID_AT, settlement.getPaidAt());
        }
        if (settlement.getRemindAt() > 0) {
            values.put(Settlements.COL_REMIND_AT, settlement.getRemindAt());
        }
        return db.insert(Settlements.TABLE, null, values);
    }

    /** Paid settlements of a group, newest first, with member names (balances + history). */
    public ArrayList<Settlement> getPaid(long groupId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT s.*, f." + Members.COL_NAME + " AS from_name, t." + Members.COL_NAME + " AS to_name"
                + " FROM " + Settlements.TABLE + " s"
                + " JOIN " + Members.TABLE + " f ON f." + SplitContract.COL_ID + " = s." + Settlements.COL_FROM_MEMBER
                + " JOIN " + Members.TABLE + " t ON t." + SplitContract.COL_ID + " = s." + Settlements.COL_TO_MEMBER
                + " WHERE s." + Settlements.COL_GROUP_ID + " = ? AND s." + Settlements.COL_STATUS + " = ?"
                + " ORDER BY s." + Settlements.COL_PAID_AT + " DESC";
        String[] args = {String.valueOf(groupId), Settlements.STATUS_PAID};
        Cursor cursor = db.rawQuery(sql, args);
        ArrayList<Settlement> list = new ArrayList<>();
        try {
            while (cursor.moveToNext()) {
                Settlement s = new Settlement();
                s.setId(cursor.getLong(cursor.getColumnIndexOrThrow(SplitContract.COL_ID)));
                s.setGroupId(cursor.getLong(cursor.getColumnIndexOrThrow(Settlements.COL_GROUP_ID)));
                s.setFromMember(cursor.getLong(cursor.getColumnIndexOrThrow(Settlements.COL_FROM_MEMBER)));
                s.setToMember(cursor.getLong(cursor.getColumnIndexOrThrow(Settlements.COL_TO_MEMBER)));
                s.setAmount(cursor.getLong(cursor.getColumnIndexOrThrow(Settlements.COL_AMOUNT)));
                s.setStatus(cursor.getString(cursor.getColumnIndexOrThrow(Settlements.COL_STATUS)));
                s.setPaidAt(cursor.getLong(cursor.getColumnIndexOrThrow(Settlements.COL_PAID_AT)));
                s.setFromName(cursor.getString(cursor.getColumnIndexOrThrow("from_name")));
                s.setToName(cursor.getString(cursor.getColumnIndexOrThrow("to_name")));
                list.add(s);
            }
        } finally {
            cursor.close();
        }
        return list;
    }

    /**
     * Every group that has a reminder still to come: group id -> reminder time.
     * Used by BootReceiver to set the alarms again after the phone restarts.
     */
    public HashMap<Long, Long> getReminders() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT " + Settlements.COL_GROUP_ID + ", MAX(" + Settlements.COL_REMIND_AT + ")"
                + " FROM " + Settlements.TABLE
                + " WHERE " + Settlements.COL_STATUS + " = ? AND " + Settlements.COL_REMIND_AT + " > 0"
                + " GROUP BY " + Settlements.COL_GROUP_ID;
        Cursor cursor = db.rawQuery(sql, new String[]{Settlements.STATUS_PENDING});
        HashMap<Long, Long> reminders = new HashMap<>();
        try {
            while (cursor.moveToNext()) {
                reminders.put(cursor.getLong(0), cursor.getLong(1));
            }
        } finally {
            cursor.close();
        }
        return reminders;
    }

    /** Removes the reminder rows of a group (after the reminder fired or was cancelled). */
    public void clearReminders(long groupId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String[] args = {String.valueOf(groupId), Settlements.STATUS_PENDING};
        db.delete(Settlements.TABLE,
                Settlements.COL_GROUP_ID + " = ? AND " + Settlements.COL_STATUS + " = ?", args);
    }
}
