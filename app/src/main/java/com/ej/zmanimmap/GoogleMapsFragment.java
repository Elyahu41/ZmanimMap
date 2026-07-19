package com.ej.zmanimmap;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;
import com.kosherjava.zmanim.util.GeoLocation;

import java.util.Arrays;
import java.util.List;

public class GoogleMapsFragment extends SupportMapFragment implements OnMapReadyCallback {

    private Context context;
    private GoogleMap googleMap;
    private Marker currentLocationMarker;
    private Polyline straightPolyline;
    private Polyline geodesicPolyline;

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        this.context = context;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        getMapAsync(this);
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        googleMap = map;

        try {
            DisplayMetrics displayMetrics = new DisplayMetrics();
            requireActivity().getWindowManager().getDefaultDisplay().getMetrics(displayMetrics);
            int width = displayMetrics.widthPixels;
            int height = displayMetrics.heightPixels;
            googleMap.setPadding(width / 10, height / 10, width / 10, height / 10);
        } catch (IllegalStateException e) {
            e.printStackTrace();
        }

        googleMap.getUiSettings().setZoomControlsEnabled(true);
        googleMap.getUiSettings().setCompassEnabled(true);

        GeoLocation jerusalem = PresetCities.JERUSALEM.toGeoLocation();
        LatLng jerusalemLatLng = new LatLng(jerusalem.getLatitude(), jerusalem.getLongitude());
        googleMap.addMarker(new MarkerOptions().position(jerusalemLatLng).title("Jerusalem"));

        MapLocationViewModel viewModel = new ViewModelProvider(requireActivity()).get(MapLocationViewModel.class);
        viewModel.getCurrentLocation().observe(getViewLifecycleOwner(),
                location -> updateCurrentLocation(location, jerusalemLatLng));
    }

    private void updateCurrentLocation(GeoLocation location, LatLng jerusalemLatLng) {
        if (location == null || googleMap == null) return;

        LatLng current = new LatLng(location.getLatitude(), location.getLongitude());

        if (currentLocationMarker == null) {
            currentLocationMarker = googleMap.addMarker(new MarkerOptions().position(current).title("Current Location"));
        } else {
            currentLocationMarker.setPosition(current);
        }
        googleMap.moveCamera(CameraUpdateFactory.newLatLng(current));

        List<LatLng> points = Arrays.asList(current, jerusalemLatLng);

        if (straightPolyline == null) {
            straightPolyline = googleMap.addPolyline(new PolylineOptions().width(4.5f).color(Color.BLUE));
        }
        straightPolyline.setPoints(points);

        if (geodesicPolyline == null) {
            geodesicPolyline = googleMap.addPolyline(new PolylineOptions().width(4.5f).color(Color.GREEN));
            geodesicPolyline.setGeodesic(true);
        }
        geodesicPolyline.setPoints(points);
    }
}