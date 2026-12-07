package com.team.splitapp.location;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.core.content.ContextCompat;

import com.team.splitapp.R;
import com.team.splitapp.util.AppExecutors;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Finds where the phone is and turns it into a place name, and searches places by name.
 *
 * Uses Android's built-in LocationManager and Geocoder (Lecture 13). Neither needs an API key.
 * The caller must ask for the location permission first (see hasPermission()).
 *
 *   LocationHelper.getCurrentLocation(context, new LocationHelper.Callback() {
 *       public void onLocationFound(double lat, double lng, String placeName) { ... }
 *       public void onLocationError(int messageRes) { ... }
 *   });
 */
public class LocationHelper {

    public static final int REQUEST_LOCATION_PERMISSION = 200;
    public static final String[] PERMISSIONS = {
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
    };

    /** Give up waiting for a fresh location after this long. */
    private static final long TIMEOUT_MS = 15000;
    /** A last-known location younger than this is good enough. */
    private static final long MAX_AGE_MS = 2 * 60 * 1000;
    /** How many places a search returns at most. */
    private static final int MAX_SEARCH_RESULTS = 5;

    /** Results always arrive on the UI thread. */
    public interface Callback {
        void onLocationFound(double lat, double lng, String placeName);

        void onLocationError(int messageRes);
    }

    public static boolean hasPermission(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static void getCurrentLocation(Context context, final Callback callback) {
        final Context appContext = context.getApplicationContext();
        if (!hasPermission(appContext)) {
            callback.onLocationError(R.string.location_permission_denied);
            return;
        }
        final LocationManager manager = (LocationManager) appContext.getSystemService(Context.LOCATION_SERVICE);
        if (manager == null) {
            callback.onLocationError(R.string.location_not_found);
            return;
        }

        // Network location is fast indoors; GPS is more precise but slower.
        String provider = null;
        if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            provider = LocationManager.NETWORK_PROVIDER;
        } else if (manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            provider = LocationManager.GPS_PROVIDER;
        }
        if (provider == null) {
            callback.onLocationError(R.string.location_disabled);
            return;
        }

        try {
            final Location last = manager.getLastKnownLocation(provider);
            if (last != null && System.currentTimeMillis() - last.getTime() < MAX_AGE_MS) {
                findPlaceName(appContext, last, callback);
                return;
            }

            // Ask for one fresh location; stop after the first one or after the timeout.
            final Handler handler = new Handler(Looper.getMainLooper());
            final OneShotListener listener = new OneShotListener(appContext, manager, handler, last, callback);
            manager.requestLocationUpdates(provider, 0, 0, listener, Looper.getMainLooper());
            handler.postDelayed(listener, TIMEOUT_MS);
        } catch (SecurityException e) {
            callback.onLocationError(R.string.location_permission_denied);
        }
    }

    /** Results of a place search, always on the UI thread. */
    public interface SearchCallback {
        void onPlacesFound(ArrayList<Address> places);

        void onSearchError(int messageRes);
    }

