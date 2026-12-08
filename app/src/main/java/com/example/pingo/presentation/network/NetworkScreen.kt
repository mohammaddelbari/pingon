package com.example.pingo.presentation.network

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.SignalWifi4Bar
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.pingo.domain.model.ConnectionStatus
import com.example.pingo.domain.model.NetworkInfo
import com.example.pingo.domain.model.NetworkType
import com.example.pingo.presentation.components.networkTypeIcon
import com.example.pingo.presentation.components.networkTypeLabel
import com.example.pingo.util.PersianUtils
import com.example.ui.theme.LatencyFast
import com.example.ui.theme.LatencyMedium
import com.example.ui.theme.LatencySlow

/**
 * صفحه خلاصه و جزئیات کامل شبکه دستگاه:
 * نوع شبکه، SSID، وضعیت اتصال، IPv4/IPv6، Gateway، DNS، قدرت سیگنال وای‌فای و پایش دوره‌ای
 */
@Composable
fun NetworkScreen(
    viewModel: NetworkViewModel,
    onPingAddress: (String) -> Unit,
    onRequestNotificationPermissionIfNeeded: () -> Unit,
    modifier: Modifier = Modifier
) {
    val networkInfo by viewModel.networkInfo.collectAsStateWithLifecycle()
    val appPrefs by viewModel.appPreferences.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val copyToClipboard: (String) -> Unit = { value ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Pingo Network", value))
        Toast.makeText(context, "کپی شد: $value", Toast.LENGTH_SHORT).show()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // هدر صفحه شبکه با دکمه به‌روزرسانی
            item(key = "network_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.network_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    FilledTonalButton(
                        onClick = viewModel::refresh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("network_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh_network),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.network_refresh))
                    }
                }
            }

            // کارت هدر گرافیکی وضعیت اتصال و سیگنال
            item(key = "network_hero_card") {
                NetworkHeroStatusCard(networkInfo = networkInfo)
            }

            // کارت آدرس‌های IP، دروازه و DNS
            item(key = "network_details_card") {
                val unavailable = stringResource(R.string.network_unavailable)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "مشخصات آدرس‌دهی و مسیریابی",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        NetworkInfoRow(
                            icon = Icons.Rounded.Lan,
                            label = stringResource(R.string.network_ipv4),
                            value = networkInfo.ipv4Address ?: unavailable,
                            rawCopyValue = networkInfo.ipv4Address,
                            onCopy = copyToClipboard,
                            onPing = null
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                        NetworkInfoRow(
                            icon = Icons.Rounded.Hub,
                            label = stringResource(R.string.network_ipv6),
                            value = networkInfo.ipv6Address ?: unavailable,
                            rawCopyValue = networkInfo.ipv6Address,
                            onCopy = copyToClipboard,
                            onPing = null
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                        NetworkInfoRow(
                            icon = Icons.Rounded.Router,
                            label = stringResource(R.string.network_gateway),
                            value = networkInfo.gatewayAddress ?: unavailable,
                            rawCopyValue = networkInfo.gatewayAddress,
                            onCopy = copyToClipboard,
                            onPing = networkInfo.gatewayAddress?.let { gw -> { onPingAddress(gw) } }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                        val primaryDns = networkInfo.dnsServers.firstOrNull()
                        val dnsDisplay = if (networkInfo.dnsServers.isNotEmpty()) {
                            networkInfo.dnsServers.joinToString("\n")
                        } else {
                            unavailable
                        }
                        NetworkInfoRow(
                            icon = Icons.Rounded.Dns,
                            label = stringResource(R.string.network_dns),
                            value = dnsDisplay,
                            rawCopyValue = primaryDns,
                            onCopy = copyToClipboard,
                            onPing = primaryDns?.let { dns -> { onPingAddress(dns) } }
                        )
                    }
                }
            }

            // کارت قدرت سیگنال وای‌فای (در صورت اتصال به وای‌فای)
            if (networkInfo.networkType == NetworkType.WIFI) {
                item(key = "wifi_signal_card") {
                    WifiSignalCard(networkInfo = networkInfo)
                }
            }

            // کارت فعال‌سازی پایش دوره‌ای WorkManager در پس‌زمینه
            item(key = "periodic_monitor_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.network_monitor_title),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = stringResource(R.string.network_monitor_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = appPrefs.periodicMonitorEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) onRequestNotificationPermissionIfNeeded()
                                viewModel.setPeriodicMonitorEnabled(enabled)
                            },
                            modifier = Modifier.testTag("periodic_monitor_switch")
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun NetworkHeroStatusCard(networkInfo: NetworkInfo) {
    val statusColor = when (networkInfo.connectionStatus) {
        ConnectionStatus.CONNECTED -> LatencyFast
        ConnectionStatus.LIMITED -> LatencyMedium
        ConnectionStatus.DISCONNECTED -> LatencySlow
    }
    val statusLabel = when (networkInfo.connectionStatus) {
        ConnectionStatus.CONNECTED -> stringResource(R.string.network_status_connected)
        ConnectionStatus.LIMITED -> stringResource(R.string.network_status_limited)
        ConnectionStatus.DISCONNECTED -> stringResource(R.string.network_status_disconnected)
    }
    val typeLabel = networkTypeLabel(networkInfo.networkType)
    val typeIcon = networkTypeIcon(networkInfo.networkType)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_network_radar_banner_1796727645262),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xC0091C24), Color(0xE00A222E))
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(statusColor.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = typeIcon,
                            contentDescription = typeLabel,
                            tint = statusColor,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = typeLabel,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = statusColor.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                if (!networkInfo.ssid.isNullOrBlank()) {
                    Text(
                        text = "${stringResource(R.string.network_ssid)}: ${networkInfo.ssid}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFD5ECEF)
                    )
                }

                Text(
                    text = "آخرین به‌روزرسانی: ${PersianUtils.formatJalaliDateTime(networkInfo.lastUpdatedMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFA0C2C8)
                )
            }
        }
    }
}

