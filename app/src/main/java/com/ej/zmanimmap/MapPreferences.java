package com.ej.zmanimmap;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

public class MapPreferences {

    private static final String PREFS_NAME = "map_settings";
    private static final String KEY_MAP_PROVIDER = "map_provider";

    @NonNull
    public static MapProviderType getProvider(@NonNull Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String stored = prefs.getString(KEY_MAP_PROVIDER, MapProviderType.MAPSFORGE.name());
        try {
            return MapProviderType.valueOf(stored);
        } catch (IllegalArgumentException e) {
            return MapProviderType.MAPSFORGE;
        }
    }

    public static void setProvider(@NonNull Context context, @NonNull MapProviderType provider) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_MAP_PROVIDER, provider.name())
                .apply();
    }
}