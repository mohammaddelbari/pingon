package com.example.pingo.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.example.pingo.domain.model.ConnectionStatus
import com.example.pingo.domain.model.NetworkInfo
import com.example.pingo.domain.model.NetworkType
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface

/**
 * ارائه‌دهنده اطلاعات واقعی شبکه دستگاه با استفاده از ConnectivityManager و WifiManager
 * قابلیت به‌روزرسانی خودکار در هنگام تغییر شبکه و همچنین به‌روزرسانی دستی را دارد.
 */
class NetworkInfoProvider(context: Context) {

    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifiManager =
        appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private val _networkInfo = MutableStateFlow(readCurrentNetworkInfo())
    val networkInfo: StateFlow<NetworkInfo> = _networkInfo.asStateFlow()

    /**
     * بررسی سریع برقرار بودن اتصال شبکه
     */
    fun isNetworkConnected(): Boolean {
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /**
     * بازخوانی دستی آخرین وضعیت شبکه
     */
    fun refresh(): NetworkInfo {
        val info = readCurrentNetworkInfo()
        _networkInfo.value = info
        return info
    }

    /**
     * جریان واکنش‌گرا برای شنود خودکار تغییرات شبکه سیستم‌عامل (NetworkCallback)
     */
    fun observeNetworkChanges(): Flow<NetworkInfo> = callbackFlow {
        val emitLatest = {
            val info = readCurrentNetworkInfo()
            _networkInfo.value = info
            trySend(info)
        }

        emitLatest()

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                emitLatest()
            }

            override fun onLost(network: Network) {
                emitLatest()
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                emitLatest()
            }

            override fun onLinkPropertiesChanged(
                network: Network,
                linkProperties: LinkProperties
            ) {
                emitLatest()
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        runCatching {
            connectivityManager.registerNetworkCallback(request, callback)
        }

        awaitClose {
            runCatching {
                connectivityManager.unregisterNetworkCallback(callback)
            }
        }
    }

    /**
     * استخراج کامل مشخصات شبکه فعال: نوع، وضعیت، SSID، IPv4، IPv6، Gateway، DNS و سیگنال وای‌فای
     */
    private fun readCurrentNetworkInfo(): NetworkInfo {
        val activeNetwork = connectivityManager.activeNetwork
        val capabilities = activeNetwork?.let { connectivityManager.getNetworkCapabilities(it) }
        val linkProperties = activeNetwork?.let { connectivityManager.getLinkProperties(it) }

        if (activeNetwork == null || capabilities == null) {
            return NetworkInfo(
                networkType = NetworkType.NONE,
                connectionStatus = ConnectionStatus.DISCONNECTED,
                lastUpdatedMillis = System.currentTimeMillis()
            )
        }

        val networkType = when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkType.WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkType.MOBILE
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkType.ETHERNET
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> NetworkType.VPN
            else -> NetworkType.NONE
        }

        val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val connectionStatus = when {
            hasInternet && isValidated -> ConnectionStatus.CONNECTED
            hasInternet -> ConnectionStatus.LIMITED
            else -> ConnectionStatus.DISCONNECTED
        }

        // استخراج IPv4 و IPv6 از LinkProperties یا رابط‌های شبکه
        var ipv4: String? = null
        var ipv6: String? = null
        linkProperties?.linkAddresses?.forEach { linkAddr ->
            val addr = linkAddr.address
            if (addr is Inet4Address && !addr.isLoopbackAddress && ipv4 == null) {
                ipv4 = addr.hostAddress
            } else if (addr is Inet6Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress && ipv6 == null) {
                ipv6 = addr.hostAddress?.substringBefore('%')
            }
        }
        // در صورت نبود IPv6 جهانی، از آدرس Link-Local استفاده می‌کنیم
        if (ipv6 == null) {
            linkProperties?.linkAddresses?.forEach { linkAddr ->
                val addr = linkAddr.address
                if (addr is Inet6Address && !addr.isLoopbackAddress && ipv6 == null) {
                    ipv6 = addr.hostAddress?.substringBefore('%')
                }
            }
        }
        if (ipv4 == null || ipv6 == null) {
            val fallbackIps = readFallbackInterfaceIps()
            if (ipv4 == null) ipv4 = fallbackIps.first
            if (ipv6 == null) ipv6 = fallbackIps.second
        }

        // استخراج آدرس دروازه (Default Gateway)
        val gateway = linkProperties?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway != null && !it.gateway!!.isAnyLocalAddress }
            ?.gateway?.hostAddress
            ?: linkProperties?.routes
                ?.firstOrNull { it.gateway != null && !it.gateway!!.isAnyLocalAddress }
                ?.gateway?.hostAddress

        // استخراج سرورهای DNS
        val dnsServers = linkProperties?.dnsServers
            ?.mapNotNull { it.hostAddress }
            ?.distinct()
            ?: emptyList()

        // استخراج اطلاعات وای‌فای (SSID و قدرت سیگنال)
        var ssid: String? = null
        var signalDbm: Int? = null
        var signalLevel = 0
        var linkSpeed: Int? = null

        if (networkType == NetworkType.WIFI) {
            val wifiInfo: WifiInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                capabilities.transportInfo as? WifiInfo
            } else {
                null
            } ?: runCatching {
                @Suppress("DEPRECATION")
                wifiManager?.connectionInfo
            }.getOrNull()

            if (wifiInfo != null) {
                val rawSsid = wifiInfo.ssid?.removeSurrounding("\"")
                if (!rawSsid.isNullOrBlank() && rawSsid != "<unknown ssid>") {
                    ssid = rawSsid
                }
                if (wifiInfo.rssi in -127..-1) {
                    signalDbm = wifiInfo.rssi
                    signalLevel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wifiManager != null) {
                        wifiManager.calculateSignalLevel(wifiInfo.rssi)
                            .coerceIn(0, 4)
                    } else {
                        @Suppress("DEPRECATION")
                        WifiManager.calculateSignalLevel(wifiInfo.rssi, 5).coerceIn(0, 4)
                    }
                }
                if (wifiInfo.linkSpeed > 0) {
                    linkSpeed = wifiInfo.linkSpeed
                }
            }
        }

        return NetworkInfo(
            networkType = networkType,
            connectionStatus = connectionStatus,
            ssid = ssid,
            ipv4Address = ipv4,
            ipv6Address = ipv6,
            gatewayAddress = gateway,
            dnsServers = dnsServers,
            wifiSignalDbm = signalDbm,
            wifiSignalLevel = signalLevel,
            linkSpeedMbps = linkSpeed,
            lastUpdatedMillis = System.currentTimeMillis()
        )
    }

    private fun readFallbackInterfaceIps(): Pair<String?, String?> {
        var v4: String? = null
        var v6: String? = null
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null to null
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr.isLoopbackAddress) continue
                    if (addr is Inet4Address && v4 == null) {
                        v4 = addr.hostAddress
                    } else if (addr is Inet6Address && !addr.isLinkLocalAddress && v6 == null) {
                        v6 = addr.hostAddress?.substringBefore('%')
                    }
                }
            }
        }
        return v4 to v6
    }
}
