package com.team.splitapp.ui.group;

import android.os.Bundle;
import android.view.ContextMenu;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.fragment.app.Fragment;

import com.team.splitapp.R;
import com.team.splitapp.data.SplitRepository;
import com.team.splitapp.model.Member;
import com.team.splitapp.ui.common.ConfirmDialogFragment;
import com.team.splitapp.util.AppExecutors;

import java.util.ArrayList;

/**
 * Members tab of {@link GroupActivity}. Owner: Mohammad.
 * Tap a member to rename; long-press to delete (blocked if the member is in an expense).
 */
public class MembersFragment extends Fragment implements ConfirmDialogFragment.Listener {

    private static final String TAG_MEMBER_DIALOG = "member_dialog";
    private static final String TAG_DELETE_MEMBER = "delete_member";

    private ListView listView;
    private MemberAdapter adapter;
    private ArrayList<Member> members = new ArrayList<>();
    private long groupId;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        // Inflate the Fragment's UI from XML and return it (Lecture 7).
        View view = inflater.inflate(R.layout.fragment_members, container, false);
        listView = view.findViewById(R.id.list);
        TextView textEmpty = view.findViewById(R.id.text_empty);
        // The empty text is shown automatically while the list has no rows.
        listView.setEmptyView(textEmpty);

        adapter = new MemberAdapter(requireContext(), members);
        listView.setAdapter(adapter);
        groupId = ((GroupActivity) getActivity()).getGroupId();

        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View v, int position, long id) {
                AddMemberDialogFragment.newInstance(groupId, members.get(position))
                        .show(getChildFragmentManager(), TAG_MEMBER_DIALOG);
            }
        });
        registerForContextMenu(listView);

        view.findViewById(R.id.button_add_member).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AddMemberDialogFragment.newInstance(groupId, null)
                        .show(getChildFragmentManager(), TAG_MEMBER_DIALOG);
            }
        });
        view.findViewById(R.id.button_import_contact).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // TODO(Mohammad, day 4): ACTION_PICK from contacts.
                Toast.makeText(getContext(), R.string.msg_coming_soon, Toast.LENGTH_SHORT).show();
            }
        });

        loadMembers();
        return view;
    }

    /** Also called by AddMemberDialogFragment after saving. */
    public void loadMembers() {
        final SplitRepository repository = SplitRepository.getInstance(requireContext());
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                final ArrayList<Member> loaded = repository.getMembers().getByGroup(groupId);
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAdded()) {
                            return;
                        }
                        members.clear();
                        members.addAll(loaded);
                        adapter.notifyDataSetChanged();
                    }
                });
            }
        });
    }

    // ---------------------------------------------------------------- long-press: delete

    @Override
    public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
        super.onCreateContextMenu(menu, v, menuInfo);
        AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) menuInfo;
        menu.setHeaderTitle(members.get(info.position).getName());
        requireActivity().getMenuInflater().inflate(R.menu.context_member, menu);
    }

    @Override
    public boolean onContextItemSelected(MenuItem item) {
        // Every visible fragment gets this call; only handle our own menu.
        if (!isVisible() || item.getItemId() != R.id.action_delete_member) {
            return super.onContextItemSelected(item);
        }
        AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) item.getMenuInfo();
        final Member member = members.get(info.position);
        final SplitRepository repository = SplitRepository.getInstance(requireContext());

        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                final boolean used = repository.getMembers().isUsed(member.getId());
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAdded()) {
                            return;
                        }
                        if (used) {
                            // A member with expenses or payments cannot be removed: balances would break.
                            Toast.makeText(getContext(), R.string.error_member_used, Toast.LENGTH_LONG).show();
                            return;
                        }
                        ConfirmDialogFragment.newInstance(
                                getString(R.string.confirm_delete_member_title),
                                getString(R.string.confirm_delete_member_message, member.getName()),
                                member.getId()).show(getChildFragmentManager(), TAG_DELETE_MEMBER);
                    }
                });
            }
        });
        return true;
    }

    @Override
    public void onConfirmed(String tag, final long memberId) {
        final SplitRepository repository = SplitRepository.getInstance(requireContext());
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                repository.getMembers().delete(memberId);
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isAdded()) {
                            loadMembers();
                        }
                    }
                });
            }
        });
    }
}
