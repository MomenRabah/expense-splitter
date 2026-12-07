package com.team.splitapp.ui.group;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.team.splitapp.R;
import com.team.splitapp.data.SplitRepository;
import com.team.splitapp.location.TripPlacesActivity;
import com.team.splitapp.notify.BackupService;
import com.team.splitapp.notify.NotificationHelper;
import com.team.splitapp.model.Group;
import com.team.splitapp.util.AppExecutors;
import com.team.splitapp.util.Extras;

/**
 * One group. A row of four tab buttons at the bottom swaps the Fragment shown in
 * {@code fragment_container} using a FragmentTransaction (Lecture 7 part 2, dynamic fragments).
 * The action bar has an Up arrow and an "Add expense" menu item (Lecture 2, menus).
 */
public class GroupActivity extends AppCompatActivity implements View.OnClickListener {

    private static final int TAB_EXPENSES = 0;
    private static final int TAB_BALANCES = 1;
    private static final int TAB_SETTLE = 2;
    private static final int TAB_MEMBERS = 3;

    /** Key used to remember the selected tab across rotation (onSaveInstanceState). */
    private static final String KEY_SELECTED_TAB = "selected_tab";

    private static final String BACK_STACK_ADD_EXPENSE = "add_expense";
    private static final String BACK_STACK_EDIT_EXPENSE = "edit_expense";
    private static final String BACK_STACK_HISTORY = "history";

    private long groupId;
    private String groupName = "";
    private int selectedTab = TAB_EXPENSES;
    private Button[] tabButtons;

    private View backupBar;
    private TextView textBackupProgress;
    private ProgressBar progressBackup;

