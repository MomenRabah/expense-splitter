package com.team.splitapp.location;

import android.content.Context;
import android.content.Intent;
import android.location.Address;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.team.splitapp.R;

import java.util.ArrayList;

/**
 * Search a place by name, then tap a result to use it for the expense.
 *
 * - Forward geocoding with Android's Geocoder (Lecture 13) turns the typed name into places.
 * - Long-press a result to check it in the phone's maps app (geo: intent, Lecture 5).
 * - Started as a sub-activity for a result (Lecture 5): the chosen place goes back to the
 *   expense form in the result Intent extras.
 */
public class PlaceSearchActivity extends AppCompatActivity {

    public static final String EXTRA_LAT = "lat";
    public static final String EXTRA_LNG = "lng";
    public static final String EXTRA_PLACE_NAME = "place_name";
    private static final String KEY_RESULTS = "results";
    private static final String KEY_STATUS = "status";

    private EditText editQuery;
    private TextView textStatus;
    private ListView listResults;
    private PlaceAdapter adapter;
    private ArrayList<Address> results = new ArrayList<>();
    /** The message shown above the list (a string resource id). */
    private int statusRes = R.string.search_tip;

    /** Pass the expense's current place name to start the search with it, or null. */
    public static Intent newIntent(Context context, String currentPlace) {
        Intent intent = new Intent(context, PlaceSearchActivity.class);
        intent.putExtra(EXTRA_PLACE_NAME, currentPlace);
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_place_search);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        editQuery = findViewById(R.id.edit_query);
        textStatus = findViewById(R.id.text_status);
        listResults = findViewById(R.id.list_results);
        Button buttonSearch = findViewById(R.id.button_search);

        if (savedInstanceState != null) {
            // After rotation: show the same results again without searching again.
            ArrayList<Address> saved = savedInstanceState.getParcelableArrayList(KEY_RESULTS);
            if (saved != null) {
                results.addAll(saved);
            }
            statusRes = savedInstanceState.getInt(KEY_STATUS, R.string.search_tip);
        } else {
            String current = getIntent().getStringExtra(EXTRA_PLACE_NAME);
            if (current != null) {
                editQuery.setText(current);
            }
        }
        textStatus.setText(statusRes);

        adapter = new PlaceAdapter(this, results);
        listResults.setAdapter(adapter);

        buttonSearch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                search();
            }
        });

        // The keyboard's Search key does the same as the button.
        editQuery.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    search();
                    return true;
                }
                return false;
            }
        });

        // Tap: use this place.
        listResults.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                Address place = results.get(position);
                Intent result = new Intent();
                result.putExtra(EXTRA_LAT, place.getLatitude());
                result.putExtra(EXTRA_LNG, place.getLongitude());
                result.putExtra(EXTRA_PLACE_NAME, LocationHelper.nameOf(place));
                setResult(RESULT_OK, result);
                finish();
            }
        });

        // Long-press: look at it in the maps app first.
        listResults.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                Address place = results.get(position);
                MapIntents.openPlace(PlaceSearchActivity.this,
                        place.getLatitude(), place.getLongitude(), LocationHelper.nameOf(place));
                return true;
            }
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putParcelableArrayList(KEY_RESULTS, results); // Address is Parcelable
        outState.putInt(KEY_STATUS, statusRes);
    }

    private void search() {
        String query = editQuery.getText().toString().trim();
        if (query.length() == 0) {
            editQuery.setError(getString(R.string.error_required));
            return;
        }
        showStatus(R.string.search_searching);
        LocationHelper.searchPlaces(this, query, new LocationHelper.SearchCallback() {
            @Override
            public void onPlacesFound(ArrayList<Address> places) {
                if (isFinishing()) {
                    return;
                }
                results.clear();
                results.addAll(places);
                adapter.notifyDataSetChanged();
                showStatus(places.size() == 0 ? R.string.search_no_results : R.string.search_tip);
            }

            @Override
            public void onSearchError(int messageRes) {
                if (isFinishing()) {
                    return;
                }
                results.clear();
                adapter.notifyDataSetChanged();
                showStatus(messageRes);
            }
        });
    }

    private void showStatus(int messageRes) {
        statusRes = messageRes;
        textStatus.setText(messageRes);
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
