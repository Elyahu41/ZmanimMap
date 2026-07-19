package com.ej.zmanimmap;

import android.content.SharedPreferences;
import android.os.Bundle;
import androidx.preference.PreferenceManager;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.kosherjava.zmanim.util.GeoLocation;

import java.time.ZoneId;
import java.util.Objects;

public class MainActivity extends AppCompatActivity {

    private SharedPreferences prefs;
    private LocationResolver locationResolver;
    private MapLocationViewModel locationViewModel;
    private ZmanimAdapter zmanimAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        prefs = PreferenceManager.getDefaultSharedPreferences(this);
        locationResolver = new LocationResolver(this);
        locationViewModel = new ViewModelProvider(this).get(MapLocationViewModel.class);
        initTopBar();
        initZmanimList();
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        if (savedInstanceState == null) {
            loadMapFragment(MapPreferences.getProvider(this));
            GeoLocation location = null;
            if (locationViewModel.getCurrentLocation().getValue() == null) {
                location = new GeoLocation(
                        prefs.getString("location_name", "Lat: 0.0, Long: 0.0"),
                        prefs.getFloat("latitude", 0),
                        prefs.getFloat("longitude", 0),
                        ZoneId.of(prefs.getString("zone_id", ZoneId.systemDefault().getId()))
                );
                locationViewModel.setCurrentLocation(location);
            }
            if (location == null || location.getLocationName().equals("Lat: 0.0, Long: 0.0")) {
                resolveLocation();
            }
        }

        locationViewModel.getCurrentLocation().observe(this, location -> {
            if (location != null) {
                setToolbarLocationName(location);
                zmanimAdapter.submitList(ZmanimFactory.calculate(location), location.getZoneId());
            }
        });

        if (!new InternetChecker().isNetworkAvailable(this)) {
            Toast.makeText(this, "No internet connection. Location name will be displayed as 'Lat, Long'", Toast.LENGTH_SHORT).show();
        }
    }

    private void initZmanimList() {
        RecyclerView recyclerView = findViewById(R.id.zmanim_recycler_view);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        zmanimAdapter = new ZmanimAdapter();
        recyclerView.setAdapter(zmanimAdapter);
    }

    private void setToolbarLocationName(GeoLocation location) {
        MaterialToolbar toolbar = findViewById(R.id.topAppBar);
        toolbar.setTitle(location.getLocationName());
    }

    private void resolveLocation() {
        locationResolver.resolve(location -> {
            setToolbarLocationName(location);
            locationViewModel.setCurrentLocation(location);
            saveLocation(location);
        });
    }

    private void saveLocation(GeoLocation location) {
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString("location_name", location.getLocationName());
        editor.putFloat("latitude", (float) location.getLatitude());
        editor.putFloat("longitude", (float) location.getLongitude());
        editor.putString("zone_id", location.getZoneId().getId());
        editor.apply();
    }

    private void initTopBar() {
        MaterialToolbar toolbar = findViewById(R.id.topAppBar);
        toolbar.setOnClickListener(l -> new MaterialAlertDialogBuilder(this)
                .setTitle("Location Details")
                .setMessage(Objects.requireNonNull(locationViewModel.getCurrentLocation().getValue()).toString())
                .setPositiveButton("Refresh", (dialog, which) -> resolveLocation())
                .setNegativeButton("Dismiss", (dialog, which) -> dialog.dismiss())
                .show());
        toolbar.setOnMenuItemClickListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.change_location) {
                locationResolver.choose(location -> {
                    toolbar.setTitle(location.getLocationName());
                    locationViewModel.setCurrentLocation(location);
                });
                return true;
            }
            if (itemId == R.id.change_map) {
                if (MapPreferences.getProvider(this) == MapProviderType.GOOGLE_MAPS) {
                    MapPreferences.setProvider(this, MapProviderType.MAPS_LIBRE);
                    loadMapFragment(MapProviderType.MAPS_LIBRE);
                    return true;
                }
                if (MapPreferences.getProvider(this) == MapProviderType.MAPSFORGE) {
                    MapPreferences.setProvider(this, MapProviderType.GOOGLE_MAPS);
                    loadMapFragment(MapProviderType.GOOGLE_MAPS);
                    return true;
                } else {
                    MapPreferences.setProvider(this, MapProviderType.MAPSFORGE);
                    loadMapFragment(MapProviderType.MAPSFORGE);
                }
                return true;
            }
            if (itemId == R.id.settings) {
                // TODO
                return true;
            }
            if (itemId == R.id.about) {
                new MaterialAlertDialogBuilder(this)
                        .setTitle("About")
                        .setView(R.layout.about_dialog)
                        .setPositiveButton("OK", (dialog, which) -> dialog.dismiss())
                        .show();
                return true;
            }
            return false;
        });
    }

    private void loadMapFragment(MapProviderType provider) {
        Fragment mapFragment = provider == MapProviderType.GOOGLE_MAPS
                ? new GoogleMapsFragment()
                : provider == MapProviderType.MAPS_LIBRE
                ? new MapLibreFragment()
                : new MapsForgeFragment();

        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.map_container, mapFragment)
                .commit();
    }
}