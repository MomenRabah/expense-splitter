package com.team.splitapp.ui.group;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import com.team.splitapp.R;
import com.team.splitapp.model.Member;

import java.util.ArrayList;

/** Shows each member as a card (item_member.xml). Owner: Mohammad. */
public class MemberAdapter extends ArrayAdapter<Member> {

    public MemberAdapter(Context context, ArrayList<Member> members) {
        super(context, 0, members);
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View row = convertView;
        if (row == null) {
            row = LayoutInflater.from(getContext()).inflate(R.layout.item_member, parent, false);
        }
        Member member = getItem(position);

        TextView textName = row.findViewById(R.id.text_name);
        TextView textPhone = row.findViewById(R.id.text_phone);

        textName.setText(member.getName());
        if (member.getPhone() == null) {
            textPhone.setVisibility(View.GONE);
        } else {
            textPhone.setVisibility(View.VISIBLE);
            textPhone.setText(member.getPhone());
        }
        return row;
    }
}
