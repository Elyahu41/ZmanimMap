package com.ej.zmanimmap;

import com.kosherjava.zmanim.util.GeoLocation;

import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;

public class PresetCities {

    public static final PresetCity JERUSALEM = new PresetCity("Jerusalem", 31.7683, 35.2137, "Asia/Jerusalem");

    public static final List<PresetCity> ALL = Arrays.asList(
            JERUSALEM,
            new PresetCity("Bnei Brak", 32.0807, 34.8338, "Asia/Jerusalem"),
            new PresetCity("Tel Aviv", 32.0853, 34.7818, "Asia/Jerusalem"),
            new PresetCity("Brooklyn, NY", 40.6782, -73.9442, "America/New_York"),
            new PresetCity("Lakewood, NJ", 40.0979, -74.2179, "America/New_York"),
            new PresetCity("Miami, FL", 25.7617, -80.1918, "America/New_York"),
            new PresetCity("Los Angeles, CA", 34.0522, -118.2437, "America/Los_Angeles"),
            new PresetCity("London, UK", 51.5072, -0.1276, "Europe/London"),
            new PresetCity("Antwerp, Belgium", 51.2194, 4.4025, "Europe/Brussels"),
            new PresetCity("Montreal, Canada", 45.5019, -73.5674, "America/Toronto"),
            new PresetCity("Toronto, Canada", 43.6532, -79.3832, "America/Toronto"),
            new PresetCity("Melbourne, Australia", -37.8136, 144.9631, "Australia/Melbourne")
    );

    private PresetCities() {
    }

    public static class PresetCity {
        public final String name;
        public final double latitude;
        public final double longitude;
        public final ZoneId zoneId;

        PresetCity(String name, double latitude, double longitude, String zoneId) {
            this.name = name;
            this.latitude = latitude;
            this.longitude = longitude;
            this.zoneId = ZoneId.of(zoneId);
        }

        public GeoLocation toGeoLocation() {
            return new GeoLocation(name, latitude, longitude, zoneId);
        }
    }
}