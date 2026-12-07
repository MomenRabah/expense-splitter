package com.team.splitapp.location;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import com.team.splitapp.R;
import com.team.splitapp.model.Expense;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Shows places in the phone's own maps app with implicit intents (Lecture 5 + Lecture 13).
 *
 * We do not draw a map inside SplitApp, so no Google Maps API key is needed: the maps app
 * that is already on the phone (Google Maps, Waze, ...) draws it for us.
 */
public class MapIntents {

    /** Google Maps shows at most this many stops in one route link (start + 8 stops + end). */
    private static final int MAX_ROUTE_POINTS = 10;

    /**
     * One place with a pin and a label:  geo:24.71,46.67?q=24.71,46.67(Dinner)
     * Every maps app understands the geo: scheme.
     */
    public static void openPlace(Activity activity, double lat, double lng, String label) {
        String text = label == null ? "" : Uri.encode(label);
        String geo = String.format(Locale.US, "geo:%f,%f?q=%f,%f(%s)", lat, lng, lat, lng, text);
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(geo));
        startIfPossible(activity, intent);
    }

    /**
     * Every place of the trip in one route, oldest expense first. The link is a normal
     * Google Maps web address (no key needed): it opens in the Google Maps app if it is
     * installed, otherwise in the browser.
     *
     * The list comes newest first from the database, so it is read backwards.
     */
    public static void openRoute(Activity activity, ArrayList<Expense> places) {
        if (places.size() == 1) {
            Expense only = places.get(0);
            openPlace(activity, only.getLat(), only.getLng(), only.getDescription());
            return;
        }

        // Take the oldest places, up to the limit.
        ArrayList<String> points = new ArrayList<>();
        for (int i = places.size() - 1; i >= 0 && points.size() < MAX_ROUTE_POINTS; i--) {
            Expense e = places.get(i);
            points.add(String.format(Locale.US, "%f,%f", e.getLat(), e.getLng()));
        }

        String url = "https://www.google.com/maps/dir/?api=1"
                + "&origin=" + points.get(0)
                + "&destination=" + points.get(points.size() - 1);
        if (points.size() > 2) {
            String stops = "";
            for (int i = 1; i < points.size() - 1; i++) {
                if (i > 1) {
                    stops = stops + "|";
                }
                stops = stops + points.get(i);
            }
            url = url + "&waypoints=" + Uri.encode(stops);
        }
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        startIfPossible(activity, intent);
    }

    /** Resolve test before every implicit intent (Lecture 5). */
    private static void startIfPossible(Activity activity, Intent intent) {
        if (intent.resolveActivity(activity.getPackageManager()) != null) {
            activity.startActivity(intent);
        } else {
            Toast.makeText(activity, R.string.error_no_maps_app, Toast.LENGTH_LONG).show();
        }
    }
}
