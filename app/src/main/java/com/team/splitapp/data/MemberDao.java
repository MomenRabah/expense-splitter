package com.team.splitapp.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.team.splitapp.data.SplitContract.ExpenseShares;
import com.team.splitapp.data.SplitContract.Expenses;
import com.team.splitapp.data.SplitContract.Members;
import com.team.splitapp.data.SplitContract.Settlements;
import com.team.splitapp.model.Member;

import java.util.ArrayList;

/**
 * Reads and writes the members table. Owner: Fadhlallah.
 * Call every method from a background thread (AppExecutors.runInBackground).
 */
public class MemberDao {

    private SplitDbHelper dbHelper;

    public MemberDao(SplitDbHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    /** Inserts a member and returns its id, or -1 if the name already exists in the group. */
    public long insert(Member member) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(Members.COL_GROUP_ID, member.getGroupId());
        values.put(Members.COL_NAME, member.getName());
        values.put(Members.COL_PHONE, member.getPhone());
        return db.insert(Members.TABLE, null, values);
    }

    /** Renames a member / changes the phone. False if the new name is already taken. */
    public boolean update(Member member) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(Members.COL_NAME, member.getName());
        values.put(Members.COL_PHONE, member.getPhone());
        String[] args = {String.valueOf(member.getId())};
        try {
            return db.update(Members.TABLE, values, SplitContract.COL_ID + " = ?", args) > 0;
        } catch (android.database.sqlite.SQLiteConstraintException e) {
            return false; // UNIQUE(group_id, name) failed
        }
    }

    /** Deletes a member. Check isUsed() first: a member in an expense cannot be deleted. */
    public boolean delete(long memberId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String[] args = {String.valueOf(memberId)};
        try {
            return db.delete(Members.TABLE, SplitContract.COL_ID + " = ?", args) > 0;
        } catch (android.database.sqlite.SQLiteConstraintException e) {
            return false; // still referenced by an expense or settlement
        }
    }

    /** Members of a group, sorted by id (the order used by the equal-split remainder rule). */
    public ArrayList<Member> getByGroup(long groupId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String[] args = {String.valueOf(groupId)};
        Cursor cursor = db.query(Members.TABLE, null, Members.COL_GROUP_ID + " = ?", args,
                null, null, SplitContract.COL_ID + " ASC");
        ArrayList<Member> members = new ArrayList<>();
        try {
            while (cursor.moveToNext()) {
                Member member = new Member();
                member.setId(cursor.getLong(cursor.getColumnIndexOrThrow(SplitContract.COL_ID)));
                member.setGroupId(cursor.getLong(cursor.getColumnIndexOrThrow(Members.COL_GROUP_ID)));
                member.setName(cursor.getString(cursor.getColumnIndexOrThrow(Members.COL_NAME)));
                member.setPhone(cursor.getString(cursor.getColumnIndexOrThrow(Members.COL_PHONE)));
                members.add(member);
            }
        } finally {
            cursor.close();
        }
        return members;
    }

    /**
     * True if another member of the group already has this name (ignoring case).
     * Pass the member's own id as excludeId when renaming, or -1 when adding.
     */
    public boolean nameExists(long groupId, String name, long excludeId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT COUNT(*) FROM " + Members.TABLE
                + " WHERE " + Members.COL_GROUP_ID + " = ? AND " + Members.COL_NAME + " = ? COLLATE NOCASE"
                + " AND " + SplitContract.COL_ID + " != ?";
        String[] args = {String.valueOf(groupId), name, String.valueOf(excludeId)};
        return count(db, sql, args) > 0;
    }

    /** True if the member paid, shares, or is in a settlement: then it must not be deleted. */
    public boolean isUsed(long memberId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String id = String.valueOf(memberId);
        String sql = "SELECT "
                + "(SELECT COUNT(*) FROM " + Expenses.TABLE + " WHERE " + Expenses.COL_PAYER_ID + " = ?) + "
                + "(SELECT COUNT(*) FROM " + ExpenseShares.TABLE + " WHERE " + ExpenseShares.COL_MEMBER_ID + " = ?) + "
                + "(SELECT COUNT(*) FROM " + Settlements.TABLE + " WHERE " + Settlements.COL_FROM_MEMBER
                + " = ? OR " + Settlements.COL_TO_MEMBER + " = ?)";
        return count(db, sql, new String[]{id, id, id, id}) > 0;
    }

    private int count(SQLiteDatabase db, String sql, String[] args) {
        Cursor cursor = db.rawQuery(sql, args);
        try {
            if (cursor.moveToFirst()) {
                return cursor.getInt(0);
            }
            return 0;
        } finally {
            cursor.close();
        }
    }
}
