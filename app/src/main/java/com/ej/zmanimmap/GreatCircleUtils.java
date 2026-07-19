package com.ej.zmanimmap;

import org.maplibre.geojson.LineString;
import org.maplibre.geojson.Point;

import java.util.ArrayList;
import java.util.List;

public class GreatCircleUtils {

    /**
     * Generates a Great Circle LineString between two points.
     *
     * @param start     The starting Point.
     * @param end       The ending Point.
     * @param numPoints The number of intermediate points to generate (higher = smoother curve).
     * @return A LineString representing the Great Circle path.
     */
    public static LineString createGreatCircle(Point start, Point end, int numPoints) {
        List<Point> points = new ArrayList<>();

        // Convert coordinates to radians
        double lat1 = Math.toRadians(start.latitude());
        double lon1 = Math.toRadians(start.longitude());
        double lat2 = Math.toRadians(end.latitude());
        double lon2 = Math.toRadians(end.longitude());

        // Calculate the angular distance between the two points (Haversine formula)
        double d = 2 * Math.asin(Math.sqrt(
                Math.pow(Math.sin((lat1 - lat2) / 2), 2) +
                        Math.cos(lat1) * Math.cos(lat2) * Math.pow(Math.sin((lon1 - lon2) / 2), 2)
        ));

        // Handle edge case where points are identical
        if (d == 0) {
            points.add(start);
            points.add(end);
            return LineString.fromLngLats(points);
        }

        // Generate the intermediate points
        for (int i = 0; i <= numPoints; i++) {
            double f = (double) i / numPoints;

            double a = Math.sin((1 - f) * d) / Math.sin(d);
            double b = Math.sin(f * d) / Math.sin(d);

            double x = a * Math.cos(lat1) * Math.cos(lon1) + b * Math.cos(lat2) * Math.cos(lon2);
            double y = a * Math.cos(lat1) * Math.sin(lon1) + b * Math.cos(lat2) * Math.sin(lon2);
            double z = a * Math.sin(lat1) + b * Math.sin(lat2);

            double lat = Math.atan2(z, Math.sqrt(Math.pow(x, 2) + Math.pow(y, 2)));
            double lon = Math.atan2(y, x);

            points.add(Point.fromLngLat(Math.toDegrees(lon), Math.toDegrees(lat)));
        }

        return LineString.fromLngLats(points);
    }
}
