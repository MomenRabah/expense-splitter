package com.team.splitapp.location;

import android.content.Context;
import android.location.Address;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import com.team.splitapp.R;

import java.util.ArrayList;

/** One search result per row: short name on top, the full address under it. */
public class PlaceAdapter extends ArrayAdapter<Address> {

    public PlaceAdapter(Context context, ArrayList<Address> places) {
        super(context, 0, places);
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View row = convertView;
        if (row == null) {
            row = LayoutInflater.from(getContext()).inflate(R.layout.item_place, parent, false);
        }
        Address place = getItem(position);
        TextView textName = row.findViewById(R.id.text_name);
        TextView textDetail = row.findViewById(R.id.text_detail);

        textName.setText(LocationHelper.nameOf(place));
        String detail = place.getAddressLine(0);
        if (detail == null) {
            detail = "";
        }
        textDetail.setText(detail);
        return row;
    }
}
