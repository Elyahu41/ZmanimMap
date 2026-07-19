package com.ej.zmanimmap;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import net.iakovlev.timeshape.TimeZoneEngine;

import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lazily initializes Timeshape's TimeZoneEngine on a background thread and caches it for the
 * rest of the process lifetime. Per Timeshape's own docs, cold initialization can take up to
 * ~20 seconds on a phone, so this must only happen once.
 */
public class TimeZoneLookup {

    public interface Callback {
        void onResult(@NonNull List<ZoneId> zoneIds);

        void onError(@NonNull Exception e);
    }

    private static volatile TimeZoneEngine engine;
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    private TimeZoneLookup() {
    }

    public static void queryAll(double latitude, double longitude, @NonNull Callback callback) {
        executor.execute(() -> {
            try {
                if (engine == null) {
                    synchronized (TimeZoneLookup.class) {
                        if (engine == null) {
                            engine = TimeZoneEngine.initialize();
                        }
                    }
                }
                List<ZoneId> zones = engine.queryAll(latitude, longitude);
                mainHandler.post(() -> callback.onResult(zones));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError(e));
            }
        });
    }
}