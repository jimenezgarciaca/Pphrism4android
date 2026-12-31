package ua.com.radiokot.photoprism.util

import android.net.NetworkCapabilities
import android.net.NetworkRequest

/**
 * A network request for the background work constraints.
 *
 * By default, [NetworkRequest.Builder] demands the network not to be a VPN,
 * so with an active VPN the constraint is never satisfied and the work never runs.
 * The validation is not demanded, as the library may be in a network without the Internet.
 */
fun backgroundNetworkRequest(): NetworkRequest =
    NetworkRequest.Builder()
        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
        .build()
