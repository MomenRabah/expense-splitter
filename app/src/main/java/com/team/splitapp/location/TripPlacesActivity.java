package com.team.splitapp.location;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.team.splitapp.R;
import com.team.splitapp.data.SplitRepository;
import com.team.splitapp.logic.Money;
import com.team.splitapp.model.Expense;
import com.team.splitapp.notify.AirplaneModeReceiver;
import com.team.splitapp.util.AppExecutors;
import com.team.splitapp.util.Extras;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;

/**
 * Trip places: every expense of the group that has a location.
 *
 * - Tap a place: open it in the phone's maps app (geo: intent, Lecture 5 + 13).
 * - "Show all on map": one route through every place, opened in the maps app.
 * - While airplane mode is on, a banner explains that the maps app needs internet
 *   (dynamic broadcast receiver, Lecture 10-11).
 */
public class TripPlacesActivity extends AppCompatActivity implements AirplaneModeReceiver.Listener {

    private long groupId;
    private TextView offlineBanner;
    private Button buttonShowAll;
    private AirplaneModeReceiver airplaneReceiver;
    private ArrayList<Expense> places = new ArrayList<>();
    private ArrayAdapter<Expense> adapter;

    public static Intent newIntent(Context context, long groupId) {
        Intent intent = new Intent(context, TripPlacesActivity.class);
        intent.putExtra(Extras.GROUP_ID, groupId);
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trip_places);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        groupId = getIntent().getLongExtra(Extras.GROUP_ID, Extras.NO_ID);
        offlineBanner = findViewById(R.id.text_offline_banner);
        buttonShowAll = findViewById(R.id.button_show_all);
        airplaneReceiver = new AirplaneModeReceiver(this);

        ListView listView = findViewById(R.id.list);
        listView.setEmptyView(findViewById(R.id.text_empty));
        adapter = new ArrayAdapter<Expense>(this, 0, places) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View row = convertView;
                if (row == null) {
                    row = LayoutInflater.from(getContext()).inflate(R.layout.item_place, parent, false);
                }
                Expense e = getItem(position);
                TextView textName = row.findViewById(R.id.text_name);
                TextView textDetail = row.findViewById(R.id.text_detail);
                textName.setText(e.getDescription() + " · "
                        + Money.format(e.getAmount(), getString(R.string.currency_sar)));
                String date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(e.getDate()));
                textDetail.setText(e.getPlaceName() + " · " + date);
                return row;
            }
        };
        listView.setAdapter(adapter);

        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Expense e = places.get(position);
                MapIntents.openPlace(TripPlacesActivity.this, e.getLat(), e.getLng(), e.getDescription());
            }
        });

        buttonShowAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MapIntents.openRoute(TripPlacesActivity.this, places);
            }
        });
    }

    /** Listen for airplane mode only while the screen is visible (dynamic receiver). */
    @Override
    protected void onStart() {
        super.onStart();
        airplaneReceiver.register(this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        airplaneReceiver.unregister(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadPlaces();
    }

    /** The maps app needs internet: show the offline banner while airplane mode is on. */
    @Override
    public void onAirplaneModeChanged(boolean on) {
        offlineBanner.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    private void loadPlaces() {
        final SplitRepository repository = SplitRepository.getInstance(this);
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                ArrayList<Expense> all = repository.getExpenses().getByGroup(groupId);
                final ArrayList<Expense> withPlace = new ArrayList<>();
                for (int i = 0; i < all.size(); i++) {
                    if (all.get(i).hasLocation()) {
                        withPlace.add(all.get(i));
                    }
                }
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing()) {
                            return;
                        }
                        places.clear();
                        places.addAll(withPlace);
                        adapter.notifyDataSetChanged();
                        buttonShowAll.setEnabled(places.size() > 0);
                    }
                });
            }
        });
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