@Composable
private fun WifiSignalCard(networkInfo: NetworkInfo) {
    val level = networkInfo.wifiSignalLevel.coerceIn(0, 4)
    val signalQualityText = when (level) {
        4 -> "عالی"
        3 -> "خوب"
        2 -> "متوسط"
        1 -> "ضعیف"
        else -> "بسیار ضعیف"
    }
    val signalColor = when (level) {
        4, 3 -> LatencyFast
        2 -> LatencyMedium
        else -> LatencySlow
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SignalWifi4Bar,
                    contentDescription = stringResource(R.string.network_signal),
                    tint = signalColor,
                    modifier = Modifier.size(28.dp)
                )
                Column {
                    Text(
                        text = stringResource(R.string.network_signal),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    val dbmText = networkInfo.wifiSignalDbm?.let {
                        "${PersianUtils.toPersianDigits(it.toString())} dBm"
                    } ?: stringResource(R.string.network_unavailable)
                    val speedText = networkInfo.linkSpeedMbps?.let {
                        " • ${PersianUtils.formatInt(it)} Mbps"
                    } ?: ""
                    Text(
                        text = "$signalQualityText ($dbmText$speedText)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // نمودار میله‌ای ۴ سطحی سیگنال
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (bar in 1..4) {
                    Box(
                        modifier = Modifier
                            .width(7.dp)
                            .height((8 + bar * 6).dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (bar <= level) signalColor
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun NetworkInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    rawCopyValue: String?,
    onCopy: (String) -> Unit,
    onPing: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = PersianUtils.toPersianDigits(value),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Row {
            if (onPing != null) {
                IconButton(onClick = onPing) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.ping_start),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (rawCopyValue != null) {
                IconButton(onClick = { onCopy(rawCopyValue) }) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.action_copy),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
