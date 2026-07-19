package com.ej.zmanimmap;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import androidx.preference.PreferenceManager;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.kosherjava.zmanim.util.GeoLocation;

import java.io.IOException;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Resolves a {@link GeoLocation}: from the device's own location if permission is granted,
 * or — if not — via a chooser dialog offering to retry permission, type in a place name/zip
 * (Geocoder + Timeshape), or pick a preset city.
 * <p>
 * Must be constructed in onCreate() (or any point before STARTED) since it registers a
 * permission launcher.
 */
public class LocationResolver {

    private static final String TAG = "LocationResolver";

    public interface LocationResolverCallback {
        void onLocationResolved(@NonNull GeoLocation location);

        default void onCancelled() {
        }
    }

    private final AppCompatActivity activity;
    private final ActivityResultLauncher<String[]> permissionLauncher;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private LocationResolverCallback pendingCallback;

    public LocationResolver(@NonNull AppCompatActivity activity) {
        this.activity = activity;
        this.permissionLauncher = activity.registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(),
                result -> {
                    boolean granted = Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_FINE_LOCATION))
                            || Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_COARSE_LOCATION));
                    if (granted) {
                        resolveFromDeviceLocation();
                    } else {
                        Toast.makeText(activity, "Location permission denied", Toast.LENGTH_SHORT).show();
                        if (pendingCallback != null) {
                            showChooserDialog();
                        }
                    }
                });
    }

    /** Kicks off resolution. Shows dialogs as needed; the result (or cancellation) comes via callback. */
    public void choose(@NonNull LocationResolverCallback callback) {
        this.pendingCallback = callback;
        showChooserDialog();
    }

    /** Kicks off resolution. Shows dialogs as needed; the result (or cancellation) comes via callback. */
    public void resolve(@NonNull LocationResolverCallback callback) {
        this.pendingCallback = callback;
        if (isFirstRun()) {
            permissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}
            );
        } else if (hasLocationPermission()) {
            resolveFromDeviceLocation();
        } else {
            showChooserDialog();
        }
    }

    private boolean isFirstRun() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        boolean isFirstRun = prefs.getBoolean("first_run", true);
        if (isFirstRun) {
            prefs.edit().putBoolean("first_run", false).apply();
        }
        return isFirstRun;
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    // ---------- Device location ----------

    private void resolveFromDeviceLocation() {
        LocationManager locationManager = (LocationManager) activity.getSystemService(Context.LOCATION_SERVICE);
        if (locationManager == null) {
            showChooserDialog();
            return;
        }

        Location best = getBestLastKnownLocation(locationManager);
        if (best != null) {
            deliverDeviceLocation(best.getLatitude(), best.getLongitude());
            return;
        }
        requestSingleLocationUpdate(locationManager);
    }

    private Location getBestLastKnownLocation(LocationManager locationManager) {
        Location best = null;
        for (String provider : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
            try {
                Location candidate = locationManager.getLastKnownLocation(provider);
                if (candidate != null && (best == null || candidate.getTime() > best.getTime())) {
                    best = candidate;
                }
            } catch (SecurityException | IllegalArgumentException e) {
                Log.w(TAG, "Couldn't read last known location for " + provider, e);
            }
        }
        return best;
    }

    private void requestSingleLocationUpdate(LocationManager locationManager) {
        String provider = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
                ? LocationManager.GPS_PROVIDER
                : LocationManager.NETWORK_PROVIDER;

        if (!locationManager.isProviderEnabled(provider)) {
            showChooserDialog();
            return;
        }

        LocationListener listener = new LocationListener() {
            @Override
            public void onLocationChanged(@NonNull Location location) {
                locationManager.removeUpdates(this);
                deliverDeviceLocation(location.getLatitude(), location.getLongitude());
            }

            @Override
            public void onStatusChanged(String provider, int status, Bundle extras) {
            }

            @Override
            public void onProviderEnabled(@NonNull String provider) {
            }

            @Override
            public void onProviderDisabled(@NonNull String provider) {
            }
        };

        try {
            locationManager.requestLocationUpdates(provider, 0, 0, listener, Looper.getMainLooper());
            mainHandler.postDelayed(() -> {
                locationManager.removeUpdates(listener);
                if (pendingCallback != null) {
                    showChooserDialog();
                }
            }, 15_000);
        } catch (SecurityException e) {
            showChooserDialog();
        }
    }

    private void deliverDeviceLocation(double latitude, double longitude) {
        new Thread(() -> {
            String name = reverseGeocode(latitude, longitude);
            activity.runOnUiThread(() ->
                    deliver(new GeoLocation(name, latitude, longitude, ZoneId.systemDefault())));
        }).start();
    }

    private String reverseGeocode(double latitude, double longitude) {
        if (!Geocoder.isPresent()) {
            return formatLatLong(latitude, longitude);
        }
        try {
            Geocoder geocoder = new Geocoder(activity, Locale.getDefault());
            // sync overload is fine — we're already off the main thread
            List<Address> results = geocoder.getFromLocation(latitude, longitude, 1);
            if (results != null && !results.isEmpty()) {
                Address address = results.get(0);
                if (address.getLocality() != null) {
                    return address.getLocality();
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Reverse geocoding failed for device location", e);
        }
        return formatLatLong(latitude, longitude);
    }

    // ---------- Chooser: 3 options ----------

    private void showChooserDialog() {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dpToPx(24), dpToPx(16), dpToPx(24), dpToPx(16)); // Slightly wider side padding
        layout.setGravity(Gravity.CENTER);

        // Layout parameters to add spacing between buttons
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        buttonParams.setMargins(0, 0, 0, dpToPx(8)); // 8dp margin at the bottom of each button

        TextView textView = new TextView(activity);
        textView.setText("Choose how the app should find your location");
        textView.setPadding(0, dpToPx(8), 0, dpToPx(16)); // More bottom padding to separate from buttons
        textView.setGravity(Gravity.CENTER);
        textView.setTextSize(16);
        textView.setTypeface(Typeface.DEFAULT_BOLD);

        // Ask the active theme: "What is your current colorOnSurface?"
        int dynamicTextColor = MaterialColors.getColor(activity, com.google.android.material.R.attr.colorOnSurface, Color.BLACK);
        textView.setTextColor(dynamicTextColor);
        layout.addView(textView);

        Button button = new MaterialButton(activity);
        button.setText("Use My Location");
        button.setLayoutParams(buttonParams);
        layout.addView(button);

        Button button2 = new MaterialButton(activity);
        button2.setText("Enter a Location");
        button2.setLayoutParams(buttonParams);
        layout.addView(button2);

        Button button3 = new MaterialButton(activity);
        button3.setText("Choose a Preset City");
        button3.setLayoutParams(buttonParams); // Bottom margin isn't strictly needed on the last one, but it's safe
        layout.addView(button3);

        ScrollView scrollView = new ScrollView(activity);
        scrollView.addView(layout);

        AlertDialog builder = new MaterialAlertDialogBuilder(activity)
                .setTitle("Set Location")
                .setView(scrollView)
                .setPositiveButton("Cancel", (d, w) -> {
                    if (pendingCallback != null) pendingCallback.onCancelled();
                })
                .setOnCancelListener(d -> {
                    if (pendingCallback != null) pendingCallback.onCancelled();
                })
                .show();

        button.setOnClickListener(v -> {
            permissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}
            );
            builder.dismiss();
        });
        button2.setOnClickListener(v -> {
            showEnterLocationDialog();
            builder.dismiss();
        });
        button3.setOnClickListener(v -> {
            showPresetCityDialog();
            builder.dismiss();
        });
    }

    // ---------- Enter a name / zip ----------

    private void showEnterLocationDialog() {
        EditText input = new EditText(activity);
        input.setHint("City, address, or zip code");
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        int pad = dpToPx(20);
        input.setPadding(pad, pad, pad, pad);

        new MaterialAlertDialogBuilder(activity)
                .setTitle("Enter a Location")
                .setView(input)
                .setPositiveButton("Search", (dialog, which) -> {
                    String query = input.getText().toString().trim();
                    if (!query.isEmpty()) {
                        geocodeAndLookUpTimeZone(query);
                    }
                })
                .setNegativeButton("Back", (dialog, which) -> {
                    showChooserDialog();
                })
                .setOnCancelListener(d -> {
                    if (pendingCallback != null) pendingCallback.onCancelled();
                })
                .show();
    }

    private void geocodeAndLookUpTimeZone(String query) {
        AtomicReference<AlertDialog> progress =
                new AtomicReference<>(showProgressDialog("Looking up location…"));

        new Thread(() -> {
            try {
                if (!Geocoder.isPresent()) {
                    activity.runOnUiThread(() -> showError("Geocoder not available on this device. Can not get location name."));
                    return;
                }
                Geocoder geocoder = new Geocoder(activity, Locale.getDefault());
                // sync overload is fine — we're already off the main thread
                List<Address> results = geocoder.getFromLocationName(query, 1);

                if (results == null || results.isEmpty()) {
                    activity.runOnUiThread(() -> {
                        progress.get().dismiss();
                        showError("Couldn't find that location. Try a different search.");
                    });
                    return;
                }

                Address address = results.get(0);
                double lat = address.getLatitude();
                double lon = address.getLongitude();
                String name = address.getLocality() != null ? address.getLocality() : query;

                activity.runOnUiThread(() -> {
                    progress.get().dismiss();
                    progress.set(showProgressDialog("Determining time zone… this can take up to 20 seconds the first time"));

                    TimeZoneLookup.queryAll(lat, lon, new TimeZoneLookup.Callback() {
                        @Override
                        public void onResult(@NonNull List<ZoneId> zoneIds) {
                            progress.get().dismiss();
                            if (zoneIds.isEmpty()) {
                                showError("Couldn't determine a time zone for that location.");
                            } else if (zoneIds.size() == 1) {
                                deliver(new GeoLocation(name, lat, lon, zoneIds.get(0)));
                            } else {
                                showTimeZoneChooserDialog(name, lat, lon, zoneIds);
                            }
                        }

                        @Override
                        public void onError(@NonNull Exception e) {
                            progress.get().dismiss();
                            Log.e(TAG, "Timeshape lookup failed", e);
                            showError("Time zone lookup failed.");
                        }
                    });
                });
            } catch (IOException e) {
                Log.w(TAG, "Geocoding failed for query: " + query, e);
                activity.runOnUiThread(() -> {
                    progress.get().dismiss();
                    showError("Location search failed. Check your connection and try again.");
                });
            }
        }).start();
    }

    private void showTimeZoneChooserDialog(String name, double lat, double lon, List<ZoneId> zoneIds) {
        String[] labels = new String[zoneIds.size()];
        for (int i = 0; i < zoneIds.size(); i++) {
            labels[i] = zoneIds.get(i).getId();
        }
        new MaterialAlertDialogBuilder(activity)
                .setTitle("Multiple Time Zones Found")
                .setItems(labels, (dialog, which) ->
                        deliver(new GeoLocation(name, lat, lon, zoneIds.get(which))))
                .setOnCancelListener(d -> {
                    if (pendingCallback != null) pendingCallback.onCancelled();
                })
                .show();
    }

    // ---------- Preset city ----------

    private void showPresetCityDialog() {
        List<PresetCities.PresetCity> cities = PresetCities.ALL;
        String[] names = new String[cities.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = cities.get(i).name;
        }
        new MaterialAlertDialogBuilder(activity)
                .setTitle("Choose a City")
                .setItems(names, (dialog, which) -> deliver(cities.get(which).toGeoLocation()))
                .setNegativeButton("Back", (dialog, which) -> showChooserDialog())
                .setOnCancelListener(d -> {
                    if (pendingCallback != null) pendingCallback.onCancelled();
                })
                .show();
    }

    // ---------- Shared helpers ----------

    private void showError(String message) {
        new MaterialAlertDialogBuilder(activity)
                .setTitle("Error")
                .setMessage(message)
                .setPositiveButton("Try Again", (d, w) -> showChooserDialog())
                .setNegativeButton("Cancel", (d, w) -> {
                    if (pendingCallback != null) pendingCallback.onCancelled();
                })
                .setOnCancelListener(d -> {
                    if (pendingCallback != null) pendingCallback.onCancelled();
                })
                .show();
    }

    private AlertDialog showProgressDialog(String message) {
        int pad = dpToPx(24);

        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        layout.setPadding(pad, pad, pad, pad);

        ProgressBar progressBar = new ProgressBar(activity);
        layout.addView(progressBar);

        TextView textView = new TextView(activity);
        textView.setText(message);
        textView.setPadding(dpToPx(16), 0, 0, 0);
        layout.addView(textView);

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setView(layout)
                .setCancelable(false)
                .create();
        dialog.show();
        return dialog;
    }

    private int dpToPx(int dp) {
        return (int) (dp * activity.getResources().getDisplayMetrics().density);
    }

    private void deliver(GeoLocation location) {
        if (pendingCallback != null) {
            location.setZoneId(finalizeZoneId(location.getZoneId()));
            pendingCallback.onLocationResolved(location);
        }
    }

    private ZoneId finalizeZoneId(ZoneId zoneId) {
        if (zoneId.getId().equals("Asia/Gaza") || zoneId.getId().equals("Asia/Hebron")) {
            return ZoneId.of("Asia/Jerusalem");
        }
        return zoneId;
    }

    public static String formatLatLong(double latitude, double longitude) {
        return String.format(Locale.getDefault(), "Lat: %.5f, Long: %.5f", latitude, longitude);
    }
}