    /**
     * Forward geocoding (Lecture 13): turns a typed name such as "Riyadh Boulevard" into
     * places with coordinates. Runs on a background thread because Geocoder uses the network.
     */
    public static void searchPlaces(Context context, final String query, final SearchCallback callback) {
        final Context appContext = context.getApplicationContext();
        if (!Geocoder.isPresent()) {
            callback.onSearchError(R.string.error_no_geocoder);
            return;
        }
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                final ArrayList<Address> found = new ArrayList<>();
                int error = 0;
                try {
                    Geocoder geocoder = new Geocoder(appContext, Locale.getDefault());
                    List<Address> addresses = geocoder.getFromLocationName(query, MAX_SEARCH_RESULTS);
                    if (addresses != null) {
                        for (int i = 0; i < addresses.size(); i++) {
                            // Only keep results that have coordinates.
                            if (addresses.get(i).hasLatitude() && addresses.get(i).hasLongitude()) {
                                found.add(addresses.get(i));
                            }
                        }
                    }
                } catch (IOException e) {
                    error = R.string.search_failed; // no internet
                } catch (IllegalArgumentException e) {
                    error = R.string.search_no_results;
                }
                final int errorRes = error;
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        if (errorRes != 0) {
                            callback.onSearchError(errorRes);
                        } else {
                            callback.onPlacesFound(found);
                        }
                    }
                });
            }
        });
    }

    /** The short name shown for a search result, e.g. "Al Olaya, Riyadh". */
    public static String nameOf(Address address) {
        String name = shortName(address);
        if (name == null) {
            name = String.format(Locale.US, "%.5f, %.5f", address.getLatitude(), address.getLongitude());
        }
        return name;
    }

    /** Reverse geocoding (Lecture 13) on a background thread, because Geocoder can be slow. */
    private static void findPlaceName(final Context context, final Location location, final Callback callback) {
        AppExecutors.runInBackground(new Runnable() {
            @Override
            public void run() {
                String name = null;
                if (Geocoder.isPresent()) {
                    try {
                        Geocoder geocoder = new Geocoder(context, Locale.getDefault());
                        List<Address> addresses =
                                geocoder.getFromLocation(location.getLatitude(), location.getLongitude(), 1);
                        if (addresses != null && addresses.size() > 0) {
                            name = shortName(addresses.get(0));
                        }
                    } catch (IOException e) {
                        // No internet: fall back to the coordinates below.
                    }
                }
                if (name == null) {
                    name = String.format(Locale.US, "%.5f, %.5f", location.getLatitude(), location.getLongitude());
                }
                final String placeName = name;
                AppExecutors.runOnMainThread(new Runnable() {
                    @Override
                    public void run() {
                        callback.onLocationFound(location.getLatitude(), location.getLongitude(), placeName);
                    }
                });
            }
        });
    }

    /** "Al Olaya, Riyadh" style name from an address. */
    private static String shortName(Address address) {
        String first = address.getFeatureName();
        if (address.getThoroughfare() != null) {
            first = address.getThoroughfare();
        }
        if (address.getSubLocality() != null) {
            first = address.getSubLocality();
        }
        String city = address.getLocality();
        if (first != null && city != null && !first.equals(city)) {
            return first + ", " + city;
        }
        if (city != null) {
            return city;
        }
        if (first != null) {
            return first;
        }
        return address.getAddressLine(0);
    }

    /**
     * Waits for the first location update. Also a Runnable: if it runs (timeout) before any
     * update arrives, it uses the older last-known location or reports an error.
     */
    private static class OneShotListener implements LocationListener, Runnable {

        private Context context;
        private LocationManager manager;
        private Handler handler;
        private Location fallback;
        private Callback callback;
        private boolean done = false;

        OneShotListener(Context context, LocationManager manager, Handler handler,
                        Location fallback, Callback callback) {
            this.context = context;
            this.manager = manager;
            this.handler = handler;
            this.fallback = fallback;
            this.callback = callback;
        }

        @Override
        public void onLocationChanged(Location location) {
            if (done) {
                return;
            }
            finish();
            findPlaceName(context, location, callback);
        }

        /** Timeout. */
        @Override
        public void run() {
            if (done) {
                return;
            }
            finish();
            if (fallback != null) {
                findPlaceName(context, fallback, callback);
            } else {
                callback.onLocationError(R.string.location_not_found);
            }
        }

        private void finish() {
            done = true;
            handler.removeCallbacks(this);
            manager.removeUpdates(this);
        }

        // Older Android versions require these three methods to exist.
        @Override
        public void onStatusChanged(String provider, int status, Bundle extras) {
        }

        @Override
        public void onProviderEnabled(String provider) {
        }

        @Override
        public void onProviderDisabled(String provider) {
        }
    }
}
