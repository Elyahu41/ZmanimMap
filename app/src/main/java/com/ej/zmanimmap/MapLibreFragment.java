package com.ej.zmanimmap;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.fragment.app.Fragment;

import org.maplibre.android.MapLibre;
import org.maplibre.android.annotations.Marker;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.location.LocationComponent;
import org.maplibre.android.location.LocationComponentActivationOptions;
import org.maplibre.android.location.modes.CameraMode;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.style.layers.LineLayer;
import org.maplibre.android.style.layers.PropertyFactory;
import org.maplibre.android.style.sources.GeoJsonSource;
import org.maplibre.geojson.Feature;
import org.maplibre.geojson.LineString;
import org.maplibre.geojson.Point;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import com.kosherjava.zmanim.util.GeoLocation;
import androidx.lifecycle.ViewModelProvider;
import java.util.Arrays;

public class MapLibreFragment extends Fragment {

    private MapView mapView;
    private Context context;
    private MapLibreMap maplibreMap;
    private Marker currentLocationMarker;
    private GeoJsonSource blueLineSource;
    private GeoJsonSource greenLineSource;

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        this.context = context;
        MapLibre.getInstance(context);// MapLibre initialization can happen as soon as context is available
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        mapView = new MapView(context);
        return mapView;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        mapView.onCreate(savedInstanceState);

        GeoLocation jerusalem = PresetCities.JERUSALEM.toGeoLocation();
        LatLng jerusalemLatLng = new LatLng(jerusalem.getLatitude(), jerusalem.getLongitude());
        Point jerusalemPoint = Point.fromLngLat(jerusalem.getLongitude(), jerusalem.getLatitude());

        // Ensure the heavy MBTiles data file is copied to local app storage
        File localMapData = copyAssetToInternal("OAM-World-1-8-min-J80.mbtiles");

        mapView.getMapAsync(map -> {
            maplibreMap = map;

            String styleJson = loadAssetAsString("offline_style.json");
            String localMbtilesUri = "mbtiles://" + localMapData.getAbsolutePath();
            if (styleJson != null) {
                styleJson = styleJson.replace("https://demotiles.maplibre.org/tiles/tiles.json", localMbtilesUri);
            }

            maplibreMap.setStyle(new org.maplibre.android.maps.Style.Builder().fromJson(styleJson), style -> {
                maplibreMap.addMarker(new org.maplibre.android.annotations.MarkerOptions()
                        .position(jerusalemLatLng)
                        .title("Jerusalem"));
                enableLocationComponent(maplibreMap, style);

                // Placeholder degenerate lines until the real location arrives via updateCurrentLocation()
                LineString straightLine = LineString.fromLngLats(Arrays.asList(jerusalemPoint, jerusalemPoint));
                blueLineSource = new GeoJsonSource("blue-line-source", Feature.fromGeometry(straightLine));
                style.addSource(blueLineSource);
                LineLayer blueLineLayer = new LineLayer("blue-line-layer", "blue-line-source");
                blueLineLayer.setProperties(
                        PropertyFactory.lineWidth(4.5f),
                        PropertyFactory.lineColor(Color.BLUE)
                );
                style.addLayer(blueLineLayer);

                LineString greatCircleLine = GreatCircleUtils.createGreatCircle(jerusalemPoint, jerusalemPoint, 100);
                greenLineSource = new GeoJsonSource("green-line-source", Feature.fromGeometry(greatCircleLine));
                style.addSource(greenLineSource);
                LineLayer greenLineLayer = new LineLayer("green-line-layer", "green-line-source");
                greenLineLayer.setProperties(
                        PropertyFactory.lineWidth(4.5f),
                        PropertyFactory.lineColor(Color.GREEN)
                );
                style.addLayer(greenLineLayer);

                MapLocationViewModel viewModel = new ViewModelProvider(requireActivity()).get(MapLocationViewModel.class);
                viewModel.getCurrentLocation().observe(getViewLifecycleOwner(),
                        location -> updateCurrentLocation(location, jerusalemPoint));
            });

            maplibreMap.setMaxZoomPreference(2.0);
        });
    }

    private void updateCurrentLocation(GeoLocation location, Point jerusalemPoint) {
        if (location == null || maplibreMap == null) return;

        LatLng current = new LatLng(location.getLatitude(), location.getLongitude());
        Point currentPoint = Point.fromLngLat(location.getLongitude(), location.getLatitude());

        if (currentLocationMarker == null) {
            currentLocationMarker = maplibreMap.addMarker(new org.maplibre.android.annotations.MarkerOptions()
                    .position(current)
                    .title("Current Location"));
        } else {
            currentLocationMarker.setPosition(current);
        }

        if (blueLineSource != null) {
            blueLineSource.setGeoJson(LineString.fromLngLats(Arrays.asList(currentPoint, jerusalemPoint)));
        }
        if (greenLineSource != null) {
            greenLineSource.setGeoJson(GreatCircleUtils.createGreatCircle(currentPoint, jerusalemPoint, 100));
        }

        maplibreMap.setCameraPosition(new CameraPosition.Builder().target(current).zoom(2.0).build());
    }

    private void enableLocationComponent(@NonNull org.maplibre.android.maps.MapLibreMap maplibreMap, @NonNull org.maplibre.android.maps.Style loadedMapStyle) {
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            LocationComponent locationComponent = maplibreMap.getLocationComponent();

            // Configure the engine to actively poll device GPS coordinates
            LocationComponentActivationOptions activationOptions = LocationComponentActivationOptions.builder(context, loadedMapStyle)
                    .useDefaultLocationEngine(true)
                    .build();

            locationComponent.activateLocationComponent(activationOptions);
            locationComponent.setLocationComponentEnabled(true);

            // Tells the camera to center over the user's location puck
            locationComponent.setCameraMode(CameraMode.TRACKING);
        }
    }

    // Helper method to read an asset file into a String
    private String loadAssetAsString(String fileName) {
        try {
            InputStream is = context.getAssets().open(fileName);
            int size = is.available();
            byte[] buffer = new byte[size];
            is.read(buffer);
            is.close();
            return new String(buffer, "UTF-8");
        } catch (IOException ex) {
            Log.e("MapLibreFragment", "Error reading style JSON", ex);
            return null;
        }
    }

    // Helper method to copy raw assets over to files directory so the MapLibre core can read it
    private File copyAssetToInternal(String fileName) {
        File outputFile = new File(context.getFilesDir(), fileName);
        if (!outputFile.exists()) {
            try (InputStream is = context.getAssets().open(fileName);
                 OutputStream os = new FileOutputStream(outputFile)) {
                byte[] buffer = new byte[1024];
                int length;
                while ((length = is.read(buffer)) > 0) {
                    os.write(buffer, 0, length);
                }
            } catch (IOException e) {
                Log.e("MapLibreFragment", "Error copying asset file: " + fileName, e);
            }
        }
        return outputFile;
    }

    // --- Critical Fragment Lifecycle Bindings ---

    @Override
    public void onStart() {
        super.onStart();
        if (mapView != null) mapView.onStart();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
    }

    @Override
    public void onPause() {
        if (mapView != null) mapView.onPause();
        super.onPause();
    }

    @Override
    public void onStop() {
        if (mapView != null) mapView.onStop();
        super.onStop();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (mapView != null) mapView.onSaveInstanceState(outState);
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        if (mapView != null) mapView.onLowMemory();
    }

    @Override
    public void onDestroyView() {
        // Destroy the map view inside onDestroyView to prevent memory leaks when fragments are backstacked
        if (mapView != null) {
            mapView.onDestroy();
            mapView = null;
        }
        super.onDestroyView();
    }
}