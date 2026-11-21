package com.team.splitapp.data;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.UriMatcher;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;

import com.team.splitapp.data.SplitContract.Expenses;
import com.team.splitapp.data.SplitContract.Groups;
import com.team.splitapp.data.SplitContract.Members;

/**
 * Exposes the app's data through a Content Provider (Lecture 9). Owner: Fadhlallah.
 * Read-only. Used by the CSV backup service; not exported to other apps.
 *
 *   content://com.team.splitapp.provider/groups          all groups
 *   content://com.team.splitapp.provider/groups/5        group 5
 *   content://com.team.splitapp.provider/groups/5/members   members of group 5
 *   content://com.team.splitapp.provider/groups/5/expenses  expenses of group 5 (with payer name)
 */
public class SplitProvider extends ContentProvider {

    public static final String AUTHORITY = "com.team.splitapp.provider";
    public static final Uri CONTENT_URI = Uri.parse("content://" + AUTHORITY);
    public static final Uri GROUPS_URI = Uri.parse("content://" + AUTHORITY + "/groups");

    private static final int GROUPS = 1;
    private static final int GROUP_ID = 2;
    private static final int GROUP_MEMBERS = 3;
    private static final int GROUP_EXPENSES = 4;

    private static final UriMatcher uriMatcher = new UriMatcher(UriMatcher.NO_MATCH);

    static {
        uriMatcher.addURI(AUTHORITY, "groups", GROUPS);
        uriMatcher.addURI(AUTHORITY, "groups/#", GROUP_ID);
        uriMatcher.addURI(AUTHORITY, "groups/#/members", GROUP_MEMBERS);
        uriMatcher.addURI(AUTHORITY, "groups/#/expenses", GROUP_EXPENSES);
    }

    private SplitDbHelper dbHelper;

    /** content://.../groups/5/members */
    public static Uri membersUri(long groupId) {
        return Uri.parse("content://" + AUTHORITY + "/groups/" + groupId + "/members");
    }

    /** content://.../groups/5/expenses */
    public static Uri expensesUri(long groupId) {
        return Uri.parse("content://" + AUTHORITY + "/groups/" + groupId + "/expenses");
    }

    @Override
    public boolean onCreate() {
        dbHelper = SplitDbHelper.getInstance(getContext());
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        switch (uriMatcher.match(uri)) {
            case GROUPS:
                return db.query(Groups.TABLE, projection, selection, selectionArgs, null, null,
                        sortOrder != null ? sortOrder : Groups.COL_CREATED_AT + " DESC");

            case GROUP_ID:
                return db.query(Groups.TABLE, projection, SplitContract.COL_ID + " = ?",
                        new String[]{uri.getLastPathSegment()}, null, null, null);

            case GROUP_MEMBERS:
                return db.query(Members.TABLE, projection, Members.COL_GROUP_ID + " = ?",
                        new String[]{groupIdOf(uri)}, null, null, SplitContract.COL_ID + " ASC");

            case GROUP_EXPENSES:
                String sql = "SELECT e.*, m." + Members.COL_NAME + " AS payer_name"
                        + " FROM " + Expenses.TABLE + " e"
                        + " JOIN " + Members.TABLE + " m ON m." + SplitContract.COL_ID + " = e." + Expenses.COL_PAYER_ID
                        + " WHERE e." + Expenses.COL_GROUP_ID + " = ?"
                        + " ORDER BY e." + Expenses.COL_DATE + " ASC";
                return db.rawQuery(sql, new String[]{groupIdOf(uri)});

            default:
                throw new IllegalArgumentException("Unknown URI: " + uri);
        }
    }

    /** "groups/5/members" -> "5" */
    private String groupIdOf(Uri uri) {
        return uri.getPathSegments().get(1);
    }

    @Override
    public String getType(Uri uri) {
        switch (uriMatcher.match(uri)) {
            case GROUPS:
                return "vnd.android.cursor.dir/vnd." + AUTHORITY + ".group";
            case GROUP_ID:
                return "vnd.android.cursor.item/vnd." + AUTHORITY + ".group";
            case GROUP_MEMBERS:
                return "vnd.android.cursor.dir/vnd." + AUTHORITY + ".member";
            case GROUP_EXPENSES:
                return "vnd.android.cursor.dir/vnd." + AUTHORITY + ".expense";
            default:
                return null;
        }
    }

    // Read-only provider: the app writes through the DAOs instead.

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("SplitProvider is read-only");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("SplitProvider is read-only");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("SplitProvider is read-only");
    }
}
