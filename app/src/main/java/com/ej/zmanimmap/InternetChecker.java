package com.ej.zmanimmap;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

public class InternetChecker {

    public boolean isNetworkAvailable(Context context) {
        if (context == null) return false;

        // Get the ConnectivityManager system service
        ConnectivityManager connectivityManager = (ConnectivityManager)
                context.getSystemService(Context.CONNECTIVITY_SERVICE);

        if (connectivityManager != null) {
            // Get the currently active default data network
            Network activeNetwork = connectivityManager.getActiveNetwork();
            if (activeNetwork != null) {
                // Get the capabilities of the active network
                NetworkCapabilities capabilities = connectivityManager.getNetworkCapabilities(activeNetwork);
                if (capabilities != null) {
                    // Check for internet capability and a valid data transport type
                    boolean hasInternetCapability = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
                    boolean hasValidTransport = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET);

                    return hasInternetCapability && hasValidTransport;
                }
            }
        }
        return false;
    }
}
