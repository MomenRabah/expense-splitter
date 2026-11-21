package com.team.splitapp.ui.group;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.TextView;

import com.team.splitapp.R;
import com.team.splitapp.logic.Money;
import com.team.splitapp.logic.Transfer;

import java.util.ArrayList;
import java.util.HashMap;

/** Shows each suggested payment with a Mark paid button. Owner: Abdullah. */
public class TransferAdapter extends ArrayAdapter<Transfer> {

    /** Called when the user taps Mark paid on a row. */
    public interface Listener {
        void onMarkPaid(Transfer transfer);
    }

    private HashMap<Long, String> memberNames;
    private String currency;
    private Listener listener;

    public TransferAdapter(Context context, ArrayList<Transfer> transfers,
                           HashMap<Long, String> memberNames, String currency, Listener listener) {
        super(context, 0, transfers);
        this.memberNames = memberNames;
        this.currency = currency;
        this.listener = listener;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View row = convertView;
        if (row == null) {
            row = LayoutInflater.from(getContext()).inflate(R.layout.item_settlement, parent, false);
        }
        final Transfer transfer = getItem(position);

        TextView textWho = row.findViewById(R.id.text_who);
        TextView textAmount = row.findViewById(R.id.text_amount);
        Button buttonMarkPaid = row.findViewById(R.id.button_mark_paid);

        textWho.setText(getContext().getString(R.string.settle_pays,
                memberNames.get(transfer.getFromMemberId()),
                memberNames.get(transfer.getToMemberId())));
        textAmount.setText(Money.format(transfer.getAmount(), currency));
        buttonMarkPaid.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                listener.onMarkPaid(transfer);
            }
        });
        return row;
    }
}
