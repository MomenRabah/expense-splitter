package com.team.splitapp.ui.group;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import com.team.splitapp.R;
import com.team.splitapp.logic.Money;
import com.team.splitapp.model.Settlement;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;

/** Shows each paid settlement (item_history.xml). Owner: Abdullah. */
public class HistoryAdapter extends ArrayAdapter<Settlement> {

    private String currency;
    private DateFormat dateFormat = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);

    public HistoryAdapter(Context context, ArrayList<Settlement> payments, String currency) {
        super(context, 0, payments);
        this.currency = currency;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View row = convertView;
        if (row == null) {
            row = LayoutInflater.from(getContext()).inflate(R.layout.item_history, parent, false);
        }
        Settlement payment = getItem(position);

        TextView textWho = row.findViewById(R.id.text_who);
        TextView textDate = row.findViewById(R.id.text_date);
        TextView textAmount = row.findViewById(R.id.text_amount);

        textWho.setText(getContext().getString(R.string.history_paid, payment.getFromName(), payment.getToName()));
        textDate.setText(getContext().getString(R.string.history_paid_on,
                dateFormat.format(new Date(payment.getPaidAt()))));
        textAmount.setText(Money.format(payment.getAmount(), currency));
        return row;
    }
}
