package com.team.splitapp.ui.main;

import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import android.view.ContextMenu;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.team.splitapp.R;
import com.team.splitapp.data.DemoData;
import com.team.splitapp.data.SplitRepository;
import com.team.splitapp.model.Group;
import com.team.splitapp.notify.NotificationHelper;
import com.team.splitapp.ui.common.ConfirmDialogFragment;
import com.team.splitapp.ui.group.GroupActivity;
import com.team.splitapp.util.AppExecutors;

import java.util.ArrayList;

/**
 * Launcher screen: the list of groups. Owner: Mohammad.
 * Tap a group to open it; long-press for Edit / Archive / Delete.
 */
public class MainActivity extends AppCompatActivity
        implements CreateGroupDialogFragment.Listener, ConfirmDialogFragment.Listener {

    private static final String KEY_SHOW_ARCHIVED = "show_archived";
    private static final String TAG_DELETE_GROUP = "delete_group";
    private static final String TAG_GROUP_DIALOG = "group_dialog";

    private ListView listView;
    private GroupAdapter adapter;
    private ArrayList<Group> groups = new ArrayList<>();
    private boolean showArchived = false;
    private SplitRepository repository;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        repository = SplitRepository.getInstance(this);

        if (savedInstanceState != null) {
            showArchived = savedInstanceState.getBoolean(KEY_SHOW_ARCHIVED, false);
        }

        // Notifications (Ahmed): the channel must exist before any reminder is shown,
        // and Android 13+ asks the user once for permission.
        NotificationHelper.createChannel(this);
        if (savedInstanceState == null) {
            NotificationHelper.requestPermission(this);
        }

        listView = findViewById(R.id.list);
        TextView textEmpty = findViewById(R.id.text_empty);
        listView.setEmptyView(textEmpty);
        adapter = new GroupAdapter(this, groups);
        listView.setAdapter(adapter);

        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Group group = groups.get(position);
                startActivity(GroupActivity.newIntent(MainActivity.this, group.getId()));
            }
        });
        // Long-press shows the context menu (Edit / Archive / Delete).
        registerForContextMenu(listView);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Reload every time we come back: member counts may have changed inside a group.
        loadGroups();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(KEY_SHOW_ARCHIVED, showArchived);
    }

    private void loadGroups() {
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                final ArrayList<Group> loaded = repository.getGroups().getAll(showArchived);
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        groups.clear();
                        groups.addAll(loaded);
                        adapter.notifyDataSetChanged();
                    }
                });
            }
        });
    }

    // ---------------------------------------------------------------- options menu

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        menu.findItem(R.id.action_show_archived).setChecked(showArchived);
        // Demo data is only offered in debug builds, never in the submitted release APK.
        boolean debuggable = (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        menu.findItem(R.id.action_load_demo).setVisible(debuggable);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_add_group) {
            CreateGroupDialogFragment.newInstance(null).show(getSupportFragmentManager(), TAG_GROUP_DIALOG);
            return true;
        } else if (id == R.id.action_show_archived) {
            showArchived = !item.isChecked();
            item.setChecked(showArchived);
            loadGroups();
            return true;
        } else if (id == R.id.action_load_demo) {
            AppExecutors.runInBackground(new Runnable() {
                @Override
                public void run() {
                    DemoData.insert(repository);
                    AppExecutors.runOnMainThread(new Runnable() {
                        @Override
                        public void run() {
                            loadGroups();
                        }
                    });
                }
            });
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    // ---------------------------------------------------------------- context menu (long-press)

    @Override
    public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
        super.onCreateContextMenu(menu, v, menuInfo);
        getMenuInflater().inflate(R.menu.context_group, menu);
        AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) menuInfo;
        Group group = groups.get(info.position);
        menu.setHeaderTitle(group.getName());
        menu.findItem(R.id.action_archive).setTitle(
                group.isArchived() ? R.string.action_unarchive : R.string.action_archive);
    }

    @Override
    public boolean onContextItemSelected(MenuItem item) {
        AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) item.getMenuInfo();
        final Group group = groups.get(info.position);
        int id = item.getItemId();

        if (id == R.id.action_edit) {
            CreateGroupDialogFragment.newInstance(group).show(getSupportFragmentManager(), TAG_GROUP_DIALOG);
            return true;
        } else if (id == R.id.action_archive) {
            AppExecutors.runInBackground(new Runnable() {
                @Override
                public void run() {
                    repository.getGroups().setArchived(group.getId(), !group.isArchived());
                    AppExecutors.runOnMainThread(new Runnable() {
                        @Override
                        public void run() {
                            loadGroups();
                        }
                    });
                }
            });
            return true;
        } else if (id == R.id.action_delete) {
            ConfirmDialogFragment.newInstance(
                    getString(R.string.confirm_delete_group_title),
                    getString(R.string.confirm_delete_group_message, group.getName()),
                    group.getId()).show(getSupportFragmentManager(), TAG_DELETE_GROUP);
            return true;
        }
        return super.onContextItemSelected(item);
    }

    // ---------------------------------------------------------------- dialog callbacks

    @Override
    public void onGroupSaved() {
        loadGroups();
    }

    @Override
    public void onConfirmed(String tag, final long itemId) {
        if (!TAG_DELETE_GROUP.equals(tag)) {
            return;
        }
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                repository.getGroups().delete(itemId);
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(MainActivity.this, R.string.msg_group_deleted, Toast.LENGTH_SHORT).show();
                        loadGroups();
                    }
                });
            }
        });
    }
}
