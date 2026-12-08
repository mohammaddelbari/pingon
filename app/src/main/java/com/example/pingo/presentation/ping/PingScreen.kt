package com.example.pingo.presentation.ping

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.pingo.domain.model.PingConfig
import com.example.pingo.presentation.components.CompactNetworkSummaryCard
import com.example.pingo.presentation.components.GradientPingActionButton
import com.example.pingo.presentation.components.PacketResultRow
import com.example.pingo.presentation.components.PingLoadingShimmer
import com.example.pingo.presentation.components.SummaryStatisticsCard
import com.example.pingo.util.PersianUtils

private val QUICK_HOSTS = listOf(
    "8.8.8.8",
    "1.1.1.1",
    "google.com",
    "4.2.2.4",
    "2001:4860:4860::8888"
)

private val PACKET_SIZE_PRESETS = listOf(32, 56, 256, 1024, 1472, 8192, 65500)

/**
 * صفحه اصلی (پینگ) برنامه پینگو
 */
@Composable
fun PingScreen(
    viewModel: PingViewModel,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenNetworkTab: () -> Unit,
    onRequestNotificationPermissionIfNeeded: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activePing by viewModel.activePingState.collectAsStateWithLifecycle()
    val networkInfo by viewModel.networkInfo.collectAsStateWithLifecycle()
    val keyboardController = LocalSoftwareKeyboardController.current

    val latencies = remember(activePing.packets) {
        activePing.packets.mapNotNull { it.responseTimeMs }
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ۱. هدر بالای صفحه: لوگو و نام «پینگو» + آیکون تاریخچه و تنظیمات
            item(key = "header") {
                PingoTopHeader(
                    onOpenSettings = onOpenSettings,
                    onOpenHistory = onOpenHistory
                )
            }

            // ۲. کارت خلاصه شبکه در صفحه اصلی
            item(key = "network_summary") {
                CompactNetworkSummaryCard(
                    networkInfo = networkInfo,
                    onRefresh = viewModel::refreshNetwork,
                    onOpenNetworkTab = onOpenNetworkTab
                )
            }

            // ۳. کارت ورودی پینگ و دکمه شروع / توقف
            item(key = "ping_input_card") {
                PingInputCard(
                    hostInput = uiState.hostInput,
                    validationError = uiState.validationError,
                    runtimeError = activePing.errorMessage,
                    isRunning = activePing.isRunning,
                    resolvedIp = activePing.resolvedIp,
                    sentCount = activePing.packets.size,
                    totalPackets = activePing.totalPackets,
                    onHostChange = viewModel::onHostChanged,
                    onSelectQuickHost = viewModel::onSelectQuickHost,
                    onStart = {
                        keyboardController?.hide()
                        if (uiState.config.runInBackground || uiState.config.showInStatusBar) {
                            onRequestNotificationPermissionIfNeeded()
                        }
                        viewModel.startPing()
                    },
                    onStop = viewModel::stopPing
                )
            }

            // ۴. کارت تنظیمات پیشرفته (باز و بسته شونده)
            item(key = "advanced_settings") {
                AdvancedSettingsCard(
                    config = uiState.config,
                    expanded = uiState.isAdvancedExpanded,
                    enabled = !activePing.isRunning,
                    onToggleExpand = viewModel::toggleAdvancedExpanded,
                    onPacketCountChange = viewModel::onPacketCountChanged,
                    onPacketSizeChange = viewModel::onPacketSizeChanged,
                    onIntervalChange = viewModel::onIntervalChanged,
                    onTimeoutChange = viewModel::onTimeoutChanged,
                    onRunInBackgroundChange = { checked ->
                        if (checked) onRequestNotificationPermissionIfNeeded()
                        viewModel.onRunInBackgroundChanged(checked)
                    },
                    onShowInStatusBarChange = { checked ->
                        if (checked) onRequestNotificationPermissionIfNeeded()
                        viewModel.onShowInStatusBarChanged(checked)
                    }
                )
            }

            // ۵. عنوان بخش نتایج زنده
            item(key = "live_results_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.ping_live_results),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (activePing.packets.isNotEmpty()) {
                        Text(
                            text = "${PersianUtils.formatInt(activePing.packets.size)} / ${PersianUtils.formatInt(activePing.totalPackets)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // نمایش شیمر در حین انتظار برای نخستین بسته
            if (activePing.isRunning && activePing.packets.isEmpty()) {
                item(key = "shimmer") {
                    PingLoadingShimmer()
                }
            } else if (activePing.packets.isEmpty()) {
                // حالت خالی جذاب در اولین ورود
                item(key = "empty_ping_state") {
                    EmptyPingStateCard()
                }
            } else {
                // فهرست زنده بسته‌های دریافتی (جدیدترین در بالا یا به ترتیب شماره)
                items(
                    items = activePing.packets.asReversed(),
                    key = { "${it.sequenceNumber}_${it.timestampMillis}" }
                ) { packet ->
                    PacketResultRow(packet = packet)
                }
            }

            // ۶. کارت آمار خلاصه + نمودار Sparkline در پایین صفحه
            if (activePing.packets.isNotEmpty()) {
                item(key = "summary_stats") {
                    SummaryStatisticsCard(
                        statistics = activePing.statistics,
                        latencies = latencies
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun PingoTopHeader(
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_pingo_icon_art),
                contentDescription = stringResource(R.string.cd_app_logo),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.app_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(
                onClick = onOpenHistory,
                modifier = Modifier.testTag("header_history_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = stringResource(R.string.cd_history),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("header_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}

@Composable
private fun PingInputCard(
    hostInput: String,
    validationError: String?,
    runtimeError: String?,
    isRunning: Boolean,
    resolvedIp: String,
    sentCount: Int,
    totalPackets: Int,
    onHostChange: (String) -> Unit,
    onSelectQuickHost: (String) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = hostInput,
                onValueChange = onHostChange,
                enabled = !isRunning,
                singleLine = true,
                label = { Text(stringResource(R.string.ping_host_label)) },
                placeholder = { Text(stringResource(R.string.ping_host_placeholder)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (hostInput.isNotEmpty() && !isRunning) {
                        IconButton(onClick = { onHostChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_input)
                            )
                        }
                    }
                },
                isError = validationError != null,
                supportingText = validationError?.let { msg ->
                    { Text(text = msg, color = MaterialTheme.colorScheme.error) }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go
                ),
                keyboardActions = KeyboardActions(onGo = { if (!isRunning) onStart() }),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ping_host_input")
            )

            // میزبان‌های پرکاربرد برای انتخاب سریع
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QUICK_HOSTS.forEach { preset ->
                    AssistChip(
                        onClick = { if (!isRunning) onSelectQuickHost(preset) },
                        label = {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        enabled = !isRunning
                    )
                }
            }

            // نمایش خطای زمان اجرا در صورت وجود
            if (runtimeError != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = runtimeError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // دکمه بزرگ شروع / توقف پینگ
            GradientPingActionButton(
                isRunning = isRunning,
                onStartClick = onStart,
                onStopClick = onStop
            )

            // نوار پیشرفت زنده هنگام اجرای پینگ
            if (isRunning) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val progress = if (totalPackets > 0) {
                        (sentCount.toFloat() / totalPackets.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.ping_running),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (resolvedIp.isNotBlank()) {
                            Text(
                                text = "IP: ${PersianUtils.toPersianDigits(resolvedIp)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdvancedSettingsCard(
    config: PingConfig,
    expanded: Boolean,
    enabled: Boolean,
    onToggleExpand: () -> Unit,
    onPacketCountChange: (Int) -> Unit,
    onPacketSizeChange: (Int) -> Unit,
    onIntervalChange: (Float) -> Unit,
    onTimeoutChange: (Int) -> Unit,
    onRunInBackgroundChange: (Boolean) -> Unit,
    onShowInStatusBarChange: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .testTag("advanced_settings_toggle")
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.ping_advanced_settings),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${PersianUtils.formatInt(config.packetCount)} بسته • ${PersianUtils.formatInt(config.packetSizeBytes)} بایت • ${PersianUtils.formatDecimal(config.intervalSeconds.toDouble(), 1)} ثانیه",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = stringResource(R.string.cd_expand_advanced),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // ۱. تعداد بسته‌ها (۱ تا ۱۰۰، پیش‌فرض ۴)
                    SliderSettingRow(
                        title = stringResource(R.string.ping_packet_count),
                        valueLabel = PersianUtils.formatInt(config.packetCount),
                        value = config.packetCount.toFloat(),
                        valueRange = 1f..100f,
                        enabled = enabled,
                        onValueChange = { onPacketCountChange(it.toInt()) }
                    )

                    // ۲. اندازه بسته (۳۲ تا ۶۵۵۰۰ بایت، پیش‌فرض ۵۶) با انتخاب سریع + اسلایدر
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.ping_packet_size),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${PersianUtils.formatInt(config.packetSizeBytes)} ${stringResource(R.string.stats_bytes_unit)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PACKET_SIZE_PRESETS.forEach { preset ->
                                FilterChip(
                                    selected = config.packetSizeBytes == preset,
                                    onClick = { if (enabled) onPacketSizeChange(preset) },
                                    enabled = enabled,
                                    label = {
                                        Text(
                                            text = PersianUtils.formatInt(preset),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                )
                            }
                        }
                        Slider(
                            value = config.packetSizeBytes.toFloat().coerceIn(32f, 65500f),
                            onValueChange = { onPacketSizeChange(it.toInt()) },
                            valueRange = 32f..65500f,
                            enabled = enabled,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }

                    // ۳. فاصله بین بسته‌ها (۰.۲ تا ۵ ثانیه)
                    SliderSettingRow(
                        title = stringResource(R.string.ping_interval),
                        valueLabel = "${PersianUtils.formatDecimal(config.intervalSeconds.toDouble(), 1)} ${stringResource(R.string.stats_sec_unit)}",
                        value = config.intervalSeconds,
                        valueRange = 0.2f..5.0f,
                        enabled = enabled,
                        onValueChange = onIntervalChange
                    )

                    // ۴. مهلت پاسخ (۱ تا ۳۰ ثانیه)
                    SliderSettingRow(
                        title = stringResource(R.string.ping_timeout),
                        valueLabel = "${PersianUtils.formatInt(config.timeoutSeconds)} ${stringResource(R.string.stats_sec_unit)}",
                        value = config.timeoutSeconds.toFloat(),
                        valueRange = 1f..30f,
                        enabled = enabled,
                        onValueChange = { onTimeoutChange(it.toInt()) }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // ۵. چک‌باکس اجرا در پس‌زمینه
                    CheckboxSettingRow(
                        label = stringResource(R.string.ping_run_background),
                        checked = config.runInBackground,
                        enabled = enabled,
                        onCheckedChange = onRunInBackgroundChange,
                        testTag = "checkbox_run_background"
                    )

                    // ۶. چک‌باکس نمایش در نوار وضعیت
                    CheckboxSettingRow(
                        label = stringResource(R.string.ping_show_status_bar),
                        checked = config.showInStatusBar,
                        enabled = enabled,
                        onCheckedChange = onShowInStatusBarChange,
                        testTag = "checkbox_show_status_bar"
                    )
                }
            }
        }
    }
}

@Composable
private fun SliderSettingRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
private fun CheckboxSettingRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .testTag(testTag)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = if (enabled) onCheckedChange else null,
            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun EmptyPingStateCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Radar,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = stringResource(R.string.ping_empty_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.ping_empty_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
