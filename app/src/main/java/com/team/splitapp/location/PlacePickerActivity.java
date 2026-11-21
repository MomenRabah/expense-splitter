package com.team.splitapp.location;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.team.splitapp.R;

/**
 * Tap the map to drop a pin, then "Use this place". Owner: Salam.
 * Started as a sub-activity for a result (Lecture 5): the picked place goes back to the
 * expense form in the result Intent extras.
 */
public class PlacePickerActivity extends AppCompatActivity implements OnMapReadyCallback {

    public static final String EXTRA_LAT = "lat";
    public static final String EXTRA_LNG = "lng";
    public static final String EXTRA_PLACE_NAME = "place_name";
    private static final String EXTRA_HAS_START = "has_start";

    private static final LatLng DEFAULT_CENTER = new LatLng(26.4207, 50.0888); // Dammam
    private static final float ZOOM = 13f;

    private GoogleMap map;
    private TextView textPlace;
    private Button buttonUse;

    private boolean hasPin = false;
    private double pinLat;
    private double pinLng;
    private String pinName;

    /** Pass the expense's current place to start there, or hasStart = false. */
    public static Intent newIntent(Context context, boolean hasStart, double lat, double lng) {
        Intent intent = new Intent(context, PlacePickerActivity.class);
        intent.putExtra(EXTRA_HAS_START, hasStart);
        intent.putExtra(EXTRA_LAT, lat);
        intent.putExtra(EXTRA_LNG, lng);
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_place_picker);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        textPlace = findViewById(R.id.text_place);
        buttonUse = findViewById(R.id.button_use_place);

        // Restore the pin after rotation, or start from the expense's current place.
        Bundle source = savedInstanceState != null ? savedInstanceState : getIntent().getExtras();
        if (source != null && source.getBoolean(EXTRA_HAS_START, false)) {
            hasPin = true;
            pinLat = source.getDouble(EXTRA_LAT);
            pinLng = source.getDouble(EXTRA_LNG);
            pinName = source.getString(EXTRA_PLACE_NAME);
        }
        showPinText();

        buttonUse.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent result = new Intent();
                result.putExtra(EXTRA_LAT, pinLat);
                result.putExtra(EXTRA_LNG, pinLng);
                result.putExtra(EXTRA_PLACE_NAME, pinName);
                setResult(RESULT_OK, result);
                finish();
            }
        });

        SupportMapFragment mapFragment =
                (SupportMapFragment) getSupportFragmentManager().findFragmentById(R.id.map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(EXTRA_HAS_START, hasPin);
        outState.putDouble(EXTRA_LAT, pinLat);
        outState.putDouble(EXTRA_LNG, pinLng);
        outState.putString(EXTRA_PLACE_NAME, pinName);
    }

    @Override
    public void onMapReady(GoogleMap googleMap) {
        map = googleMap;
        if (hasPin) {
            LatLng pin = new LatLng(pinLat, pinLng);
            map.addMarker(new MarkerOptions().position(pin));
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(pin, ZOOM));
        } else {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(DEFAULT_CENTER, ZOOM));
        }

        map.setOnMapClickListener(new GoogleMap.OnMapClickListener() {
            @Override
            public void onMapClick(LatLng point) {
                dropPin(point);
            }
        });
    }

    private void dropPin(LatLng point) {
        map.clear();
        map.addMarker(new MarkerOptions().position(point));
        hasPin = true;
        pinLat = point.latitude;
        pinLng = point.longitude;
        pinName = null;
        showPinText();

        // Turn the point into a name (Geocoder, Lecture 13).
        LocationHelper.findPlaceName(this, pinLat, pinLng, new LocationHelper.Callback() {
            @Override
            public void onLocationFound(double lat, double lng, String placeName) {
                // Ignore an old answer if the user has already tapped somewhere else.
                if (lat == pinLat && lng == pinLng) {
                    pinName = placeName;
                    showPinText();
                }
            }

            @Override
            public void onLocationError(int messageRes) {
            }
        });
    }

    private void showPinText() {
        buttonUse.setEnabled(hasPin && pinName != null);
        if (!hasPin) {
            textPlace.setText(R.string.picker_hint);
        } else if (pinName == null) {
            textPlace.setText(R.string.location_finding_name);
        } else {
            textPlace.setText(pinName);
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
