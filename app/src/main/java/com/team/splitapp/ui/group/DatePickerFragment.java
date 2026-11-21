package com.team.splitapp.ui.group;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.os.Bundle;
import android.widget.DatePicker;

import androidx.fragment.app.DialogFragment;

import java.util.Calendar;

/**
 * Date picker shown from the add-expense form (Lecture 7: DialogFragment). Owner: Hassan.
 * The parent fragment (AddExpenseFragment) receives the picked date.
 */
public class DatePickerFragment extends DialogFragment implements DatePickerDialog.OnDateSetListener {

    private static final String ARG_TIME = "time";

    public static DatePickerFragment newInstance(long timeMillis) {
        Bundle args = new Bundle();
        args.putLong(ARG_TIME, timeMillis);
        DatePickerFragment fragment = new DatePickerFragment();
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(getArguments().getLong(ARG_TIME));
        DatePickerDialog dialog = new DatePickerDialog(requireContext(), this,
                calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH));
        // An expense cannot be in the future.
        dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        return dialog;
    }

    @Override
    public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
        if (getParentFragment() instanceof AddExpenseFragment) {
            ((AddExpenseFragment) getParentFragment()).onDatePicked(year, month, dayOfMonth);
        }
    }
}
