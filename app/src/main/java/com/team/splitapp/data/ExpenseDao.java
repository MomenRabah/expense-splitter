package com.team.splitapp.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.team.splitapp.data.SplitContract.ExpenseShares;
import com.team.splitapp.data.SplitContract.Expenses;
import com.team.splitapp.data.SplitContract.Members;
import com.team.splitapp.model.Expense;
import com.team.splitapp.model.ExpenseShare;

import java.util.ArrayList;

/**
 * Reads and writes expenses and their shares. Owner: Fadhlallah.
 * An expense and its shares are always saved together in ONE transaction, so the database
 * never holds an expense whose shares are missing.
 * Call every method from a background thread (AppExecutors.runInBackground).
 */
public class ExpenseDao {

    private SplitDbHelper dbHelper;

    public ExpenseDao(SplitDbHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    /** Inserts the expense and all its shares. Returns the new expense id, or -1 if it failed. */
    public long insert(Expense expense, ArrayList<ExpenseShare> shares) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            long expenseId = db.insertOrThrow(Expenses.TABLE, null, toValues(expense));
            insertShares(db, expenseId, shares);
            db.setTransactionSuccessful();
            return expenseId;
        } catch (android.database.SQLException e) {
            return -1;
        } finally {
            db.endTransaction();
        }
    }

    /** Saves changes to an expense and replaces all its shares. */
    public boolean update(Expense expense, ArrayList<ExpenseShare> shares) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String[] args = {String.valueOf(expense.getId())};
        db.beginTransaction();
        try {
            db.update(Expenses.TABLE, toValues(expense), SplitContract.COL_ID + " = ?", args);
            db.delete(ExpenseShares.TABLE, ExpenseShares.COL_EXPENSE_ID + " = ?", args);
            insertShares(db, expense.getId(), shares);
            db.setTransactionSuccessful();
            return true;
        } catch (android.database.SQLException e) {
            return false;
        } finally {
            db.endTransaction();
        }
    }

    /** Deletes the expense; its shares go with it (ON DELETE CASCADE). */
    public boolean delete(long expenseId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        String[] args = {String.valueOf(expenseId)};
        return db.delete(Expenses.TABLE, SplitContract.COL_ID + " = ?", args) > 0;
    }

    /** Expenses of a group, newest first, each with the payer's name. */
    public ArrayList<Expense> getByGroup(long groupId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String sql = "SELECT e.*, m." + Members.COL_NAME + " AS payer_name"
                + " FROM " + Expenses.TABLE + " e"
                + " JOIN " + Members.TABLE + " m ON m." + SplitContract.COL_ID + " = e." + Expenses.COL_PAYER_ID
                + " WHERE e." + Expenses.COL_GROUP_ID + " = ?"
                + " ORDER BY e." + Expenses.COL_DATE + " DESC, e." + Expenses.COL_CREATED_AT + " DESC";
        Cursor cursor = db.rawQuery(sql, new String[]{String.valueOf(groupId)});
        ArrayList<Expense> expenses = new ArrayList<>();
        try {
            while (cursor.moveToNext()) {
                Expense expense = readExpense(cursor);
                expense.setPayerName(cursor.getString(cursor.getColumnIndexOrThrow("payer_name")));
                expenses.add(expense);
            }
        } finally {
            cursor.close();
        }
        return expenses;
    }

    /** One expense, or null. */
    public Expense getById(long expenseId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        String[] args = {String.valueOf(expenseId)};
        Cursor cursor = db.query(Expenses.TABLE, null, SplitContract.COL_ID + " = ?", args,
                null, null, null);
        try {
            if (cursor.moveToFirst()) {
                return readExpense(cursor);
            }
            return null;
        } finally {
            cursor.close();
        }
    }

    /** The shares of one expense. */
    public ArrayList<ExpenseShare> getShares(long expenseId) {
        String sql = "SELECT * FROM " + ExpenseShares.TABLE
                + " WHERE " + ExpenseShares.COL_EXPENSE_ID + " = ?";
        return readShares(sql, String.valueOf(expenseId));
    }

    /** Every share of every expense in a group (used to compute balances). */
    public ArrayList<ExpenseShare> getSharesForGroup(long groupId) {
        String sql = "SELECT s.* FROM " + ExpenseShares.TABLE + " s"
                + " JOIN " + Expenses.TABLE + " e ON e." + SplitContract.COL_ID + " = s." + ExpenseShares.COL_EXPENSE_ID
                + " WHERE e." + Expenses.COL_GROUP_ID + " = ?";
        return readShares(sql, String.valueOf(groupId));
    }

    private ArrayList<ExpenseShare> readShares(String sql, String arg) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery(sql, new String[]{arg});
        ArrayList<ExpenseShare> shares = new ArrayList<>();
        try {
            while (cursor.moveToNext()) {
                ExpenseShare share = new ExpenseShare();
                share.setExpenseId(cursor.getLong(cursor.getColumnIndexOrThrow(ExpenseShares.COL_EXPENSE_ID)));
                share.setMemberId(cursor.getLong(cursor.getColumnIndexOrThrow(ExpenseShares.COL_MEMBER_ID)));
                share.setShare(cursor.getLong(cursor.getColumnIndexOrThrow(ExpenseShares.COL_SHARE)));
                shares.add(share);
            }
        } finally {
            cursor.close();
        }
        return shares;
    }

    private void insertShares(SQLiteDatabase db, long expenseId, ArrayList<ExpenseShare> shares) {
        for (int i = 0; i < shares.size(); i++) {
            ExpenseShare share = shares.get(i);
            ContentValues values = new ContentValues();
            values.put(ExpenseShares.COL_EXPENSE_ID, expenseId);
            values.put(ExpenseShares.COL_MEMBER_ID, share.getMemberId());
            values.put(ExpenseShares.COL_SHARE, share.getShare());
            db.insertOrThrow(ExpenseShares.TABLE, null, values);
        }
    }

    private ContentValues toValues(Expense expense) {
        ContentValues values = new ContentValues();
        values.put(Expenses.COL_GROUP_ID, expense.getGroupId());
        values.put(Expenses.COL_PAYER_ID, expense.getPayerId());
        values.put(Expenses.COL_AMOUNT, expense.getAmount());
        values.put(Expenses.COL_DESCRIPTION, expense.getDescription());
        values.put(Expenses.COL_DATE, expense.getDate());
        values.put(Expenses.COL_SPLIT_MODE, expense.getSplitMode());
        if (expense.hasLocation()) {
            values.put(Expenses.COL_LAT, expense.getLat());
            values.put(Expenses.COL_LNG, expense.getLng());
            values.put(Expenses.COL_PLACE_NAME, expense.getPlaceName());
        } else {
            values.putNull(Expenses.COL_LAT);
            values.putNull(Expenses.COL_LNG);
            values.putNull(Expenses.COL_PLACE_NAME);
        }
        if (expense.getCreatedAt() == 0) {
            expense.setCreatedAt(System.currentTimeMillis());
        }
        values.put(Expenses.COL_CREATED_AT, expense.getCreatedAt());
        return values;
    }

    private Expense readExpense(Cursor cursor) {
        Expense expense = new Expense();
        expense.setId(cursor.getLong(cursor.getColumnIndexOrThrow(SplitContract.COL_ID)));
        expense.setGroupId(cursor.getLong(cursor.getColumnIndexOrThrow(Expenses.COL_GROUP_ID)));
        expense.setPayerId(cursor.getLong(cursor.getColumnIndexOrThrow(Expenses.COL_PAYER_ID)));
        expense.setAmount(cursor.getLong(cursor.getColumnIndexOrThrow(Expenses.COL_AMOUNT)));
        expense.setDescription(cursor.getString(cursor.getColumnIndexOrThrow(Expenses.COL_DESCRIPTION)));
        expense.setDate(cursor.getLong(cursor.getColumnIndexOrThrow(Expenses.COL_DATE)));
        expense.setSplitMode(cursor.getString(cursor.getColumnIndexOrThrow(Expenses.COL_SPLIT_MODE)));
        int latIndex = cursor.getColumnIndexOrThrow(Expenses.COL_LAT);
        if (cursor.isNull(latIndex)) {
            expense.setHasLocation(false);
        } else {
            expense.setHasLocation(true);
            expense.setLat(cursor.getDouble(latIndex));
            expense.setLng(cursor.getDouble(cursor.getColumnIndexOrThrow(Expenses.COL_LNG)));
            expense.setPlaceName(cursor.getString(cursor.getColumnIndexOrThrow(Expenses.COL_PLACE_NAME)));
        }
        expense.setCreatedAt(cursor.getLong(cursor.getColumnIndexOrThrow(Expenses.COL_CREATED_AT)));
        return expense;
    }
}
