package com.team.splitapp.ui.main;

import android.app.Dialog;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.team.splitapp.R;
import com.team.splitapp.data.SplitRepository;
import com.team.splitapp.model.Group;
import com.team.splitapp.util.AppExecutors;
import com.team.splitapp.util.Extras;

/**
 * Dialog to create a new group or edit an existing one. Owner: Mohammad.
 * The activity that shows it must implement {@link Listener}.
 */
public class CreateGroupDialogFragment extends DialogFragment {

    public interface Listener {
        void onGroupSaved();
    }

    private static final String ARG_GROUP_ID = "group_id";
    private static final String ARG_NAME = "name";
    private static final String ARG_TYPE = "type";

    private EditText editName;
    private Spinner spinnerType;

    /** Pass null to create a new group, or a group to edit it. */
    public static CreateGroupDialogFragment newInstance(Group group) {
        Bundle args = new Bundle();
        if (group == null) {
            args.putLong(ARG_GROUP_ID, Extras.NO_ID);
        } else {
            args.putLong(ARG_GROUP_ID, group.getId());
            args.putString(ARG_NAME, group.getName());
            args.putString(ARG_TYPE, group.getType());
        }
        CreateGroupDialogFragment dialog = new CreateGroupDialogFragment();
        dialog.setArguments(args);
        return dialog;
    }

    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        View view = getLayoutInflater().inflate(R.layout.dialog_create_group, null);
        editName = view.findViewById(R.id.edit_group_name);
        spinnerType = view.findViewById(R.id.spinner_group_type);

        boolean editing = getGroupId() != Extras.NO_ID;
        // Only fill the fields the first time; after rotation the views restore what was typed.
        if (editing && savedInstanceState == null) {
            editName.setText(getArguments().getString(ARG_NAME));
            spinnerType.setSelection(typePosition(getArguments().getString(ARG_TYPE)));
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle(editing ? R.string.title_edit_group : R.string.action_add_group);
        builder.setView(view);
        builder.setNegativeButton(R.string.action_cancel, null);
        // The click is set in onStart, so the dialog stays open when the input is wrong.
        builder.setPositiveButton(R.string.action_save, null);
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
        String name = editName.getText().toString().trim();
        if (name.length() == 0) {
            editName.setError(getString(R.string.error_required));
            return;
        }
        String[] typeValues = getResources().getStringArray(R.array.group_type_values);

        final Group group = new Group();
        group.setId(getGroupId());
        group.setName(name);
        group.setType(typeValues[spinnerType.getSelectedItemPosition()]);
        group.setCurrency("SAR");

        final SplitRepository repository = SplitRepository.getInstance(requireContext());
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                final boolean ok;
                if (group.getId() == Extras.NO_ID) {
                    ok = repository.getGroups().insert(group) != -1;
                } else {
                    ok = repository.getGroups().update(group);
                }
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAdded()) {
                            return;
                        }
                        if (!ok) {
                            Toast.makeText(requireContext(), R.string.error_generic, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        if (getActivity() instanceof Listener) {
                            ((Listener) getActivity()).onGroupSaved();
                        }
                        dismiss();
                    }
                });
            }
        });
    }

    private long getGroupId() {
        return getArguments().getLong(ARG_GROUP_ID, Extras.NO_ID);
    }

    private int typePosition(String type) {
        String[] values = getResources().getStringArray(R.array.group_type_values);
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(type)) {
                return i;
            }
        }
        return 0;
    }
}
