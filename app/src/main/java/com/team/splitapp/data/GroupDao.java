package com.team.splitapp.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.team.splitapp.data.SplitContract.Groups;
import com.team.splitapp.data.SplitContract.Members;
import com.team.splitapp.model.Group;

import java.util.ArrayList;

/**
 * Reads and writes the groups table. Owner: Fadhlallah.
 * Call every method from a background thread (AppExecutors.runInBackground).
 */
public class GroupDao {

    private SplitDbHelper dbHelper;

    public GroupDao(SplitDbHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    /** Inserts a new group and returns its id (-1 if it failed). */
    public long insert(Group group) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(Groups.COL_NAME, group.getName());
        values.put(Groups.COL_TYPE, group.getType());
        values.put(Groups.COL_CURRENCY, group.getCurrency());
        values.put(Groups.COL_ARCHIVED, group.isArchived() ? 1 : 0);
        values.put(Groups.COL_CREATED_AT, System.currentTimeMillis());
        return db.insert(Groups.TABLE, null, values);
    }

    /** Saves the name and type of an existing group. */
    public boolean update(Group group) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(Groups.COL_NAME, group.getName());
        values.put(Groups.COL_TYPE, group.getType());
        String[] args = {String.valueOf(group.getId())};
        return db.update(Groups.TABLE, values, SplitContract.COL_ID + " = ?", args) > 0;
    }

    public boolean setArchived(long groupId, boolean archived) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(Groups.COL_ARCHIVED, archived ? 1 : 0);
        String[] args = {String.valueOf(groupId)};
        return db.update(Groups.TABLE, values, SplitContract.COL_ID + " = ?", args) > 0;
    }

    /** Deletes the group; its members, expenses and settlements are deleted by ON DELETE CASCADE. */
    public boolean delete(long groupId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String[] args = {String.valueOf(groupId)};
        return db.delete(Groups.TABLE, SplitContract.COL_ID + " = ?", args) > 0;
    }

    /** All groups, newest first, each with its member count. Archived groups only if asked. */
    public ArrayList<Group> getAll(boolean includeArchived) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT g.*, "
                + "(SELECT COUNT(*) FROM " + Members.TABLE + " m WHERE m." + Members.COL_GROUP_ID
                + " = g." + SplitContract.COL_ID + ") AS member_count "
                + "FROM " + Groups.TABLE + " g ";
        if (!includeArchived) {
            sql = sql + "WHERE g." + Groups.COL_ARCHIVED + " = 0 ";
        }
        sql = sql + "ORDER BY g." + Groups.COL_ARCHIVED + " ASC, g." + Groups.COL_CREATED_AT + " DESC";

        ArrayList<Group> groups = new ArrayList<>();
        Cursor cursor = db.rawQuery(sql, null);
        try {
            while (cursor.moveToNext()) {
                Group group = readGroup(cursor);
                group.setMemberCount(cursor.getInt(cursor.getColumnIndexOrThrow("member_count")));
                groups.add(group);
            }
        } finally {
            cursor.close();
        }
        return groups;
    }

    /** One group, or null if it does not exist. */
    public Group getById(long groupId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String[] args = {String.valueOf(groupId)};
        Cursor cursor = db.query(Groups.TABLE, null, SplitContract.COL_ID + " = ?", args,
                null, null, null);
        try {
            if (cursor.moveToFirst()) {
                return readGroup(cursor);
            }
            return null;
        } finally {
            cursor.close();
        }
    }

    private Group readGroup(Cursor cursor) {
        Group group = new Group();
        group.setId(cursor.getLong(cursor.getColumnIndexOrThrow(SplitContract.COL_ID)));
        group.setName(cursor.getString(cursor.getColumnIndexOrThrow(Groups.COL_NAME)));
        group.setType(cursor.getString(cursor.getColumnIndexOrThrow(Groups.COL_TYPE)));
        group.setCurrency(cursor.getString(cursor.getColumnIndexOrThrow(Groups.COL_CURRENCY)));
        group.setArchived(cursor.getInt(cursor.getColumnIndexOrThrow(Groups.COL_ARCHIVED)) == 1);
        group.setCreatedAt(cursor.getLong(cursor.getColumnIndexOrThrow(Groups.COL_CREATED_AT)));
        return group;
    }
}
