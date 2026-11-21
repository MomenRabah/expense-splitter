package com.team.splitapp.ui.common;

import android.app.Dialog;
import android.content.DialogInterface;
import android.os.Bundle;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.team.splitapp.R;

/**
 * A "Are you sure?" dialog used before deleting anything.
 *
 * The screen that shows it must implement {@link Listener}. Use the tag to tell
 * different confirmations apart, and itemId to know what to delete:
 *
 *   ConfirmDialogFragment.newInstance(title, message, groupId)
 *           .show(getSupportFragmentManager(), "delete_group");
 */
public class ConfirmDialogFragment extends DialogFragment {

    /** Implemented by the Activity or parent Fragment that shows this dialog. */
    public interface Listener {
        void onConfirmed(String tag, long itemId);
    }

    private static final String ARG_TITLE = "title";
    private static final String ARG_MESSAGE = "message";
    private static final String ARG_ITEM_ID = "item_id";
    private static final String ARG_POSITIVE = "positive";

    /** Confirmation whose OK button says "Delete". */
    public static ConfirmDialogFragment newInstance(String title, String message, long itemId) {
        return newInstance(title, message, itemId, null);
    }

    /** Confirmation with a custom OK button text (for example "Mark paid"). */
    public static ConfirmDialogFragment newInstance(String title, String message, long itemId,
                                                    String positiveText) {
        Bundle args = new Bundle();
        args.putString(ARG_POSITIVE, positiveText);
        args.putString(ARG_TITLE, title);
        args.putString(ARG_MESSAGE, message);
        args.putLong(ARG_ITEM_ID, itemId);
        ConfirmDialogFragment dialog = new ConfirmDialogFragment();
        dialog.setArguments(args);
        return dialog;
    }

    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        Bundle args = getArguments();
        final long itemId = args.getLong(ARG_ITEM_ID);

        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle(args.getString(ARG_TITLE));
        builder.setMessage(args.getString(ARG_MESSAGE));
        builder.setNegativeButton(R.string.action_cancel, null);
        String positiveText = args.getString(ARG_POSITIVE);
        if (positiveText == null) {
            positiveText = getString(R.string.action_delete);
        }
        builder.setPositiveButton(positiveText, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                Listener listener = findListener();
                if (listener != null) {
                    listener.onConfirmed(getTag(), itemId);
                }
            }
        });
        return builder.create();
    }

    /** The parent fragment if it listens, otherwise the activity. */
    private Listener findListener() {
        if (getParentFragment() instanceof Listener) {
            return (Listener) getParentFragment();
        }
        if (getActivity() instanceof Listener) {
            return (Listener) getActivity();
        }
        return null;
    }
}
