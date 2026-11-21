package com.team.splitapp.location;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.team.splitapp.R;
import com.team.splitapp.data.SplitRepository;
import com.team.splitapp.logic.Money;
import com.team.splitapp.model.Expense;
import com.team.splitapp.notify.AirplaneModeReceiver;
import com.team.splitapp.util.AppExecutors;
import com.team.splitapp.util.Extras;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Trip map: one marker per expense that has a location (Lecture 13). Owner: Salam.
 * Tap a marker to select it; "Open in Maps" opens the selected place in a maps app.
 */
public class MapActivity extends AppCompatActivity
        implements OnMapReadyCallback, AirplaneModeReceiver.Listener {

    /** Where the camera starts when no expense has a location: Dammam. */
    private static final LatLng DEFAULT_CENTER = new LatLng(26.4207, 50.0888);
    private static final float DEFAULT_ZOOM = 11f;
    private static final float SINGLE_ZOOM = 14f;
    private static final int BOUNDS_PADDING_PX = 120;

    private GoogleMap map;
    private long groupId;
    private TextView offlineBanner;
    private AirplaneModeReceiver airplaneReceiver;
    private ArrayList<Expense> located = new ArrayList<>();
    /** The place "Open in Maps" will open: the tapped marker, or the newest expense. */
    private LatLng selected;
    private String selectedLabel;

    public static Intent newIntent(Context context, long groupId) {
        Intent intent = new Intent(context, MapActivity.class);
        intent.putExtra(Extras.GROUP_ID, groupId);
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_map);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        groupId = getIntent().getLongExtra(Extras.GROUP_ID, Extras.NO_ID);
        offlineBanner = findViewById(R.id.text_offline_banner);
        airplaneReceiver = new AirplaneModeReceiver(this);

        Button openInMaps = findViewById(R.id.button_open_in_maps);
        openInMaps.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openInMapsApp();
            }
        });

        SupportMapFragment mapFragment =
                (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }
    }

    /** Listen for airplane mode only while the map is visible (dynamic receiver). */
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

    /** Map tiles need internet: show the offline banner while airplane mode is on. */
    @Override
    public void onAirplaneModeChanged(boolean on) {
        offlineBanner.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onMapReady(GoogleMap googleMap) {
        map = googleMap;
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(DEFAULT_CENTER, DEFAULT_ZOOM));
        map.setOnMarkerClickListener(new GoogleMap.OnMarkerClickListener() {
            @Override
            public boolean onMarkerClick(Marker marker) {
                selected = marker.getPosition();
                selectedLabel = marker.getTitle();
                return false; // false = also show the info window as usual
            }
        });
        loadExpenses();
    }

    private void loadExpenses() {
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
                        if (!isFinishing()) {
                            showMarkers(withPlace);
                        }
                    }
                });
            }
        });
    }

    private void showMarkers(ArrayList<Expense> expenses) {
        located = expenses;
        map.clear();
        if (located.size() == 0) {
            Toast.makeText(this, R.string.map_no_locations, Toast.LENGTH_LONG).show();
            return;
        }

        String currency = getString(R.string.currency_sar);
        LatLngBounds.Builder bounds = new LatLngBounds.Builder();
        for (int i = 0; i < located.size(); i++) {
            Expense e = located.get(i);
            LatLng point = new LatLng(e.getLat(), e.getLng());
            String snippet = Money.format(e.getAmount(), currency);
            if (e.getPlaceName() != null) {
                snippet = snippet + " · " + e.getPlaceName();
            }
            map.addMarker(new MarkerOptions().position(point).title(e.getDescription()).snippet(snippet));
            bounds.include(point);
        }

        // The list is newest first, so the first one is the default for "Open in Maps".
        selected = new LatLng(located.get(0).getLat(), located.get(0).getLng());
        selectedLabel = located.get(0).getDescription();

        if (located.size() == 1) {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(selected, SINGLE_ZOOM));
        } else {
            // Show every marker at once. This fails if the map has no size yet; then zoom
            // to the newest expense instead of crashing.
            try {
                map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), BOUNDS_PADDING_PX));
            } catch (IllegalStateException e) {
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(selected, DEFAULT_ZOOM));
            }
        }
    }

    /** Implicit intent with a geo: URI (Lecture 5 + 13), checked with resolveActivity first. */
    private void openInMapsApp() {
        if (selected == null) {
            Toast.makeText(this, R.string.map_no_locations, Toast.LENGTH_SHORT).show();
            return;
        }
        String label = selectedLabel == null ? "" : Uri.encode(selectedLabel);
        String geo = String.format(Locale.US, "geo:%f,%f?q=%f,%f(%s)",
                selected.latitude, selected.longitude, selected.latitude, selected.longitude, label);
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(geo));
        if (intent.resolveActivity(getPackageManager()) != null) {
            startActivity(intent);
        } else {
            Toast.makeText(this, R.string.error_no_maps_app, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
