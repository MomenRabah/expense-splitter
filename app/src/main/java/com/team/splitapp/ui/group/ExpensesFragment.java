package com.team.splitapp.ui.group;

import android.os.Bundle;
import android.view.ContextMenu;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.fragment.app.Fragment;

import com.team.splitapp.R;
import com.team.splitapp.data.SplitRepository;
import com.team.splitapp.model.Expense;
import com.team.splitapp.ui.common.ConfirmDialogFragment;
import com.team.splitapp.util.AppExecutors;

import java.util.ArrayList;

/**
 * Expenses tab of {@link GroupActivity}. Owner: Hassan.
 * Newest first. Tap to edit; long-press for Edit / Delete.
 */
public class ExpensesFragment extends Fragment implements ConfirmDialogFragment.Listener {

    private static final String TAG_DELETE_EXPENSE = "delete_expense";

    private ListView listView;
    private ExpenseAdapter adapter;
    private ArrayList<Expense> expenses = new ArrayList<>();
    private long groupId;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        // Inflate the Fragment's UI from XML and return it (Lecture 7).
        View view = inflater.inflate(R.layout.fragment_expenses, container, false);
        listView = view.findViewById(R.id.list);
        TextView textEmpty = view.findViewById(R.id.text_empty);
        // The empty text is shown automatically while the list has no rows.
        listView.setEmptyView(textEmpty);

        adapter = new ExpenseAdapter(requireContext(), expenses, getString(R.string.currency_sar));
        listView.setAdapter(adapter);
        groupId = ((GroupActivity) getActivity()).getGroupId();

        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View v, int position, long id) {
                ((GroupActivity) getActivity()).openExpenseForm(expenses.get(position).getId());
            }
        });
        registerForContextMenu(listView);

        loadExpenses();
        return view;
    }

    private void loadExpenses() {
        final SplitRepository repository = SplitRepository.getInstance(requireContext());
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                final ArrayList<Expense> loaded = repository.getExpenses().getByGroup(groupId);
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAdded()) {
                            return;
                        }
                        expenses.clear();
                        expenses.addAll(loaded);
                        adapter.notifyDataSetChanged();
                    }
                });
            }
        });
    }

    // ---------------------------------------------------------------- long-press: edit / delete

    @Override
    public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
        super.onCreateContextMenu(menu, v, menuInfo);
        AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) menuInfo;
        menu.setHeaderTitle(expenses.get(info.position).getDescription());
        requireActivity().getMenuInflater().inflate(R.menu.context_expense, menu);
    }

    @Override
    public boolean onContextItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (!isVisible() || (id != R.id.action_edit_expense && id != R.id.action_delete_expense)) {
            return super.onContextItemSelected(item);
        }
        AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) item.getMenuInfo();
        Expense expense = expenses.get(info.position);

        if (id == R.id.action_edit_expense) {
            ((GroupActivity) getActivity()).openExpenseForm(expense.getId());
        } else {
            ConfirmDialogFragment.newInstance(
                    getString(R.string.confirm_delete_expense_title),
                    getString(R.string.confirm_delete_expense_message, expense.getDescription()),
                    expense.getId()).show(getChildFragmentManager(), TAG_DELETE_EXPENSE);
        }
        return true;
    }

    @Override
    public void onConfirmed(String tag, final long expenseId) {
        final SplitRepository repository = SplitRepository.getInstance(requireContext());
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                repository.getExpenses().delete(expenseId);
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAdded()) {
                            return;
                        }
                        Toast.makeText(getContext(), R.string.msg_expense_deleted, Toast.LENGTH_SHORT).show();
                        loadExpenses();
                    }
                });
            }
        });
    }
}
