package com.team.splitapp.ui.group;

import android.Manifest;
import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.view.ContextMenu;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.team.splitapp.R;
import com.team.splitapp.data.SplitRepository;
import com.team.splitapp.model.Member;
import com.team.splitapp.ui.common.ConfirmDialogFragment;
import com.team.splitapp.util.AppExecutors;
import com.team.splitapp.util.Extras;

import java.util.ArrayList;

/**
 * Members tab of {@link GroupActivity}. Owner: Mohammad.
 * Tap a member to rename; long-press to delete (blocked if the member is in an expense).
 */
public class MembersFragment extends Fragment implements ConfirmDialogFragment.Listener {

    private static final String TAG_MEMBER_DIALOG = "member_dialog";
    private static final String TAG_DELETE_MEMBER = "delete_member";
    private static final int REQUEST_CONTACTS_PERMISSION = 400;
    private static final int REQUEST_PICK_CONTACT = 401;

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
                onImportContactClicked();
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

    // ---------------------------------------------------------------- import from contacts

    private void onImportContactClicked() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.READ_CONTACTS)
                == PackageManager.PERMISSION_GRANTED) {
            pickContact();
        } else {
            requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, REQUEST_CONTACTS_PERMISSION);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_CONTACTS_PERMISSION) {
            return;
        }
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            pickContact();
        } else {
            // T9: explain, and members can still be added by hand.
            Toast.makeText(getContext(), R.string.contacts_permission_denied, Toast.LENGTH_LONG).show();
        }
    }

    /** Implicit intent ACTION_PICK on the contacts provider (Lecture 5 + Lecture 9). */
    private void pickContact() {
        Intent intent = new Intent(Intent.ACTION_PICK, ContactsContract.Contacts.CONTENT_URI);
        // Resolve test: only start it if some app on the phone can handle it.
        if (intent.resolveActivity(requireActivity().getPackageManager()) != null) {
            startActivityForResult(intent, REQUEST_PICK_CONTACT);
        } else {
            Toast.makeText(getContext(), R.string.error_no_contacts_app, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_PICK_CONTACT || resultCode != Activity.RESULT_OK
                || data == null || data.getData() == null) {
            return;
        }
        final Uri contactUri = data.getData();
        final ContentResolver resolver = requireContext().getContentResolver();
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                final Member member = readContact(resolver, contactUri);
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAdded()) {
                            return;
                        }
                        if (member == null) {
                            Toast.makeText(getContext(), R.string.error_generic, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        // Let the user check the name before saving; the dialog also checks duplicates.
                        AddMemberDialogFragment.newInstance(groupId, member)
                                .show(getChildFragmentManager(), TAG_MEMBER_DIALOG);
                    }
                });
            }
        });
    }

    /** Reads name and first phone number of the picked contact with the ContentResolver. */
    private Member readContact(ContentResolver resolver, Uri contactUri) {
        String[] projection = {
                ContactsContract.Contacts._ID,
                ContactsContract.Contacts.DISPLAY_NAME,
                ContactsContract.Contacts.HAS_PHONE_NUMBER
        };
        String contactId;
        String name;
        boolean hasPhone;
        Cursor cursor = resolver.query(contactUri, projection, null, null, null);
        if (cursor == null) {
            return null;
        }
        try {
            if (!cursor.moveToFirst()) {
                return null;
            }
            contactId = cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.Contacts._ID));
            name = cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.Contacts.DISPLAY_NAME));
            hasPhone = cursor.getInt(cursor.getColumnIndexOrThrow(ContactsContract.Contacts.HAS_PHONE_NUMBER)) > 0;
        } finally {
            cursor.close();
        }

        String phone = null;
        if (hasPhone) {
            Cursor phones = resolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    new String[]{ContactsContract.CommonDataKinds.Phone.NUMBER},
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID + " = ?",
                    new String[]{contactId}, null);
            if (phones != null) {
                try {
                    if (phones.moveToFirst()) {
                        phone = phones.getString(0);
                    }
                } finally {
                    phones.close();
                }
            }
        }

        Member member = new Member();
        member.setId(Extras.NO_ID); // new member, fields filled in
        member.setGroupId(groupId);
        member.setName(name == null ? "" : name);
        member.setPhone(phone);
        return member;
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
