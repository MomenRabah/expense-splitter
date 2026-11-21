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
import com.team.splitapp.data.SplitRepository;
import com.team.splitapp.logic.Transfer;
import com.team.splitapp.model.Member;
import com.team.splitapp.util.AppExecutors;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Settle tab of {@link GroupActivity}. Owner: Abdullah.
 * Shows the fewest payments that settle everyone (DebtSimplifier).
 */
public class SettleFragment extends Fragment implements TransferAdapter.Listener {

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
        // TODO(Abdullah, day 3): write a paid settlement row, then reload.
        Toast.makeText(getContext(), R.string.msg_coming_soon, Toast.LENGTH_SHORT).show();
    }
}
