package com.team.splitapp.ui.group;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.fragment.app.Fragment;

import com.team.splitapp.R;
import com.team.splitapp.data.SplitContract;
import com.team.splitapp.data.SplitRepository;
import com.team.splitapp.logic.BalanceCalculator;
import com.team.splitapp.logic.Money;
import com.team.splitapp.logic.Transfer;
import com.team.splitapp.model.Group;
import com.team.splitapp.model.Member;
import com.team.splitapp.model.Settlement;
import com.team.splitapp.notify.NotificationHelper;
import com.team.splitapp.notify.ReminderScheduler;
import com.team.splitapp.ui.common.ConfirmDialogFragment;
import com.team.splitapp.util.AppExecutors;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;

/**
 * Settle tab of {@link GroupActivity}. Owner: Abdullah.
 * Shows the fewest payments that settle everyone (DebtSimplifier).
 */
public class SettleFragment extends Fragment
        implements TransferAdapter.Listener, ConfirmDialogFragment.Listener {

    private static final String TAG_MARK_PAID = "mark_paid";
    private static final String TAG_TIME_PICKER = "time_picker";
    private static final String WHATSAPP_PACKAGE = "com.whatsapp";

    private ListView listView;
    private TransferAdapter adapter;
    private ArrayList<Transfer> transfers = new ArrayList<>();
    private HashMap<Long, String> memberNames = new HashMap<>();
    private long groupId;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        // Inflate the Fragment's UI from XML and return it (Lecture 7).
        View view = inflater.inflate(R.layout.fragment_settle, container, false);
        listView = view.findViewById(R.id.list);
        TextView textEmpty = view.findViewById(R.id.text_empty);
        // The empty text is shown automatically while the list has no rows.
        listView.setEmptyView(textEmpty);

        adapter = new TransferAdapter(requireContext(), transfers, memberNames,
                getString(R.string.currency_sar), this);
        listView.setAdapter(adapter);

        view.findViewById(R.id.button_share).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                buildSummaryThenShare(false);
            }
        });
        view.findViewById(R.id.button_whatsapp).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                buildSummaryThenShare(true);
            }
        });
        view.findViewById(R.id.button_reminder).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onReminderClicked();
            }
        });

        groupId = ((GroupActivity) getActivity()).getGroupId();
        loadTransfers();
        return view;
    }

    private void loadTransfers() {
        final SplitRepository repository = SplitRepository.getInstance(requireContext());
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                // The settle algorithm runs on the worker thread, never on the UI thread.
                ArrayList<Member> members = repository.getMembers().getByGroup(groupId);
                final HashMap<Long, String> names = new HashMap<>();
                for (int i = 0; i < members.size(); i++) {
                    names.put(members.get(i).getId(), members.get(i).getName());
                }
                final ArrayList<Transfer> loaded = repository.computeTransfers(groupId);
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAdded()) {
                            return;
                        }
                        memberNames.clear();
                        memberNames.putAll(names);
                        transfers.clear();
                        transfers.addAll(loaded);
                        adapter.notifyDataSetChanged();
                    }
                });
            }
        });
    }

    @Override
    public void onMarkPaid(Transfer transfer) {
        String message = getString(R.string.confirm_mark_paid_message,
                memberNames.get(transfer.getFromMemberId()),
                memberNames.get(transfer.getToMemberId()),
                Money.format(transfer.getAmount(), getString(R.string.currency_sar)));
        // The row position is the "item id": the list is rebuilt in the same order after rotation.
        ConfirmDialogFragment.newInstance(getString(R.string.confirm_mark_paid_title), message,
                transfers.indexOf(transfer), getString(R.string.action_mark_paid))
                .show(getChildFragmentManager(), TAG_MARK_PAID);
    }

    /** The user confirmed: write a paid settlement row, so balances move toward zero. */
    @Override
    public void onConfirmed(String tag, long position) {
        if (position < 0 || position >= transfers.size()) {
            return;
        }
        Transfer transfer = transfers.get((int) position);
        final Settlement settlement = new Settlement();
        settlement.setGroupId(groupId);
        settlement.setFromMember(transfer.getFromMemberId());
        settlement.setToMember(transfer.getToMemberId());
        settlement.setAmount(transfer.getAmount());
        settlement.setStatus(SplitContract.Settlements.STATUS_PAID);
        settlement.setPaidAt(System.currentTimeMillis());

        final SplitRepository repository = SplitRepository.getInstance(requireContext());
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                final boolean ok = repository.getSettlements().insert(settlement) != -1;
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAdded()) {
                            return;
                        }
                        Toast.makeText(getContext(), ok ? R.string.msg_marked_paid : R.string.error_generic,
                                Toast.LENGTH_SHORT).show();
                        loadTransfers();
                    }
                });
            }
        });
    }

    // ---------------------------------------------------------------- share (Abdullah)

    /** Builds the text on a worker thread (it reads the database), then shares it. */
    private void buildSummaryThenShare(final boolean whatsApp) {
        final SplitRepository repository = SplitRepository.getInstance(requireContext());
        final android.content.Context appContext = requireContext().getApplicationContext();
        final String currency = getString(R.string.currency_sar);
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                Group group = repository.getGroups().getById(groupId);
                ArrayList<Member> members = repository.getMembers().getByGroup(groupId);
                BalanceCalculator calculator = repository.computeBalances(groupId);
                ArrayList<Transfer> payments = repository.computeTransfers(groupId);

                HashMap<Long, String> names = new HashMap<>();
                StringBuilder text = new StringBuilder();
                text.append(appContext.getString(R.string.share_title, group == null ? "" : group.getName())).append("\n\n");
                text.append(appContext.getString(R.string.share_balances_header)).append("\n");
                for (int i = 0; i < members.size(); i++) {
                    Member m = members.get(i);
                    names.put(m.getId(), m.getName());
                    text.append(appContext.getString(R.string.share_balance_line, m.getName(),
                            Money.format(calculator.getBalance(m.getId()), currency))).append("\n");
                }
                text.append("\n");
                if (payments.size() == 0) {
                    text.append(appContext.getString(R.string.empty_settle));
                } else {
                    text.append(appContext.getString(R.string.share_settle_header)).append("\n");
                    for (int i = 0; i < payments.size(); i++) {
                        Transfer t = payments.get(i);
                        text.append(appContext.getString(R.string.share_payment_line,
                                names.get(t.getFromMemberId()), names.get(t.getToMemberId()),
                                Money.format(t.getAmount(), currency))).append("\n");
                    }
                }
                final String summary = text.toString();
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAdded()) {
                            return;
                        }
                        if (whatsApp) {
                            shareOnWhatsApp(summary);
                        } else {
                            shareWithChooser(summary);
                        }
                    }
                });
            }
        });
    }

    private Intent createSendIntent(String summary) {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.share_subject));
        send.putExtra(Intent.EXTRA_TEXT, summary);
        return send;
    }

    /** Implicit intent with a chooser. Resolve test first, so it never crashes (T8). */
    private void shareWithChooser(String summary) {
        Intent send = createSendIntent(summary);
        if (send.resolveActivity(requireActivity().getPackageManager()) != null) {
            startActivity(Intent.createChooser(send, getString(R.string.action_share_summary)));
        } else {
            Toast.makeText(getContext(), R.string.error_no_share_app, Toast.LENGTH_LONG).show();
        }
    }

    /** Sends straight to WhatsApp; if it is not installed, falls back to the chooser. */
    private void shareOnWhatsApp(String summary) {
        Intent send = createSendIntent(summary);
        send.setPackage(WHATSAPP_PACKAGE);
        if (send.resolveActivity(requireActivity().getPackageManager()) != null) {
            startActivity(send);
        } else {
            Toast.makeText(getContext(), R.string.error_no_whatsapp, Toast.LENGTH_SHORT).show();
            shareWithChooser(summary);
        }
    }

    // ---------------------------------------------------------------- reminder (Ahmed)

    private void onReminderClicked() {
        if (transfers.size() == 0) {
            Toast.makeText(getContext(), R.string.empty_settle, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!NotificationHelper.hasPermission(requireContext())) {
            // Without permission the reminder would be silent: ask again and explain.
            NotificationHelper.requestPermission(requireActivity());
            Toast.makeText(getContext(), R.string.notifications_off, Toast.LENGTH_LONG).show();
            return;
        }
        new TimePickerFragment().show(getChildFragmentManager(), TAG_TIME_PICKER);
    }

    /** Called by TimePickerFragment: remind at that time today, or tomorrow if already past. */
    public void onReminderTimePicked(int hourOfDay, int minute) {
        Calendar when = Calendar.getInstance();
        when.set(Calendar.HOUR_OF_DAY, hourOfDay);
        when.set(Calendar.MINUTE, minute);
        when.set(Calendar.SECOND, 0);
        when.set(Calendar.MILLISECOND, 0);
        if (when.getTimeInMillis() <= System.currentTimeMillis()) {
            when.add(Calendar.DAY_OF_MONTH, 1);
        }
        final long remindAt = when.getTimeInMillis();
        final ArrayList<Transfer> pending = new ArrayList<>(transfers);
        final SplitRepository repository = SplitRepository.getInstance(requireContext());
        final android.content.Context appContext = requireContext().getApplicationContext();

        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                // Save the reminder as "pending" settlement rows, so BootReceiver can set it
                // again after a restart. Pending rows do not change balances.
                repository.getSettlements().clearReminders(groupId);
                for (int i = 0; i < pending.size(); i++) {
                    Transfer t = pending.get(i);
                    Settlement row = new Settlement();
                    row.setGroupId(groupId);
                    row.setFromMember(t.getFromMemberId());
                    row.setToMember(t.getToMemberId());
                    row.setAmount(t.getAmount());
                    row.setStatus(SplitContract.Settlements.STATUS_PENDING);
                    row.setRemindAt(remindAt);
                    repository.getSettlements().insert(row);
                }
                ReminderScheduler.schedule(appContext, groupId, remindAt);
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAdded()) {
                            return;
                        }
                        String time = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                                .format(new Date(remindAt));
                        Toast.makeText(getContext(), getString(R.string.msg_reminder_set, time),
                                Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }
}
