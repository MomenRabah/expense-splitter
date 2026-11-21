package com.team.splitapp.ui.main;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import com.team.splitapp.R;
import com.team.splitapp.model.Group;

import java.util.ArrayList;

/** Shows each group as a card (item_group.xml). Owner: Mohammad. */
public class GroupAdapter extends ArrayAdapter<Group> {

    public GroupAdapter(Context context, ArrayList<Group> groups) {
        super(context, 0, groups);
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View row = convertView;
        if (row == null) {
            row = LayoutInflater.from(getContext()).inflate(R.layout.item_group, parent, false);
        }
        Group group = getItem(position);

        TextView textName = row.findViewById(R.id.text_name);
        TextView textSummary = row.findViewById(R.id.text_summary);

        textName.setText(group.getName());

        String members = getContext().getResources().getQuantityString(
                R.plurals.member_count, group.getMemberCount(), group.getMemberCount());
        String summary = members + " · " + typeLabel(group.getType());
        if (group.isArchived()) {
            summary = summary + " · " + getContext().getString(R.string.label_archived);
        }
        textSummary.setText(summary);

        // Archived groups are shown faded.
        row.setAlpha(group.isArchived() ? 0.5f : 1f);
        return row;
    }

    /** "trip" -> "Trip" (translated), using the two matching string arrays. */
    private String typeLabel(String type) {
        String[] values = getContext().getResources().getStringArray(R.array.group_type_values);
        String[] labels = getContext().getResources().getStringArray(R.array.group_types);
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(type)) {
                return labels[i];
            }
        }
        return labels[labels.length - 1];
    }
}