    /**
     * Dynamic receiver for the export progress sent by BackupService (Lecture 10-11).
     * Registered in onStart and unregistered in onStop, so it only works while this screen
     * is visible. onReceive runs on the UI thread, so it can change the views directly.
     */
    private BroadcastReceiver backupReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent.getLongExtra(Extras.GROUP_ID, Extras.NO_ID) != groupId) {
                return; // progress of another group's export
            }
            if (intent.getBooleanExtra(BackupService.EXTRA_FINISHED, false)) {
                backupBar.setVisibility(View.GONE);
                boolean success = intent.getBooleanExtra(BackupService.EXTRA_SUCCESS, false);
                Toast.makeText(GroupActivity.this,
                        success ? R.string.backup_done_title : R.string.backup_failed_title,
                        Toast.LENGTH_SHORT).show();
            } else {
                int done = intent.getIntExtra(BackupService.EXTRA_DONE, 0);
                int total = intent.getIntExtra(BackupService.EXTRA_TOTAL, 0);
                showBackupProgress(done, total);
            }
        }
    };

    /** Explicit intent (Lecture 5) carrying the group id as an extra. */
    public static Intent newIntent(Context context, long groupId) {
        Intent intent = new Intent(context, GroupActivity.class);
        intent.putExtra(Extras.GROUP_ID, groupId);
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        groupId = getIntent().getLongExtra(Extras.GROUP_ID, Extras.NO_ID);
        if (groupId == Extras.NO_ID) {
            // Opened without a group: nothing to show. Never crash on a bad intent.
            Toast.makeText(this, R.string.error_no_group, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        setContentView(R.layout.activity_group);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        tabButtons = new Button[]{
                findViewById(R.id.tab_expenses),
                findViewById(R.id.tab_balances),
                findViewById(R.id.tab_settle),
                findViewById(R.id.tab_members)
        };
        for (Button button : tabButtons) {
            button.setOnClickListener(this);
        }

        backupBar = findViewById(R.id.backup_bar);
        textBackupProgress = findViewById(R.id.text_backup_progress);
        progressBackup = findViewById(R.id.progress_backup);

        // When the add-expense form opens or closes, update the title and the menu.
        getSupportFragmentManager().addOnBackStackChangedListener(new FragmentManager.OnBackStackChangedListener() {
            @Override
            public void onBackStackChanged() {
                updateTitle();
                updateTabBarVisibility();
                invalidateOptionsMenu();
            }
        });

        if (savedInstanceState == null) {
            // First launch: add the first tab.
            showTab(TAB_EXPENSES);
        } else {
            // After rotation the FragmentManager re-creates the visible fragment by itself,
            // so we only restore which button is highlighted.
            selectedTab = savedInstanceState.getInt(KEY_SELECTED_TAB, TAB_EXPENSES);
            updateTabButtons();
        }
        updateTabBarVisibility();
        loadGroupName();
    }

    /** Listen for export progress only while the screen is visible. */
    @Override
    protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(BackupService.ACTION_PROGRESS);
        // Only our own app sends this broadcast, so other apps may not send to the receiver.
        ContextCompat.registerReceiver(this, backupReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    @Override
    protected void onStop() {
        super.onStop();
        unregisterReceiver(backupReceiver);
    }

    /** Shows the export bar: "Exporting… 12 of 40 expenses written" and the bar at 12/40. */
    private void showBackupProgress(int done, int total) {
        backupBar.setVisibility(View.VISIBLE);
        progressBackup.setMax(total);
        // Slide smoothly from the old value to the new one (Android 7+, our minSdk).
        // At 0 (a new export) jump straight back to empty instead of sliding down.
        progressBackup.setProgress(done, done > 0);
        textBackupProgress.setText(getString(R.string.backup_progress_text, done, total));
    }

    /**
     * The form and history screens get the whole screen (important in landscape);
     * Back returns to the tabs.
     */
    private void updateTabBarVisibility() {
        findViewById(R.id.tab_bar).setVisibility(isOverlayOpen() ? View.GONE : View.VISIBLE);
    }

    private void loadGroupName() {
        final SplitRepository repository = SplitRepository.getInstance(this);
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                final Group group = repository.getGroups().getById(groupId);
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (group == null) {
                            // The group was deleted: nothing to show.
                            Toast.makeText(GroupActivity.this, R.string.error_no_group, Toast.LENGTH_SHORT).show();
                            finish();
                            return;
                        }
                        groupName = group.getName();
                        updateTitle();
                    }
                });
            }
        });
    }

    /** True while a screen opened on top of the tabs (expense form or history) is showing. */
    private boolean isOverlayOpen() {
        return getSupportFragmentManager().getBackStackEntryCount() > 0;
    }

    private void updateTitle() {
        if (isOverlayOpen()) {
            String name = getSupportFragmentManager().getBackStackEntryAt(0).getName();
            if (BACK_STACK_EDIT_EXPENSE.equals(name)) {
                setTitle(R.string.title_edit_expense);
            } else if (BACK_STACK_HISTORY.equals(name)) {
                setTitle(R.string.title_history);
            } else {
                setTitle(R.string.title_add_expense);
            }
        } else {
            setTitle(groupName);
        }
    }

    /** Opens a fragment on top of the tabs; Back returns to the tabs (Lecture 7 back stack). */
    private void openOverlay(Fragment fragment, String name) {
        FragmentManager manager = getSupportFragmentManager();
        if (isOverlayOpen()) {
            manager.popBackStackImmediate(); // only one screen on top at a time
        }
        FragmentTransaction transaction = manager.beginTransaction();
        transaction.replace(R.id.fragment_container, fragment);
        transaction.addToBackStack(name);
        transaction.commit();
    }

    /**
     * Opens the expense form on top of the tabs; Back returns to the tabs (Lecture 7).
     * Pass Extras.NO_ID to add a new expense, or an expense id to edit it.
     */
    public void openExpenseForm(long expenseId) {
        openOverlay(AddExpenseFragment.newInstance(expenseId),
                expenseId == Extras.NO_ID ? BACK_STACK_ADD_EXPENSE : BACK_STACK_EDIT_EXPENSE);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_SELECTED_TAB, selectedTab);
    }

    /** Fragments call this to know which group to load. */
    public long getGroupId() {
        return groupId;
    }

    @Override
    public void onClick(View v) {
        int id = v.getId();
        int tab;
        if (id == R.id.tab_balances) {
            tab = TAB_BALANCES;
        } else if (id == R.id.tab_settle) {
            tab = TAB_SETTLE;
        } else if (id == R.id.tab_members) {
            tab = TAB_MEMBERS;
        } else {
            tab = TAB_EXPENSES;
        }
        if (isOverlayOpen()) {
            // Leave the form/history first, then show the chosen tab.
            getSupportFragmentManager().popBackStackImmediate();
            showTab(tab);
        } else if (tab != selectedTab) {
            showTab(tab);
        }
    }

    private void showTab(int tab) {
        Fragment fragment;
        if (tab == TAB_BALANCES) {
            fragment = new BalancesFragment();
        } else if (tab == TAB_SETTLE) {
            fragment = new SettleFragment();
        } else if (tab == TAB_MEMBERS) {
            fragment = new MembersFragment();
        } else {
            fragment = new ExpensesFragment();
        }

        FragmentManager manager = getSupportFragmentManager();
        FragmentTransaction transaction = manager.beginTransaction();
        transaction.replace(R.id.fragment_container, fragment);
        // No addToBackStack: Back leaves the group instead of stepping through tabs.
        transaction.commit();

        selectedTab = tab;
        updateTabButtons();
    }

    /** The selected tab is bold in the primary colour; the others are grey. */
    private void updateTabButtons() {
        int selectedColor = ContextCompat.getColor(this, R.color.tab_selected);
        int otherColor = ContextCompat.getColor(this, R.color.tab_unselected);
        for (int i = 0; i < tabButtons.length; i++) {
            boolean selected = i == selectedTab;
            tabButtons[i].setTextColor(selected ? selectedColor : otherColor);
            tabButtons[i].setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
            tabButtons[i].setSelected(selected);
        }
        // "Add expense" is only shown on the Expenses tab (see onPrepareOptionsMenu).
        invalidateOptionsMenu();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_group, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem addExpense = menu.findItem(R.id.action_add_expense);
        if (addExpense != null) {
            addExpense.setVisible(selectedTab == TAB_EXPENSES && !isOverlayOpen());
        }
        MenuItem history = menu.findItem(R.id.action_history);
        if (history != null) {
            history.setVisible(!isOverlayOpen());
        }
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == android.R.id.home) {
            if (isOverlayOpen()) {
                getSupportFragmentManager().popBackStack(); // Up from form/history: back to the tabs
            } else {
                finish(); // Up from the tabs: back to the groups list
            }
            return true;
        } else if (id == R.id.action_add_expense) {
            openExpenseForm(Extras.NO_ID);
            return true;
        } else if (id == R.id.action_history) {
            openOverlay(new HistoryFragment(), BACK_STACK_HISTORY);
            return true;
        } else if (id == R.id.action_trip_map) {
            // Explicit intent with the group id (Lecture 5).
            startActivity(TripPlacesActivity.newIntent(this, groupId));
            return true;
        } else if (id == R.id.action_export_csv) {
            // Started service: works on its own thread, sends progress to the bar above
            // the tabs, and shows a notification with the file's location when done.
            NotificationHelper.requestPermission(this);
            showBackupProgress(0, 0);
            startService(BackupService.newIntent(this, groupId));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
