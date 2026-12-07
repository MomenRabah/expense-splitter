package com.team.splitapp.ui.group;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.fragment.app.Fragment;

import com.team.splitapp.R;
import com.team.splitapp.data.SplitContract;
import com.team.splitapp.data.SplitRepository;
import com.team.splitapp.location.LocationHelper;
import com.team.splitapp.location.MapIntents;
import com.team.splitapp.location.PlaceSearchActivity;
import com.team.splitapp.logic.BalanceCalculator;
import com.team.splitapp.logic.Money;
import com.team.splitapp.model.Expense;
import com.team.splitapp.model.ExpenseShare;
import com.team.splitapp.model.Member;
import com.team.splitapp.util.AppExecutors;
import com.team.splitapp.util.Extras;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;

/**
 * Add-expense form.
 * Shown inside GroupActivity with a FragmentTransaction that is added to the back stack,
 * so the Back button returns to the tabs.
 */
public class AddExpenseFragment extends Fragment {

    private static final String ARG_EXPENSE_ID = "expense_id";
    private static final int REQUEST_PICK_PLACE = 300;

    // Keys for onSaveInstanceState: the half-typed form survives rotation and
    // "Don't keep activities". Description and amount restore themselves (they have ids).
    private static final String KEY_DATE = "date";
    private static final String KEY_HAS_LOCATION = "has_location";
    private static final String KEY_LAT = "lat";
    private static final String KEY_LNG = "lng";
    private static final String KEY_PLACE_NAME = "place_name";
    private static final String KEY_CREATED_AT = "created_at";
    private static final String KEY_PAYER_POSITION = "payer_position";
    private static final String KEY_CHECKED = "checked";
    private static final String KEY_SHARES = "shares";

    /** expenseId = Extras.NO_ID for a new expense, or the id of the expense to edit. */
    public static AddExpenseFragment newInstance(long expenseId) {
        Bundle args = new Bundle();
        args.putLong(ARG_EXPENSE_ID, expenseId);
        AddExpenseFragment fragment = new AddExpenseFragment();
        fragment.setArguments(args);
        return fragment;
    }

    private EditText editDescription;
    private EditText editAmount;
    private Spinner spinnerPayer;
    private Button buttonDate;
    private RadioGroup radioSplitMode;
    private LinearLayout containerParticipants;
    private TextView textLocation;

    private long groupId;
    private long expenseId = Extras.NO_ID;
    /** created_at of the expense being edited (0 when adding), kept when saving. */
    private long editingCreatedAt = 0;
    /** The saved form after rotation; applied once the members are loaded again. */
    private Bundle restoredState;
    private ArrayList<Member> members = new ArrayList<>();
    /** One CheckBox and one share EditText per member, in the same order as members. */
    private ArrayList<CheckBox> participantChecks = new ArrayList<>();
    private ArrayList<EditText> participantShares = new ArrayList<>();

