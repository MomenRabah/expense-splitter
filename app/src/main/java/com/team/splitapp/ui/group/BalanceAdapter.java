package com.team.splitapp.ui.group;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.team.splitapp.R;
import com.team.splitapp.logic.Money;

import java.util.ArrayList;

/** Shows each member's balance: green when owed money, red when owing. Owner: Abdullah. */
public class BalanceAdapter extends ArrayAdapter<MemberBalance> {

    private String currency;

    public BalanceAdapter(Context context, ArrayList<MemberBalance> balances, String currency) {
        super(context, 0, balances);
        this.currency = currency;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View row = convertView;
        if (row == null) {
            row = LayoutInflater.from(getContext()).inflate(R.layout.item_balance, parent, false);
        }
        MemberBalance item = getItem(position);

        TextView textName = row.findViewById(R.id.text_name);
        TextView textStatus = row.findViewById(R.id.text_status);
        TextView textAmount = row.findViewById(R.id.text_amount);

        textName.setText(item.getName());
        long balance = item.getBalance();
        if (balance > 0) {
            textStatus.setText(R.string.balance_is_owed);
            textAmount.setText(getContext().getString(R.string.amount_positive, Money.format(balance, currency)));
            textAmount.setTextColor(ContextCompat.getColor(getContext(), R.color.amount_positive));
        } else if (balance < 0) {
            textStatus.setText(R.string.balance_owes);
            textAmount.setText(Money.format(balance, currency));
            textAmount.setTextColor(ContextCompat.getColor(getContext(), R.color.amount_negative));
        } else {
            textStatus.setText(R.string.balance_settled);
            textAmount.setText(Money.format(0, currency));
            textAmount.setTextColor(textName.getCurrentTextColor());
        }
        return row;
    }
}
