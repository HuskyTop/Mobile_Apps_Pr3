package com.example.task112.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

// Checks device network availability via ConnectivityManager before executing HTTP calls
class NetworkConnectivityMonitor(context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    fun isConnected(forceOfflineSimulation: Boolean = false): Boolean {
        if (forceOfflineSimulation) return false

        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false

        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}