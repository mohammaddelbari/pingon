package com.example.pingo.presentation.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.pingo.domain.model.ConnectionStatus
import com.example.pingo.domain.model.NetworkInfo
import com.example.pingo.domain.model.NetworkType
import com.example.pingo.util.PersianUtils
import com.example.ui.theme.LatencyFast
import com.example.ui.theme.LatencyMedium
import com.example.ui.theme.LatencySlow

/**
 * کارت خلاصه وضعیت شبکه برای نمایش در صفحه اصلی (با پس‌زمینه گرافیکی رادار پینگو)
 */
@Composable
fun CompactNetworkSummaryCard(
    networkInfo: NetworkInfo,
    onRefresh: () -> Unit,
    onOpenNetworkTab: () -> Unit,
    modifier: Modifier = Modifier
) {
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
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenNetworkTab)
            .testTag("home_network_summary_card"),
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
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xCC0A1D26),
                                Color(0x990D2933)
                            )
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(statusColor.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = typeIcon,
                            contentDescription = typeLabel,
                            tint = statusColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = networkInfo.ssid ?: typeLabel,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = statusColor.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = statusColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        val ipText = networkInfo.ipv4Address ?: stringResource(R.string.network_unavailable)
                        val signalText = networkInfo.wifiSignalDbm?.let {
                            " • ${PersianUtils.toPersianDigits(it.toString())} dBm"
                        } ?: ""
                        Text(
                            text = "IP: ${PersianUtils.toPersianDigits(ipText)}$signalText",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB8D8DC),
                            maxLines = 1
                        )
                    }
                }

                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("home_refresh_network_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.cd_refresh_network),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun networkTypeLabel(type: NetworkType): String = when (type) {
    NetworkType.WIFI -> stringResource(R.string.network_type_wifi)
    NetworkType.MOBILE -> stringResource(R.string.network_type_mobile)
    NetworkType.ETHERNET -> stringResource(R.string.network_type_ethernet)
    NetworkType.VPN -> stringResource(R.string.network_type_vpn)
    NetworkType.NONE -> stringResource(R.string.network_type_none)
}

fun networkTypeIcon(type: NetworkType): ImageVector = when (type) {
    NetworkType.WIFI -> Icons.Rounded.Wifi
    NetworkType.MOBILE -> Icons.Rounded.CellTower
    NetworkType.ETHERNET -> Icons.Rounded.Lan
    NetworkType.VPN -> Icons.Rounded.VpnLock
    NetworkType.NONE -> Icons.Rounded.WifiOff
}
