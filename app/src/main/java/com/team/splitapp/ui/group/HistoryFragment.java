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
import com.team.splitapp.model.Settlement;
import com.team.splitapp.util.AppExecutors;

import java.util.ArrayList;

/**
 * Payment history: every settlement marked as paid, newest first. Owner: Abdullah.
 * Opened from the group menu on top of the tabs (back stack), like the expense form.
 */
public class HistoryFragment extends Fragment {

    private HistoryAdapter adapter;
    private ArrayList<Settlement> payments = new ArrayList<>();
    private long groupId;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_history, container, false);
        ListView listView = view.findViewById(R.id.list);
        TextView textEmpty = view.findViewById(R.id.text_empty);
        listView.setEmptyView(textEmpty);

        adapter = new HistoryAdapter(requireContext(), payments, getString(R.string.currency_sar));
        listView.setAdapter(adapter);
        groupId = ((GroupActivity) getActivity()).getGroupId();
        loadHistory();
        return view;
    }

    private void loadHistory() {
        final SplitRepository repository = SplitRepository.getInstance(requireContext());
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                final ArrayList<Settlement> loaded = repository.getSettlements().getPaid(groupId);
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAdded()) {
                            return;
                        }
                        payments.clear();
                        payments.addAll(loaded);
                        adapter.notifyDataSetChanged();
                    }
                });
            }
        });
    }
}
