package com.ej.zmanimmap;

import com.kosherjava.zmanim.util.GeoLocation;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

/** Activity-scoped, shared by MainActivity and whichever map fragment is currently active. */
public class MapLocationViewModel extends ViewModel {

    private final MutableLiveData<GeoLocation> currentLocation = new MutableLiveData<>();

    public LiveData<GeoLocation> getCurrentLocation() {
        return currentLocation;
    }

    public void setCurrentLocation(GeoLocation location) {
        currentLocation.setValue(location);
    }
}