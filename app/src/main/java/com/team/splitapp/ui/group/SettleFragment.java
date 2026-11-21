package com.team.splitapp.ui.group;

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
import com.team.splitapp.logic.Money;
import com.team.splitapp.logic.Transfer;
import com.team.splitapp.model.Member;
import com.team.splitapp.model.Settlement;
import com.team.splitapp.ui.common.ConfirmDialogFragment;
import com.team.splitapp.util.AppExecutors;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Settle tab of {@link GroupActivity}. Owner: Abdullah.
 * Shows the fewest payments that settle everyone (DebtSimplifier).
 */
public class SettleFragment extends Fragment
        implements TransferAdapter.Listener, ConfirmDialogFragment.Listener {

    private static final String TAG_MARK_PAID = "mark_paid";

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

        View.OnClickListener comingSoon = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // TODO(Abdullah, day 4): share summary + WhatsApp. TODO(Ahmed, day 4): reminder.
                Toast.makeText(getContext(), R.string.msg_coming_soon, Toast.LENGTH_SHORT).show();
            }
        };
        view.findViewById(R.id.button_share).setOnClickListener(comingSoon);
        view.findViewById(R.id.button_whatsapp).setOnClickListener(comingSoon);
        view.findViewById(R.id.button_reminder).setOnClickListener(comingSoon);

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
}
