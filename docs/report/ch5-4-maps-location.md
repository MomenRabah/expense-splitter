# Chapter 5.4: Maps and location (draft)

Writer: Salam. Rubric rows: Maps and location, Intents (geo:).

## What it does

- **Use my location** in the expense form finds where the phone is and fills in a place name.
- **Pick on map** opens a map; tap to drop a pin, then **Use this place**.
- **Trip map** (group menu) shows a marker for every expense that has a place. Tap a marker to see its description and amount; **Open in Maps** opens it in a maps app.
- In airplane mode the map shows an offline banner; places are still saved.

## Techniques used

| Technique | Where |
|---|---|
| Google Maps SDK, `SupportMapFragment` declared as a static `<fragment>` in XML (Lectures 7 + 13) | `activity_map.xml`, `activity_place_picker.xml` |
| `OnMapReadyCallback`, `MarkerOptions` with title and snippet, `CameraUpdateFactory` | `MapActivity`, `PlacePickerActivity` |
| `LatLngBounds` to fit every marker | `MapActivity.showMarkers()` |
| Map click listener | `PlacePickerActivity.dropPin()` |
| `LocationManager` + runtime permission (`ACCESS_FINE/COARSE_LOCATION`) | `LocationHelper.getCurrentLocation()` |
| Reverse geocoding with `Geocoder` on a worker thread (Lecture 13) | `LocationHelper.findPlaceName()` |
| Sub-activity for a result (Lecture 5) | Expense form → `startActivityForResult(PlacePickerActivity)` → `onActivityResult` |
| Implicit intent with a `geo:` URI + resolve test + `<queries>` | `MapActivity.openInMapsApp()` |
| Dynamic broadcast receiver registered in `onStart` / `onStop` (Lecture 10-11) | `AirplaneModeReceiver` on the trip map |
| API key kept out of Git | `local.properties` → `manifestPlaceholders` → manifest `meta-data` |

**Note:** The plan named `FusedLocationProviderClient`. We used Android's built-in `LocationManager` instead, because it needs no extra Google library and matches the lectures. It still returns the current position and falls back to the last known one.

## Robustness (test T9)

| Case | Result |
|---|---|
| Location permission denied | Message explains; the expense can be saved without a place |
| Location turned off in settings | "Location is turned off in the phone settings." |
| No fix within 15 seconds | Uses the last known position, or explains |
| No internet for the place name | Shows the coordinates instead of a name |
| No maps app for Open in Maps | Message instead of a crash |
| Airplane mode on the trip map | Offline banner appears and disappears live |

## Screenshots to add

- [ ] Trip map with the demo group's two markers, one info window open
- [ ] Place picker with a dropped pin and its name
- [ ] Offline banner in airplane mode
- [ ] The location permission dialog, and the message after denying it
