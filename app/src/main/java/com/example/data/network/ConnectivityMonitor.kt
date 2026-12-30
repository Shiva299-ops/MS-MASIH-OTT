package com.example.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class NetworkStatus {
    ONLINE,
    OFFLINE,
}

data class NetworkSnapshot(
    val status: NetworkStatus = NetworkStatus.OFFLINE,
    val isWifi: Boolean = false,
    val isCellular: Boolean = false,
    val isMetered: Boolean = false,
    val hasValidatedInternet: Boolean = false,
    val lastTransitionAtMillis: Long = 0L,
) {
    val isOnline: Boolean get() = status == NetworkStatus.ONLINE
    val isOffline: Boolean get() = status == NetworkStatus.OFFLINE
}

/**
 * Pure state evaluator for validated internet connectivity across Wi-Fi, cellular, and Ethernet.
 * Applies a short grace window before switching to Offline Mode so brief handoffs do not flicker.
 */
class ConnectivityStateMachine(
    private val offlineDebounceMs: Long = DEFAULT_OFFLINE_DEBOUNCE_MS,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val _snapshot = MutableStateFlow(NetworkSnapshot())
    val snapshot: StateFlow<NetworkSnapshot> = _snapshot.asStateFlow()

    private var pendingOfflineAtMillis: Long? = null

    fun applyImmediate(
        hasInternet: Boolean,
        isValidated: Boolean,
        isWifi: Boolean,
        isCellular: Boolean,
        isMetered: Boolean,
    ): NetworkSnapshot {
        val online = hasInternet && isValidated
        pendingOfflineAtMillis = null
        val next = NetworkSnapshot(
            status = if (online) NetworkStatus.ONLINE else NetworkStatus.OFFLINE,
            isWifi = online && isWifi,
            isCellular = online && isCellular,
            isMetered = isMetered,
            hasValidatedInternet = online,
            lastTransitionAtMillis = clock(),
        )
        _snapshot.value = next
        return next
    }

    /**
     * Evaluates a live connectivity update. Returns true when an offline transition should be
     * confirmed after [offlineDebounceMs] (caller schedules [confirmOfflineIfDue]).
     */
    fun onUpdate(
        hasInternet: Boolean,
        isValidated: Boolean,
        isWifi: Boolean,
        isCellular: Boolean,
        isMetered: Boolean,
    ): Boolean {
        val online = hasInternet && isValidated
        if (online) {
            pendingOfflineAtMillis = null
            _snapshot.value = NetworkSnapshot(
                status = NetworkStatus.ONLINE,
                isWifi = isWifi,
                isCellular = isCellular,
                isMetered = isMetered,
                hasValidatedInternet = true,
                lastTransitionAtMillis = clock(),
            )
            return false
        }

        if (_snapshot.value.status == NetworkStatus.OFFLINE) {
            pendingOfflineAtMillis = null
            _snapshot.value = _snapshot.value.copy(
                isWifi = false,
                isCellular = false,
                isMetered = isMetered,
                hasValidatedInternet = false,
            )
            return false
        }

        // Currently online -> wait for debounce window before flipping UI to Offline Mode
        if (pendingOfflineAtMillis == null) {
            pendingOfflineAtMillis = clock()
        }
        return true
    }

    fun confirmOfflineIfDue(): Boolean {
        val pendingAt = pendingOfflineAtMillis ?: return false
        val elapsed = clock() - pendingAt
        if (elapsed >= offlineDebounceMs) {
            pendingOfflineAtMillis = null
            _snapshot.value = NetworkSnapshot(
                status = NetworkStatus.OFFLINE,
                isWifi = false,
                isCellular = false,
                isMetered = _snapshot.value.isMetered,
                hasValidatedInternet = false,
                lastTransitionAtMillis = clock(),
            )
            return true
        }
        return false
    }

    fun hasPendingOffline(): Boolean = pendingOfflineAtMillis != null

    companion object {
        const val DEFAULT_OFFLINE_DEBOUNCE_MS = 1_500L
    }
}

/**
 * Monitors real device connectivity using ConnectivityManager across Wi-Fi, mobile data, and Ethernet.
 * Never assumes Wi-Fi-only connectivity and automatically restores Online Mode on reconnection.
 */
class ConnectivityMonitor(
    context: Context,
    private val scope: CoroutineScope,
    private val offlineDebounceMs: Long = ConnectivityStateMachine.DEFAULT_OFFLINE_DEBOUNCE_MS,
) {
    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val stateMachine = ConnectivityStateMachine(offlineDebounceMs = offlineDebounceMs)
    private var debounceJob: Job? = null
    private var isRegistered = false

    val snapshot: StateFlow<NetworkSnapshot> = stateMachine.snapshot

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshFromSystem()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            refreshFromSystem()
        }

        override fun onLost(network: Network) {
            refreshFromSystem()
        }

        override fun onUnavailable() {
            refreshFromSystem()
        }
    }

    fun start() {
        val cm = connectivityManager ?: run {
            stateMachine.applyImmediate(false, false, false, false, false)
            return
        }
        val initial = readCurrentCapabilities(cm)
        stateMachine.applyImmediate(
            hasInternet = initial.hasInternet,
            isValidated = initial.isValidated,
            isWifi = initial.isWifi,
            isCellular = initial.isCellular,
            isMetered = initial.isMetered,
        )
        if (isRegistered) return
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
            .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
            .build()
        try {
            cm.registerNetworkCallback(request, callback)
            isRegistered = true
        } catch (_: SecurityException) {
            stateMachine.applyImmediate(false, false, false, false, false)
        } catch (_: IllegalArgumentException) {
            // Defensive guard if system limit reached
        }
    }

    fun stop() {
        debounceJob?.cancel()
        debounceJob = null
        val cm = connectivityManager ?: return
        if (isRegistered) {
            try {
                cm.unregisterNetworkCallback(callback)
            } catch (_: IllegalArgumentException) {
                // Already unregistered
            }
            isRegistered = false
        }
    }

    fun refreshNow() {
        refreshFromSystem()
    }

    private fun refreshFromSystem() {
        val cm = connectivityManager ?: return
        val info = readCurrentCapabilities(cm)
        val shouldScheduleDebounce = stateMachine.onUpdate(
            hasInternet = info.hasInternet,
            isValidated = info.isValidated,
            isWifi = info.isWifi,
            isCellular = info.isCellular,
            isMetered = info.isMetered,
        )
        if (!shouldScheduleDebounce) {
            debounceJob?.cancel()
            debounceJob = null
            return
        }
        if (debounceJob?.isActive == true) return
        debounceJob = scope.launch {
            delay(offlineDebounceMs)
            stateMachine.confirmOfflineIfDue()
        }
    }

    private fun readCurrentCapabilities(cm: ConnectivityManager): RawNetworkInfo {
        val activeNetwork = cm.activeNetwork
        val activeCaps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        if (activeCaps != null &&
            activeCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            activeCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        ) {
            return RawNetworkInfo(
                hasInternet = true,
                isValidated = true,
                isWifi = activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
                isCellular = activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),
                isMetered = !activeCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
            )
        }
        return RawNetworkInfo(
            hasInternet = activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true,
            isValidated = activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true,
            isWifi = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true,
            isCellular = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true,
            isMetered = activeCaps?.let { !it.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) } ?: false,
        )
    }

    private data class RawNetworkInfo(
        val hasInternet: Boolean,
        val isValidated: Boolean,
        val isWifi: Boolean,
        val isCellular: Boolean,
        val isMetered: Boolean,
    )
}
