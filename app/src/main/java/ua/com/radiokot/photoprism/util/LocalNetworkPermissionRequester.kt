package ua.com.radiokot.photoprism.util

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.core.Single
import io.reactivex.rxjava3.disposables.Disposable
import io.reactivex.rxjava3.schedulers.Schedulers
import ua.com.radiokot.photoprism.extension.kLogger
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

/**
 * Requests the local network permission, which apps targeting Android 17
 * need to reach a library on the local network.
 * Must be created before the activity is started.
 *
 * See developer.android.com/privacy-and-security/local-network-permission
 */
class LocalNetworkPermissionRequester(
    private val activity: ComponentActivity,
) {
    private val log = kLogger("LocalNetworkPermissionRequester")
    private var pendingCallback: ((Result) -> Unit)? = null
    private var hostCheckDisposable: Disposable? = null

    private val permissionLauncher =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            log.debug {
                "onPermissionResult(): result_received:" +
                        "\nisGranted=$isGranted"
            }

            val callback = pendingCallback
            pendingCallback = null
            callback?.invoke(if (isGranted) Result.GRANTED else Result.DENIED)
        }

    init {
        activity.lifecycle.addObserver(LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_DESTROY) {
                hostCheckDisposable?.dispose()
            }
        })
    }

    enum class Result {
        /**
         * The permission is already granted, not needed on this Android version
         * or not needed for the host.
         */
        NOT_NEEDED,

        /**
         * The user has just granted the permission.
         */
        GRANTED,

        /**
         * The user has denied the permission.
         */
        DENIED,
    }

    /**
     * Requests the permission if the [host] is on the local network and it is not granted.
     * The [onResult] is called synchronously when no host check is needed.
     */
    fun requestIfNeeded(
        host: String?,
        onResult: (Result) -> Unit,
    ) {
        if (host == null || !isRestricted || isGranted(activity)) {
            onResult(Result.NOT_NEEDED)
            return
        }

        hostCheckDisposable?.dispose()
        hostCheckDisposable = Single
            .fromCallable { isLocalHost(host) }
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe(
                { isLocal ->
                    log.debug {
                        "requestIfNeeded(): host_checked:" +
                                "\nisLocal=$isLocal"
                    }

                    if (isLocal) {
                        pendingCallback = onResult
                        permissionLauncher.launch(PERMISSION)
                    } else {
                        onResult(Result.NOT_NEEDED)
                    }
                },
                { error ->
                    log.warn(error) {
                        "requestIfNeeded(): host_check_failed"
                    }

                    onResult(Result.NOT_NEEDED)
                }
            )
    }

    companion object {
        private const val PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"

        // Android 17.
        private const val RESTRICTING_SDK_INT = 37

        private val isRestricted: Boolean
            get() = Build.VERSION.SDK_INT >= RESTRICTING_SDK_INT

        private fun isGranted(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, PERMISSION) ==
                    PackageManager.PERMISSION_GRANTED

        /**
         * Resolves the [host] if needed, so it must not be called on the main thread.
         * DNS queries don't need the permission.
         */
        fun isLocalHost(host: String): Boolean {
            if (host.endsWith(".local", ignoreCase = true)) {
                return true
            }

            return InetAddress
                .getAllByName(host)
                .any(::isLocalAddress)
        }

        /** Like [isLocalHost], but also true for the device itself. */
        fun isPrivateHost(host: String): Boolean =
            isLocalHost(host) || InetAddress.getAllByName(host).any(InetAddress::isLoopbackAddress)

        /**
         * Ranges from developer.android.com/privacy-and-security/local-network-definition.
         * 100.64.0.0/10 includes Tailscale addresses, which may be exempt as VPN traffic,
         * but asking once is cheaper than a connection timing out.
         */
        private fun isLocalAddress(address: InetAddress): Boolean = when (address) {
            is Inet4Address -> {
                val (a, b) = address.address.map { it.toInt() and 0xFF }
                a == 10
                        || (a == 172 && b in 16..31)
                        || (a == 192 && b == 168)
                        || (a == 169 && b == 254)
                        || (a == 100 && b in 64..127)
                        || address.isMulticastAddress
            }

            is Inet6Address ->
                address.isLinkLocalAddress
                        || address.isSiteLocalAddress
                        || address.isMulticastAddress
                        // Unique local addresses, fc00::/7.
                        || (address.address[0].toInt() and 0xFE) == 0xFC

            else ->
                false
        }
    }
}
