package com.ej.zmanimmap;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.fragment.app.Fragment;

import org.mapsforge.core.graphics.Paint;
import org.mapsforge.core.graphics.Style;
import org.mapsforge.core.model.LatLong;
import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.android.util.AndroidUtil;
import org.mapsforge.map.android.view.MapView;
import org.mapsforge.map.datastore.MapDataStore;
import org.mapsforge.map.layer.cache.TileCache;
import org.mapsforge.map.layer.overlay.Marker;
import org.mapsforge.map.layer.renderer.TileRendererLayer;
import org.mapsforge.map.reader.MapFile;
import org.mapsforge.map.rendertheme.internal.MapsforgeThemes;
import org.mapsforge.map.layer.overlay.Polyline;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import com.kosherjava.zmanim.util.GeoLocation;
import androidx.lifecycle.ViewModelProvider;

public class MapsForgeFragment extends Fragment {

    private static final String TAG = "MapsForgeFragment";
    private MapView mapView;
    private Context context;
    private Marker currentLocationMarker;
    private Polyline straightPolyline;
    private Polyline geodesicPolyline;

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        this.context = context;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        AndroidGraphicFactory.createInstance(requireActivity().getApplication());

        mapView = new MapView(context);
        mapView.getMapScaleBar().setVisible(true);
        mapView.setBuiltInZoomControls(true);

        return mapView;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        File mapFile = getOrCopyMapFile("world.map");
        if (mapFile == null) {
            Log.w(TAG, "world.map not available — showing blank map");
            return;
        }

        TileCache tileCache = AndroidUtil.createTileCache(context, "mapcache",
                mapView.getModel().displayModel.getTileSize(), 1f,
                mapView.getModel().frameBufferModel.getOverdrawFactor());

        MapDataStore mapDataStore = new MapFile(mapFile);

        TileRendererLayer tileRendererLayer = new TileRendererLayer(
                tileCache,
                mapDataStore,
                mapView.getModel().mapViewPosition,
                AndroidGraphicFactory.INSTANCE
        );
        tileRendererLayer.setXmlRenderTheme(MapsforgeThemes.DEFAULT);
        mapView.getLayerManager().getLayers().add(tileRendererLayer);

        GeoLocation jerusalem = PresetCities.JERUSALEM.toGeoLocation();
        LatLong jerusalemLatLong = new LatLong(jerusalem.getLatitude(), jerusalem.getLongitude());

        Drawable drawable = AppCompatResources.getDrawable(context, R.drawable.place_marker_40);
        if (drawable != null) {
            org.mapsforge.map.layer.overlay.Marker jerusalemMarker = new org.mapsforge.map.layer.overlay.Marker(
                    jerusalemLatLong,
                    AndroidGraphicFactory.convertToBitmap(drawable),
                    0,
                    -drawable.getIntrinsicHeight() / 2
            );
            mapView.getLayerManager().getLayers().add(jerusalemMarker);

            // Placeholder position until the real location arrives via updateCurrentLocation()
            currentLocationMarker = new org.mapsforge.map.layer.overlay.Marker(
                    jerusalemLatLong,
                    AndroidGraphicFactory.convertToBitmap(drawable),
                    0,
                    -drawable.getIntrinsicHeight() / 2
            );
            mapView.getLayerManager().getLayers().add(currentLocationMarker);
        }

        Paint paintBlue = AndroidGraphicFactory.INSTANCE.createPaint();
        paintBlue.setStyle(Style.STROKE);
        paintBlue.setColor(Color.BLUE);
        paintBlue.setStrokeWidth(4.5f);
        straightPolyline = new Polyline(paintBlue, AndroidGraphicFactory.INSTANCE);
        mapView.getLayerManager().getLayers().add(straightPolyline);

        Paint paintGreen = AndroidGraphicFactory.INSTANCE.createPaint();
        paintGreen.setStyle(Style.STROKE);
        paintGreen.setColor(Color.GREEN);
        paintGreen.setStrokeWidth(4.5f);
        geodesicPolyline = new Polyline(paintGreen, AndroidGraphicFactory.INSTANCE);
        mapView.getLayerManager().getLayers().add(geodesicPolyline);

        mapView.setCenter(jerusalemLatLong);
        mapView.setZoomLevel((byte) 5);

        MapLocationViewModel viewModel = new ViewModelProvider(requireActivity()).get(MapLocationViewModel.class);
        viewModel.getCurrentLocation().observe(getViewLifecycleOwner(),
                location -> updateCurrentLocation(location, jerusalemLatLong));
    }

    private void updateCurrentLocation(GeoLocation location, LatLong jerusalemLatLong) {
        if (location == null || currentLocationMarker == null) return;

        LatLong current = new LatLong(location.getLatitude(), location.getLongitude());

        currentLocationMarker.setLatLong(current);

        List<LatLong> straightPoints = new ArrayList<>();
        straightPoints.add(current);
        straightPoints.add(jerusalemLatLong);
        straightPolyline.setPoints(straightPoints);

        geodesicPolyline.setPoints(generateGeodesicPoints(current, jerusalemLatLong, 50));

        mapView.setCenter(current);
        mapView.getLayerManager().redrawLayers();
    }

    private List<LatLong> generateGeodesicPoints(LatLong start, LatLong end, int segments) {
        List<LatLong> geodesicPoints = new ArrayList<>();

        double lat1 = Math.toRadians(start.latitude);
        double lon1 = Math.toRadians(start.longitude);
        double lat2 = Math.toRadians(end.latitude);
        double lon2 = Math.toRadians(end.longitude);

        // Calculate the angular distance between the points (Haversine)
        double d = 2 * Math.asin(Math.sqrt(Math.pow(Math.sin((lat1 - lat2) / 2), 2) +
                Math.cos(lat1) * Math.cos(lat2) * Math.pow(Math.sin((lon1 - lon2) / 2), 2)));

        for (int i = 0; i <= segments; i++) {
            double f = (double) i / segments; // Fraction of the path completed

            double a = Math.sin((1 - f) * d) / Math.sin(d);
            double b = Math.sin(f * d) / Math.sin(d);

            double x = a * Math.cos(lat1) * Math.cos(lon1) + b * Math.cos(lat2) * Math.cos(lon2);
            double y = a * Math.cos(lat1) * Math.sin(lon1) + b * Math.cos(lat2) * Math.sin(lon2);
            double z = a * Math.sin(lat1) + b * Math.sin(lat2);

            double latI = Math.atan2(z, Math.sqrt(Math.pow(x, 2) + Math.pow(y, 2)));
            double lonI = Math.atan2(y, x);

            geodesicPoints.add(new LatLong(Math.toDegrees(latI), Math.toDegrees(lonI)));
        }

        return geodesicPoints;
    }

    private File getOrCopyMapFile(String assetFileName) {
        File outFile = new File(context.getFilesDir(), assetFileName);
        if (outFile.exists()) {
            return outFile;
        }
        try (InputStream in = context.getAssets().open(assetFileName);
             OutputStream out = new FileOutputStream(outFile)) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = in.read(buffer)) != -1) {
                out.write(buffer, 0, bytesRead);
            }
            return outFile;
        } catch (IOException e) {
            Log.e(TAG, "Failed to copy " + assetFileName + " from assets", e);
            return null;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (mapView != null) {
            mapView.destroyAll();
        }
        AndroidGraphicFactory.clearResourceMemoryCache();
    }
}