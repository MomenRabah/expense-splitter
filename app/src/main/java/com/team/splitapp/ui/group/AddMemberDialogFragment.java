package com.team.splitapp.ui.group;

import android.app.Dialog;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.team.splitapp.R;
import com.team.splitapp.data.SplitRepository;
import com.team.splitapp.model.Member;
import com.team.splitapp.util.AppExecutors;
import com.team.splitapp.util.Extras;

/**
 * Dialog to add a member or rename one. Owner: Mohammad.
 * Shown by MembersFragment with getChildFragmentManager(); the result goes back to it.
 * Validation: name required, and unique inside the group (ignoring case).
 */
public class AddMemberDialogFragment extends DialogFragment {

    private static final String ARG_GROUP_ID = "group_id";
    private static final String ARG_MEMBER_ID = "member_id";
    private static final String ARG_NAME = "name";
    private static final String ARG_PHONE = "phone";

    private EditText editName;
    private EditText editPhone;

    /**
     * member == null adds a new member; a member with an id is renamed;
     * a member with id Extras.NO_ID is a new member with the fields filled in (contact import).
     */
    public static AddMemberDialogFragment newInstance(long groupId, Member member) {
        Bundle args = new Bundle();
        args.putLong(ARG_GROUP_ID, groupId);
        if (member == null) {
            args.putLong(ARG_MEMBER_ID, Extras.NO_ID);
        } else {
            args.putLong(ARG_MEMBER_ID, member.getId());
            args.putString(ARG_NAME, member.getName());
            args.putString(ARG_PHONE, member.getPhone());
        }
        AddMemberDialogFragment dialog = new AddMemberDialogFragment();
        dialog.setArguments(args);
        return dialog;
    }

    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        View view = getLayoutInflater().inflate(R.layout.dialog_add_member, null);
        editName = view.findViewById(R.id.edit_member_name);
        editPhone = view.findViewById(R.id.edit_member_phone);

        boolean renaming = getMemberId() != Extras.NO_ID;
        boolean prefilled = getArguments().getString(ARG_NAME) != null;
        // Fill the fields only the first time; after rotation the EditTexts restore themselves.
        if (prefilled && savedInstanceState == null) {
            editName.setText(getArguments().getString(ARG_NAME));
            editPhone.setText(getArguments().getString(ARG_PHONE));
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle(renaming ? R.string.title_edit_member : R.string.action_add_member);
        builder.setView(view);
        builder.setNegativeButton(R.string.action_cancel, null);
        builder.setPositiveButton(R.string.action_save, null); // click handled in onStart
        return builder.create();
    }

    @Override
    public void onStart() {
        super.onStart();
        AlertDialog dialog = (AlertDialog) getDialog();
        if (dialog != null) {
            Button save = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            save.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    onSaveClicked();
                }
            });
        }
    }

    private void onSaveClicked() {
        final String name = editName.getText().toString().trim();
        if (name.length() == 0) {
            editName.setError(getString(R.string.error_required));
            return;
        }
        String phone = editPhone.getText().toString().trim();

        final Member member = new Member();
        member.setId(getMemberId());
        member.setGroupId(getArguments().getLong(ARG_GROUP_ID));
        member.setName(name);
        member.setPhone(phone.length() == 0 ? null : phone);

        final SplitRepository repository = SplitRepository.getInstance(requireContext());
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                // Duplicate check first, so we can show a clear error on the field.
                final boolean duplicate = repository.getMembers()
                        .nameExists(member.getGroupId(), name, member.getId());
                boolean saved = false;
                if (!duplicate) {
                    if (member.getId() == Extras.NO_ID) {
                        saved = repository.getMembers().insert(member) != -1;
                    } else {
                        saved = repository.getMembers().update(member);
                    }
                }
                final boolean ok = saved;
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAdded()) {
                            return;
                        }
                        if (duplicate) {
                            editName.setError(getString(R.string.error_duplicate_member));
                            return;
                        }
                        if (!ok) {
                            Toast.makeText(requireContext(), R.string.error_generic, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (getParentFragment() instanceof MembersFragment) {
                            ((MembersFragment) getParentFragment()).loadMembers();
                        }
                        dismiss();
                    }
                });
            }
        });
    }

    private long getMemberId() {
        return getArguments().getLong(ARG_MEMBER_ID, Extras.NO_ID);
    }
}
