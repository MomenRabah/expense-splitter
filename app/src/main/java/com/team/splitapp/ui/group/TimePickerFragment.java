package com.team.splitapp.ui.group;

import android.app.Dialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.widget.TimePicker;

import androidx.fragment.app.DialogFragment;

import java.util.Calendar;

/**
 * Picks the reminder time on the Settle tab (Lecture 7: TimePickerDialog). Owner: Ahmed.
 * The parent fragment (SettleFragment) receives the picked time.
 */
public class TimePickerFragment extends DialogFragment implements TimePickerDialog.OnTimeSetListener {

    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        // Start one minute from now, which is also handy for test T10.
        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.MINUTE, 1);
        return new TimePickerDialog(requireContext(), this,
                calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE),
                DateFormat.is24HourFormat(requireContext()));
    }

    @Override
    public void onTimeSet(TimePicker view, int hourOfDay, int minute) {
        if (getParentFragment() instanceof SettleFragment) {
            ((SettleFragment) getParentFragment()).onReminderTimePicked(hourOfDay, minute);
        }
    }
}
