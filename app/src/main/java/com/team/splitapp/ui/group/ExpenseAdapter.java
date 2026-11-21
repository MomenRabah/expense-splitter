package com.team.splitapp.ui.group;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import com.team.splitapp.R;
import com.team.splitapp.logic.Money;
import com.team.splitapp.model.Expense;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;

/** Shows each expense as a card (item_expense.xml). Owner: Hassan. */
public class ExpenseAdapter extends ArrayAdapter<Expense> {

    private String currency;
    private DateFormat dateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM);

    public ExpenseAdapter(Context context, ArrayList<Expense> expenses, String currency) {
        super(context, 0, expenses);
        this.currency = currency;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View row = convertView;
        if (row == null) {
            row = LayoutInflater.from(getContext()).inflate(R.layout.item_expense, parent, false);
        }
        Expense expense = getItem(position);

        TextView textDescription = row.findViewById(R.id.text_description);
        TextView textPaidBy = row.findViewById(R.id.text_paid_by);
        TextView textDate = row.findViewById(R.id.text_date);
        TextView textAmount = row.findViewById(R.id.text_amount);

        textDescription.setText(expense.getDescription());
        textPaidBy.setText(getContext().getString(R.string.expense_paid_by, expense.getPayerName()));
        String date = dateFormat.format(new Date(expense.getDate()));
        if (expense.hasLocation() && expense.getPlaceName() != null) {
            textDate.setText(getContext().getString(R.string.expense_date_place, date, expense.getPlaceName()));
        } else {
            textDate.setText(date);
        }
        textAmount.setText(Money.format(expense.getAmount(), currency));
        return row;
    }
}
