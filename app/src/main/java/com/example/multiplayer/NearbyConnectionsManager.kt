package com.example.multiplayer

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy

/**
 * Direct device-to-device transport built strictly on Google Play Services Nearby Connections
 * (`Strategy.P2P_CLUSTER`). Zero external servers or multiplayer databases.
 */
class NearbyConnectionsManager(
    context: Context,
    private val isPeerBlocked: (peerId: String) -> Boolean,
    private val onEndpointDiscovered: (endpointId: String, peerId: String, displayName: String) -> Unit,
    private val onEndpointLost: (endpointId: String) -> Unit,
    private val onPeerConnected: (endpointId: String, peerId: String, displayName: String) -> Unit,
    private val onPeerDisconnected: (endpointId: String) -> Unit,
    private val onPayloadBytes: (endpointId: String, bytes: ByteArray) -> Unit,
    private val onTransportError: (message: String) -> Unit
) {
    private val appContext = context.applicationContext
    private val connectionsClient: ConnectionsClient = Nearby.getConnectionsClient(appContext)

    private val pendingEndpoints = mutableMapOf<String, Pair<String, String>>() // endpointId -> (peerId, name)
    private val connectedEndpoints = mutableMapOf<String, Pair<String, String>>()

    @Volatile
    var isScanning: Boolean = false
        private set

    private var localEndpointLabel: String = "unknown|Pond Player"

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            if (payload.type == Payload.Type.BYTES) {
                val bytes = payload.asBytes() ?: return
                onPayloadBytes(endpointId, bytes)
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            // Compact byte payloads complete immediately; RTT monitor handles health alerts.
        }
    }

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            val (peerId, displayName) = parseEndpointName(info.endpointName, fallbackId = endpointId)
            // Enforce block-list immediately before accepting any link.
            if (isPeerBlocked(peerId)) {
                connectionsClient.rejectConnection(endpointId)
                return
            }
            pendingEndpoints[endpointId] = peerId to displayName
            connectionsClient.acceptConnection(endpointId, payloadCallback)
                .addOnFailureListener { err ->
                    Log.w(TAG, "acceptConnection failed: ${err.message}")
                    pendingEndpoints.remove(endpointId)
                }
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            val meta = pendingEndpoints.remove(endpointId)
            if (result.status.isSuccess && meta != null) {
                if (isPeerBlocked(meta.first)) {
                    connectionsClient.disconnectFromEndpoint(endpointId)
                    return
                }
                connectedEndpoints[endpointId] = meta
                onPeerConnected(endpointId, meta.first, meta.second)
            } else {
                val errMsg = result.status.statusMessage ?: "Connection failed (${result.status.statusCode})"
                onTransportError(errMsg)
            }
        }

        override fun onDisconnected(endpointId: String) {
            pendingEndpoints.remove(endpointId)
            connectedEndpoints.remove(endpointId)
            onPeerDisconnected(endpointId)
        }
    }

    private val discoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            val (peerId, displayName) = parseEndpointName(info.endpointName, fallbackId = endpointId)
            if (isPeerBlocked(peerId)) return
            onEndpointDiscovered(endpointId, peerId, displayName)
        }

        override fun onEndpointLost(endpointId: String) {
            onEndpointLost(endpointId)
        }
    }

    fun hasPermissions(): Boolean = requiredPermissions().all { perm ->
        ContextCompat.checkSelfPermission(appContext, perm) == PackageManager.PERMISSION_GRANTED
    }

    fun startMesh(localPeerId: String, localDisplayName: String) {
        if (!hasPermissions()) {
            onTransportError("Nearby permissions are required to discover players.")
            return
        }
        localEndpointLabel = encodeEndpointName(localPeerId, localDisplayName)
        isScanning = true

        val advOptions = AdvertisingOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .build()
        connectionsClient.startAdvertising(
            localEndpointLabel,
            SERVICE_ID,
            connectionLifecycleCallback,
            advOptions
        ).addOnFailureListener { err ->
            Log.w(TAG, "startAdvertising error: ${err.message}")
            onTransportError("Could not advertise via Google Play Services Nearby.")
        }

        val discOptions = DiscoveryOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .build()
        connectionsClient.startDiscovery(
            SERVICE_ID,
            discoveryCallback,
            discOptions
        ).addOnFailureListener { err ->
            Log.w(TAG, "startDiscovery error: ${err.message}")
            onTransportError("Could not scan nearby players. Check Bluetooth & Wi-Fi.")
        }
    }

    fun stopMesh() {
        isScanning = false
        runCatching { connectionsClient.stopAdvertising() }
        runCatching { connectionsClient.stopDiscovery() }
    }

    fun requestConnection(endpointId: String) {
        if (!hasPermissions()) {
            onTransportError("Enable Nearby permissions to connect.")
            return
        }
        if (connectedEndpoints.containsKey(endpointId) || pendingEndpoints.containsKey(endpointId)) {
            return
        }
        connectionsClient.requestConnection(
            localEndpointLabel,
            endpointId,
            connectionLifecycleCallback
        ).addOnFailureListener { err ->
            Log.w(TAG, "requestConnection error: ${err.message}")
            onTransportError("Could not reach that player right now.")
        }
    }

    fun sendBytes(endpointId: String, bytes: ByteArray) {
        if (!connectedEndpoints.containsKey(endpointId)) return
        connectionsClient.sendPayload(endpointId, Payload.fromBytes(bytes))
            .addOnFailureListener { err ->
                Log.w(TAG, "sendPayload failed for $endpointId: ${err.message}")
            }
    }

    fun broadcastBytes(bytes: ByteArray) {
        val targets = connectedEndpoints.keys.toList()
        if (targets.isEmpty()) return
        connectionsClient.sendPayload(targets, Payload.fromBytes(bytes))
            .addOnFailureListener { err ->
                Log.w(TAG, "broadcast failed: ${err.message}")
            }
    }

    fun disconnectEndpoint(endpointId: String) {
        pendingEndpoints.remove(endpointId)
        connectedEndpoints.remove(endpointId)
        runCatching { connectionsClient.disconnectFromEndpoint(endpointId) }
    }

    fun disconnectAll() {
        pendingEndpoints.clear()
        connectedEndpoints.clear()
        runCatching { connectionsClient.stopAllEndpoints() }
    }

    fun connectedEndpointForPeer(peerId: String): String? =
        connectedEndpoints.entries.firstOrNull { it.value.first == peerId }?.key

    fun release() {
        stopMesh()
        disconnectAll()
    }

    companion object {
        private const val TAG = "NearbyConnectionsMgr"
        const val SERVICE_ID = "com.aistudio.ripplegarden.p2p"

        fun requiredPermissions(): Array<String> = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.NEARBY_WIFI_DEVICES,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_CONNECT
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
            else -> arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }

        fun encodeEndpointName(peerId: String, displayName: String): String {
            val safeId = peerId.replace("|", "").take(24)
            val safeName = displayName.replace("|", " ").trim().ifBlank { "Pond Player" }.take(28)
            return "$safeId|$safeName"
        }

        fun parseEndpointName(raw: String, fallbackId: String): Pair<String, String> {
            val parts = raw.split("|", limit = 2)
            return if (parts.size == 2 && parts[0].isNotBlank()) {
                parts[0] to parts[1].ifBlank { "Pond Player" }
            } else {
                fallbackId to raw.ifBlank { "Pond Player" }
            }
        }
    }
}