    private long selectedDate = System.currentTimeMillis();
    private boolean hasLocation = false;
    private double lat;
    private double lng;
    private String placeName;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_add_expense, container, false);
        groupId = ((GroupActivity) getActivity()).getGroupId();
        if (getArguments() != null) {
            expenseId = getArguments().getLong(ARG_EXPENSE_ID, Extras.NO_ID);
        }

        editDescription = view.findViewById(R.id.edit_description);
        editAmount = view.findViewById(R.id.edit_amount);
        spinnerPayer = view.findViewById(R.id.spinner_payer);
        buttonDate = view.findViewById(R.id.button_date);
        radioSplitMode = view.findViewById(R.id.radio_split_mode);
        containerParticipants = view.findViewById(R.id.container_participants);
        textLocation = view.findViewById(R.id.text_location);

        buttonDate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DatePickerFragment.newInstance(selectedDate).show(getChildFragmentManager(), "date_picker");
            }
        });

        radioSplitMode.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(RadioGroup group, int checkedId) {
                updateShareFieldsVisibility();
            }
        });

        view.findViewById(R.id.button_use_location).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onUseMyLocationClicked();
            }
        });

        view.findViewById(R.id.button_search_place).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Sub-activity for a result (Lecture 5); the answer arrives in onActivityResult.
                startActivityForResult(
                        PlaceSearchActivity.newIntent(requireContext(), hasLocation ? placeName : null),
                        REQUEST_PICK_PLACE);
            }
        });

        // Tap the place name to see it in the phone's maps app (geo: intent).
        textLocation.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (hasLocation) {
                    MapIntents.openPlace(requireActivity(), lat, lng, placeName);
                }
            }
        });

        view.findViewById(R.id.button_save).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onSaveClicked();
            }
        });

        if (savedInstanceState != null) {
            restoredState = savedInstanceState;
            selectedDate = savedInstanceState.getLong(KEY_DATE, selectedDate);
            hasLocation = savedInstanceState.getBoolean(KEY_HAS_LOCATION, false);
            lat = savedInstanceState.getDouble(KEY_LAT);
            lng = savedInstanceState.getDouble(KEY_LNG);
            placeName = savedInstanceState.getString(KEY_PLACE_NAME);
            editingCreatedAt = savedInstanceState.getLong(KEY_CREATED_AT, 0);
            if (hasLocation) {
                textLocation.setText(placeName);
            }
        }
        showDate();
        loadMembers();
        return view;
    }

    // ---------------------------------------------------------------- members, payer, participants

    private void loadMembers() {
        final SplitRepository repository = SplitRepository.getInstance(requireContext());
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                final ArrayList<Member> loaded = repository.getMembers().getByGroup(groupId);
                // When editing, also load the expense and its shares to fill in the form.
                Expense expense = null;
                ArrayList<ExpenseShare> shares = null;
                if (expenseId != Extras.NO_ID) {
                    expense = repository.getExpenses().getById(expenseId);
                    shares = repository.getExpenses().getShares(expenseId);
                }
                final Expense loadedExpense = expense;
                final ArrayList<ExpenseShare> loadedShares = shares;
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAdded()) {
                            return;
                        }
                        onMembersLoaded(loaded);
                        if (restoredState != null) {
                            // After rotation: put back what the user had typed, not the saved expense.
                            applyRestoredState(restoredState);
                        } else if (loadedExpense != null) {
                            fillForm(loadedExpense, loadedShares);
                        }
                    }
                });
            }
        });
    }

    private void onMembersLoaded(ArrayList<Member> loaded) {
        if (loaded.size() == 0) {
            Toast.makeText(getContext(), R.string.msg_add_members_first, Toast.LENGTH_LONG).show();
            getParentFragmentManager().popBackStack();
            return;
        }
        members = loaded;

        // Payer dropdown: ArrayAdapter shows Member.toString(), which is the name.
        ArrayAdapter<Member> payerAdapter =
                new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, members);
        payerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerPayer.setAdapter(payerAdapter);

        // One row per member: everyone is included by default.
        containerParticipants.removeAllViews();
        participantChecks.clear();
        participantShares.clear();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (int i = 0; i < members.size(); i++) {
            View row = inflater.inflate(R.layout.item_participant, containerParticipants, false);
            CheckBox check = row.findViewById(R.id.check_participant);
            EditText share = row.findViewById(R.id.edit_share);
            check.setText(members.get(i).getName());
            // Views made in code have no id, so Android would not restore them; we do it ourselves.
            check.setSaveEnabled(false);
            share.setSaveEnabled(false);
            participantChecks.add(check);
            participantShares.add(share);
            containerParticipants.addView(row);
        }
        updateShareFieldsVisibility();
    }

    @Override
    public void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(KEY_DATE, selectedDate);
        outState.putBoolean(KEY_HAS_LOCATION, hasLocation);
        outState.putDouble(KEY_LAT, lat);
        outState.putDouble(KEY_LNG, lng);
        outState.putString(KEY_PLACE_NAME, placeName);
        outState.putLong(KEY_CREATED_AT, editingCreatedAt);

        if (participantChecks.size() > 0) {
            boolean[] checked = new boolean[participantChecks.size()];
            String[] shares = new String[participantShares.size()];
            for (int i = 0; i < checked.length; i++) {
                checked[i] = participantChecks.get(i).isChecked();
                shares[i] = participantShares.get(i).getText().toString();
            }
            outState.putBooleanArray(KEY_CHECKED, checked);
            outState.putStringArray(KEY_SHARES, shares);
            outState.putInt(KEY_PAYER_POSITION, spinnerPayer.getSelectedItemPosition());
        } else if (restoredState != null && restoredState.containsKey(KEY_CHECKED)) {
            // Rotated again before the members finished loading: keep the earlier copy.
            outState.putBooleanArray(KEY_CHECKED, restoredState.getBooleanArray(KEY_CHECKED));
            outState.putStringArray(KEY_SHARES, restoredState.getStringArray(KEY_SHARES));
            outState.putInt(KEY_PAYER_POSITION, restoredState.getInt(KEY_PAYER_POSITION));
        }
    }

    /** Puts back the participants, shares and payer saved in onSaveInstanceState. */
    private void applyRestoredState(Bundle state) {
        boolean[] checked = state.getBooleanArray(KEY_CHECKED);
        String[] shares = state.getStringArray(KEY_SHARES);
        // Only if the member list is the same size (nobody was added or removed meanwhile).
        if (checked != null && shares != null && checked.length == members.size()) {
            for (int i = 0; i < checked.length; i++) {
                participantChecks.get(i).setChecked(checked[i]);
                participantShares.get(i).setText(shares[i]);
            }
            int payer = state.getInt(KEY_PAYER_POSITION, 0);
            if (payer >= 0 && payer < members.size()) {
                spinnerPayer.setSelection(payer);
            }
        }
        updateShareFieldsVisibility();
        restoredState = null;
    }

    /** Edit mode: puts the saved expense into the form. */
    private void fillForm(Expense expense, ArrayList<ExpenseShare> shares) {
        editingCreatedAt = expense.getCreatedAt();
        editDescription.setText(expense.getDescription());
        editAmount.setText(Money.format(expense.getAmount()));
        selectedDate = expense.getDate();
        showDate();

        for (int i = 0; i < members.size(); i++) {
            if (members.get(i).getId() == expense.getPayerId()) {
                spinnerPayer.setSelection(i);
            }
        }

        boolean custom = SplitContract.Expenses.SPLIT_CUSTOM.equals(expense.getSplitMode());
        radioSplitMode.check(custom ? R.id.radio_split_custom : R.id.radio_split_equal);

        for (int i = 0; i < members.size(); i++) {
            long share = -1;
            for (int j = 0; j < shares.size(); j++) {
                if (shares.get(j).getMemberId() == members.get(i).getId()) {
                    share = shares.get(j).getShare();
                }
            }
            participantChecks.get(i).setChecked(share >= 0);
            participantShares.get(i).setText(share >= 0 ? Money.format(share) : "");
        }
        updateShareFieldsVisibility();

        hasLocation = expense.hasLocation();
        if (hasLocation) {
            lat = expense.getLat();
            lng = expense.getLng();
            placeName = expense.getPlaceName();
            textLocation.setText(placeName);
        }
    }

    private boolean isCustomSplit() {
        return radioSplitMode.getCheckedRadioButtonId() == R.id.radio_split_custom;
    }

    private void updateShareFieldsVisibility() {
        int visibility = isCustomSplit() ? View.VISIBLE : View.GONE;
        for (int i = 0; i < participantShares.size(); i++) {
            participantShares.get(i).setVisibility(visibility);
        }
    }

    // ---------------------------------------------------------------- date

    /** Called by DatePickerFragment. */
    public void onDatePicked(int year, int month, int dayOfMonth) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(year, month, dayOfMonth);
        selectedDate = calendar.getTimeInMillis();
        showDate();
    }

    private void showDate() {
        buttonDate.setText(DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(selectedDate)));
    }

    // ---------------------------------------------------------------- location

    private void onUseMyLocationClicked() {
        if (LocationHelper.hasPermission(requireContext())) {
            fetchLocation();
        } else {
            // The answer arrives in onRequestPermissionsResult below.
            requestPermissions(LocationHelper.PERMISSIONS, LocationHelper.REQUEST_LOCATION_PERMISSION);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != LocationHelper.REQUEST_LOCATION_PERMISSION) {
            return;
        }
        boolean granted = false;
        for (int i = 0; i < grantResults.length; i++) {
            if (grantResults[i] == PackageManager.PERMISSION_GRANTED) {
                granted = true;
            }
        }
        if (granted) {
            fetchLocation();
        } else {
            // T9: explain and keep working; location is optional.
            Toast.makeText(getContext(), R.string.location_permission_denied, Toast.LENGTH_LONG).show();
        }
    }

    /** The place search screen finished. */
    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_PICK_PLACE && resultCode == Activity.RESULT_OK && data != null) {
            hasLocation = true;
            lat = data.getDoubleExtra(PlaceSearchActivity.EXTRA_LAT, 0);
            lng = data.getDoubleExtra(PlaceSearchActivity.EXTRA_LNG, 0);
            placeName = data.getStringExtra(PlaceSearchActivity.EXTRA_PLACE_NAME);
            textLocation.setText(placeName);
        }
    }

    private void fetchLocation() {
        textLocation.setText(R.string.location_finding);
        LocationHelper.getCurrentLocation(requireContext(), new LocationHelper.Callback() {
            @Override
            public void onLocationFound(double foundLat, double foundLng, String foundPlace) {
                if (!isAdded()) {
                    return;
                }
                hasLocation = true;
                lat = foundLat;
                lng = foundLng;
                placeName = foundPlace;
                textLocation.setText(placeName);
            }

            @Override
            public void onLocationError(int messageRes) {
                if (!isAdded()) {
                    return;
                }
                textLocation.setText(hasLocation ? placeName : getString(R.string.no_location));
                Toast.makeText(getContext(), messageRes, Toast.LENGTH_LONG).show();
            }
        });
    }

    // ---------------------------------------------------------------- validation and save

    private void onSaveClicked() {
        // 1. Description is required.
        String description = editDescription.getText().toString().trim();
        if (description.length() == 0) {
            editDescription.setError(getString(R.string.error_required));
            editDescription.requestFocus();
            return;
        }

        // 2. Amount must be > 0 with at most 2 decimals.
        long amount = Money.parse(editAmount.getText().toString());
        if (amount == Money.INVALID || amount == 0) {
            editAmount.setError(getString(R.string.error_amount));
            editAmount.requestFocus();
            return;
        }

        // 3. At least one participant.
        ArrayList<Long> participantIds = new ArrayList<>();
        for (int i = 0; i < members.size(); i++) {
            if (participantChecks.get(i).isChecked()) {
                participantIds.add(members.get(i).getId());
            }
        }
        if (participantIds.size() == 0) {
            Toast.makeText(getContext(), R.string.error_no_participants, Toast.LENGTH_LONG).show();
            return;
        }

        // 4. Work out each participant's share.
        ArrayList<ExpenseShare> shares = new ArrayList<>();
        if (isCustomSplit()) {
            long total = 0;
            for (int i = 0; i < members.size(); i++) {
                if (!participantChecks.get(i).isChecked()) {
                    continue;
                }
                EditText shareField = participantShares.get(i);
                long share = Money.parse(shareField.getText().toString());
                if (share == Money.INVALID || share == 0) {
                    shareField.setError(getString(R.string.error_amount));
                    shareField.requestFocus();
                    return;
                }
                total = total + share;
                ExpenseShare expenseShare = new ExpenseShare();
                expenseShare.setMemberId(members.get(i).getId());
                expenseShare.setShare(share);
                shares.add(expenseShare);
            }
            // Custom shares must add up exactly to the amount.
            if (total != amount) {
                Toast.makeText(getContext(),
                        getString(R.string.error_shares_total, Money.format(total), Money.format(amount)),
                        Toast.LENGTH_LONG).show();
                return;
            }
        } else {
            HashMap<Long, Long> equalShares = BalanceCalculator.splitEqually(amount, participantIds);
            for (int i = 0; i < participantIds.size(); i++) {
                ExpenseShare expenseShare = new ExpenseShare();
                expenseShare.setMemberId(participantIds.get(i));
                expenseShare.setShare(equalShares.get(participantIds.get(i)));
                shares.add(expenseShare);
            }
        }

        Member payer = (Member) spinnerPayer.getSelectedItem();

        Expense expense = new Expense();
        expense.setId(expenseId);
        expense.setCreatedAt(editingCreatedAt);
        expense.setGroupId(groupId);
        expense.setPayerId(payer.getId());
        expense.setAmount(amount);
        expense.setDescription(description);
        expense.setDate(selectedDate);
        expense.setSplitMode(isCustomSplit() ? SplitContract.Expenses.SPLIT_CUSTOM : SplitContract.Expenses.SPLIT_EQUAL);
        expense.setHasLocation(hasLocation);
        expense.setLat(lat);
        expense.setLng(lng);
        expense.setPlaceName(placeName);

        saveExpense(expense, shares);
    }

    private void saveExpense(final Expense expense, final ArrayList<ExpenseShare> shares) {
        final SplitRepository repository = SplitRepository.getInstance(requireContext());
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                final boolean ok;
                if (expense.getId() == Extras.NO_ID) {
                    ok = repository.getExpenses().insert(expense, shares) != -1;
                } else {
                    ok = repository.getExpenses().update(expense, shares);
                }
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAdded()) {
                            return;
                        }
                        if (!ok) {
                            Toast.makeText(getContext(), R.string.error_generic, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        Toast.makeText(getContext(), R.string.msg_expense_saved, Toast.LENGTH_SHORT).show();
                        getParentFragmentManager().popBackStack();
                    }
                });
            }
        });
    }
}
