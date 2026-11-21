package com.team.splitapp.ui.group;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ListView;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import com.team.splitapp.R;
import com.team.splitapp.data.SplitRepository;
import com.team.splitapp.logic.BalanceCalculator;
import com.team.splitapp.model.Member;
import com.team.splitapp.util.AppExecutors;

import java.util.ArrayList;

/**
 * Balances tab of {@link GroupActivity}. Owner: Abdullah.
 * Shows each member's balance from BalanceCalculator.
 */
public class BalancesFragment extends Fragment {

    private ListView listView;
    private BalanceAdapter adapter;
    private ArrayList<MemberBalance> rows = new ArrayList<>();
    private long groupId;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        // Inflate the Fragment's UI from XML and return it (Lecture 7).
        View view = inflater.inflate(R.layout.fragment_balances, container, false);
        listView = view.findViewById(R.id.list);
        TextView textEmpty = view.findViewById(R.id.text_empty);
        // The empty text is shown automatically while the list has no rows.
        listView.setEmptyView(textEmpty);

        adapter = new BalanceAdapter(requireContext(), rows, getString(R.string.currency_sar));
        listView.setAdapter(adapter);

        groupId = ((GroupActivity) getActivity()).getGroupId();
        loadBalances();
        return view;
    }

    private void loadBalances() {
        final SplitRepository repository = SplitRepository.getInstance(requireContext());
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                // Database reads and the calculation both run on the worker thread.
                ArrayList<Member> members = repository.getMembers().getByGroup(groupId);
                BalanceCalculator calculator = repository.computeBalances(groupId);

                final ArrayList<MemberBalance> loaded = new ArrayList<>();
                for (int i = 0; i < members.size(); i++) {
                    long balance = calculator.getBalance(members.get(i).getId());
                    loaded.add(new MemberBalance(members.get(i).getName(), balance));
                }
                // Edge cases: with no expenses yet, show the "add expenses" message.
                // Once there are expenses, always show every member, even when all are
                // settled (all 0) or the group has a single member.
                final boolean showRows = repository.getExpenses().getByGroup(groupId).size() > 0;
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAdded()) {
                            return;
                        }
                        rows.clear();
                        // With no expenses at all, show the empty message instead of a list of zeros.
                        if (showRows) {
                            rows.addAll(loaded);
                        }
                        adapter.notifyDataSetChanged();
                    }
                });
            }
        });
    }
}
