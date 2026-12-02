package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProxyEntity
import com.example.ui.components.ActiveDeviceProxyBanner
import com.example.ui.components.AnonymityBadge
import com.example.ui.components.AnonymityBreakdownCard
import com.example.ui.components.LatencyBadge
import com.example.ui.components.ProtocolBadge
import com.example.ui.components.QualityScoreBadge
import com.example.ui.components.RotationStrategySelector
import com.example.ui.components.StatCard
import com.example.ui.components.SuccessRateBadge
import com.example.ui.components.SuccessRateCircle
import com.example.ui.components.WhitelistBadge
import com.example.ui.components.getFlagEmoji
import com.example.ui.viewmodel.ProxyViewModel

@Composable
fun DashboardScreen(viewModel: ProxyViewModel) {
    val allProxies by viewModel.allProxies.collectAsState()
    val workingProxies by viewModel.workingProxies.collectAsState()

    val isChecking by viewModel.isChecking.collectAsState()
    val checkedCount by viewModel.checkedCount.collectAsState()
    val workingCount by viewModel.workingCount.collectAsState()
    val failedCount by viewModel.failedCount.collectAsState()
    val lastTested by viewModel.lastTestedProxy.collectAsState()

    val isScraping by viewModel.isScraping.collectAsState()
    val rotationStrategy by viewModel.rotationStrategy.collectAsState()
    val pinnedCount by viewModel.pinnedCount.collectAsState()
    val dashboardLocationFilter by viewModel.dashboardLocationFilter.collectAsState()
    val dashboardFilteredProxies by viewModel.dashboardFilteredProxies.collectAsState()
    val uniqueCountries by viewModel.uniqueCountries.collectAsState()

    val successRate = if (checkedCount > 0) {
        workingCount.toFloat() / checkedCount.toFloat()
    } else {
        0.0f
    }

    // Protocol distribution counts
    val httpCount = allProxies.count { it.protocol.equals("HTTP", ignoreCase = true) }
    val socks4Count = allProxies.count { it.protocol.equals("SOCKS4", ignoreCase = true) }
    val socks5Count = allProxies.count { it.protocol.equals("SOCKS5", ignoreCase = true) }

    val httpWorking = workingProxies.count { it.protocol.equals("HTTP", ignoreCase = true) }
    val socks4Working = workingProxies.count { it.protocol.equals("SOCKS4", ignoreCase = true) }
    val socks5Working = workingProxies.count { it.protocol.equals("SOCKS5", ignoreCase = true) }

    // Anonymity distribution counts
    val eliteCount = allProxies.count { it.anonymity.equals("Elite", ignoreCase = true) }
    val anonymousCount = allProxies.count { it.anonymity.equals("Anonymous", ignoreCase = true) }
    val transparentCount = allProxies.count { it.anonymity.equals("Transparent", ignoreCase = true) }

    // Responsiveness check
    val configuration = LocalConfiguration.current
    val isWideScreen = configuration.screenWidthDp >= 840

    val context = LocalContext.current
    val appliedDeviceProxy by viewModel.appliedDeviceProxy.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Active Network Proxy Banner
        ActiveDeviceProxyBanner(
            appliedProxy = appliedDeviceProxy,
            onDisconnect = { viewModel.clearAppliedDeviceProxy(context) }
        )

        // Welcome and Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Proxy Monitor Dashboard",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        letterSpacing = (-0.5).sp
                    )
                )
                Text(
                    text = "Real-time health, anonymity ratings (0-100), and rotation diagnostics",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF64748B)
                )
            }

            // Small badge showing current rotation strategy
            Box(
                modifier = Modifier
                    .background(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Mode: ${rotationStrategy.shortName}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Live Checker Monitor Banner (Active when testing)
        AnimatedVisibility(visible = isChecking) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                ),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Testing proxies [Rotation: ${rotationStrategy.title}]...",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        lastTested?.let {
                            Text(
                                text = "${it.ip}:${it.port} • ${it.protocol} • ${it.anonymity} • Quality ${it.qualityScore}/100 ${getFlagEmoji(it.countryCode)} ${it.country}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (isWideScreen) {
            // DESKTOP / TABLET TWO-COLUMN LAYOUT
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left Column (Controls, Success Gauge, Strategy)
                Column(
                    modifier = Modifier.weight(0.42f),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Success Rate Gauge & Primary Actions
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            SuccessRateCircle(
                                successRate = successRate,
                                checkedCount = checkedCount,
                                workingCount = workingCount,
                                size = 150.dp
                            )

                            // Action buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (isChecking) viewModel.stopChecking() else viewModel.startChecking()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("check_all_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isChecking) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary
                                    )
                                ) {
                                    Icon(
                                        imageVector = if (isChecking) Icons.Default.Stop else Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isChecking) "Stop" else "Verify",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }

                                Button(
                                    onClick = { viewModel.startScraping() },
                                    enabled = !isScraping,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("scrape_all_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFF1F5F9),
                                        contentColor = Color(0xFF334155)
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
                                ) {
                                    if (isScraping) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color(0xFF334155), strokeWidth = 2.dp)
                                    } else {
                                        Icon(imageVector = Icons.Default.Cached, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (isScraping) "Scraping" else "Scrape",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }

                                OutlinedButton(
                                    onClick = { viewModel.clearFailedProxies() },
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .height(48.dp)
                                        .testTag("clear_failed_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Icon(imageVector = Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(text = "Clean", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    // Customizable Proxy Rotation Strategy Selector
                    RotationStrategySelector(
                        selectedStrategy = rotationStrategy,
                        onStrategySelected = { viewModel.setRotationStrategy(it) }
                    )

                    // Diagnostics Tip
                    TipCard()
                }

                // Right Column (Stats Grid, Anonymity breakdown, Protocol, Leaderboard Table)
                Column(
                    modifier = Modifier.weight(0.58f),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Numerical Metrics Grid (2x2)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatCard(
                            title = "Working Proxies",
                            value = workingProxies.size.toString(),
                            color = Color(0xFF10B981),
                            subValue = "+${workingProxies.size} online",
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            title = "Total Stored",
                            value = allProxies.size.toString(),
                            color = MaterialTheme.colorScheme.primary,
                            subValue = "Scraped pool",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatCard(
                            title = "Tested Session",
                            value = checkedCount.toString(),
                            subValue = "Checked IPs",
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            title = "Failed Count",
                            value = failedCount.toString(),
                            color = Color(0xFFEF4444),
                            subValue = "Offline pool",
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            title = "Whitelisted",
                            value = pinnedCount.toString(),
                            color = Color(0xFFD97706),
                            subValue = "Pinned & safe",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Anonymity Level Distribution Card
                    AnonymityBreakdownCard(
                        eliteCount = eliteCount,
                        anonymousCount = anonymousCount,
                        transparentCount = transparentCount
                    )

                    // Protocol Allocation Card
                    ProtocolAllocationCard(
                        httpCount = httpCount,
                        httpWorking = httpWorking,
                        socks4Count = socks4Count,
                        socks4Working = socks4Working,
                        socks5Count = socks5Count,
                        socks5Working = socks5Working
                    )

                    // Real-time Ranked Proxies Table with Location Filter & CSV/JSON Export
                    ProxyLeaderboardCard(
                        proxies = dashboardFilteredProxies,
                        selectedLocation = dashboardLocationFilter,
                        availableLocations = uniqueCountries,
                        onSelectLocation = { viewModel.dashboardLocationFilter.value = it },
                        onExportCsv = { viewModel.exportProxiesList(context, dashboardFilteredProxies, "CSV") },
                        onExportJson = { viewModel.exportProxiesList(context, dashboardFilteredProxies, "JSON") }
                    )
                }
            }
        } else {
            // MOBILE COMPACT STACKED LAYOUT

            // Success Circle & Key Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Card(
                    modifier = Modifier
                        .weight(1.1f)
                        .height(180.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        SuccessRateCircle(
                            successRate = successRate,
                            checkedCount = checkedCount,
                            workingCount = workingCount,
                            size = 140.dp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(180.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Button(
                        onClick = {
                            if (isChecking) viewModel.stopChecking() else viewModel.startChecking()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("check_all_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isChecking) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(
                            imageVector = if (isChecking) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = if (isChecking) "Stop Test" else "Verify All", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    Button(
                        onClick = { viewModel.startScraping() },
                        enabled = !isScraping,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("scrape_all_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFF1F5F9),
                            contentColor = Color(0xFF334155)
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        if (isScraping) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color(0xFF334155), strokeWidth = 2.dp)
                        } else {
                            Icon(imageVector = Icons.Default.Cached, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = if (isScraping) "Scraping..." else "Scrape Fast", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }

                    OutlinedButton(
                        onClick = { viewModel.clearFailedProxies() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("clear_failed_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Clear Failed", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }

            // Customizable Rotation Strategy Selector
            RotationStrategySelector(
                selectedStrategy = rotationStrategy,
                onStrategySelected = { viewModel.setRotationStrategy(it) }
            )

            // Numerical Metrics Grid
            Row(modifier = Modifier.fillMaxWidth()) {
                StatCard(
                    title = "Working Proxies",
                    value = workingProxies.size.toString(),
                    color = Color(0xFF10B981),
                    subValue = "+${workingProxies.size} online",
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                StatCard(
                    title = "Total Stored",
                    value = allProxies.size.toString(),
                    color = MaterialTheme.colorScheme.primary,
                    subValue = "Scraped count",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                StatCard(
                    title = "Tested Session",
                    value = checkedCount.toString(),
                    subValue = "Checked IPs",
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                StatCard(
                    title = "Whitelisted",
                    value = pinnedCount.toString(),
                    color = Color(0xFFD97706),
                    subValue = "Pinned & safe",
                    modifier = Modifier.weight(1f)
                )
            }

            // Anonymity Level Distribution Card
            AnonymityBreakdownCard(
                eliteCount = eliteCount,
                anonymousCount = anonymousCount,
                transparentCount = transparentCount
            )

            // Protocol Distribution Card
            ProtocolAllocationCard(
                httpCount = httpCount,
                httpWorking = httpWorking,
                socks4Count = socks4Count,
                socks4Working = socks4Working,
                socks5Count = socks5Count,
                socks5Working = socks5Working
            )

            // Real-Time Proxy Leaderboard Table with Location Filter & CSV/JSON Export
            ProxyLeaderboardCard(
                proxies = dashboardFilteredProxies,
                selectedLocation = dashboardLocationFilter,
                availableLocations = uniqueCountries,
                onSelectLocation = { viewModel.dashboardLocationFilter.value = it },
                onExportCsv = { viewModel.exportProxiesList(context, dashboardFilteredProxies, "CSV") },
                onExportJson = { viewModel.exportProxiesList(context, dashboardFilteredProxies, "JSON") }
            )

            // Tip Card
            TipCard()
        }
    }
}

@Composable
fun ProtocolAllocationCard(
    httpCount: Int,
    httpWorking: Int,
    socks4Count: Int,
    socks4Working: Int,
    socks5Count: Int,
    socks5Working: Int
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Layers,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Protocol Allocation",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp)
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            // HTTP Stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).background(Color(0xFF3B82F6), shape = RoundedCornerShape(4.dp)))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "HTTP Proxies", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
                Text(
                    text = "$httpWorking active / $httpCount total",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color(0xFF64748B)
                )
            }

            // SOCKS4 Stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).background(Color(0xFF8B5CF6), shape = RoundedCornerShape(4.dp)))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "SOCKS4 Proxies", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
                Text(
                    text = "$socks4Working active / $socks4Count total",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color(0xFF64748B)
                )
            }

            // SOCKS5 Stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).background(Color(0xFF10B981), shape = RoundedCornerShape(4.dp)))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "SOCKS5 Proxies", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
                Text(
                    text = "$socks5Working active / $socks5Count total",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color(0xFF64748B)
                )
            }
        }
    }
}

/**
 * Real-time Ranked Proxies Leaderboard Table.
 * Renders proxies ordered by quality score (0-100) with live anonymity detection badges.
 */
@Composable
fun ProxyLeaderboardCard(
    proxies: List<ProxyEntity>,
    selectedLocation: String = "All",
    availableLocations: List<String> = emptyList(),
    onSelectLocation: (String) -> Unit = {},
    onExportCsv: () -> Unit = {},
    onExportJson: () -> Unit = {}
) {
    val topProxies = proxies.sortedByDescending { it.qualityScore }.take(8)
    val locationChips = listOf("All") + availableLocations.filter {
        it.isNotBlank() && !it.equals("Unknown", ignoreCase = true)
    }.take(10)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.TrendingUp,
                        contentDescription = null,
                        tint = Color(0xFF10B981),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Real-Time Performance Feed",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onExportCsv,
                        enabled = proxies.isNotEmpty(),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("dashboard_export_csv_button"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Export CSV",
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "CSV", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = onExportJson,
                        enabled = proxies.isNotEmpty(),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("dashboard_export_json_button"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Export JSON",
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "JSON", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Location Filter Chips
            if (locationChips.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Filter by location",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    locationChips.forEach { loc ->
                        FilterChip(
                            selected = selectedLocation.equals(loc, ignoreCase = true),
                            onClick = { onSelectLocation(loc) },
                            modifier = Modifier.testTag("dashboard_location_chip_${loc.lowercase().replace(" ", "_")}"),
                            label = {
                                Text(
                                    text = loc,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }

            if (topProxies.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (selectedLocation.equals("All", ignoreCase = true)) {
                            "No tested proxies yet. Hit 'Verify All' to rate proxies!"
                        } else {
                            "No proxies match location '$selectedLocation'."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF64748B)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    topProxies.forEachIndexed { index, proxy ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (index % 2 == 0) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                    else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                )
                                Text(text = getFlagEmoji(proxy.countryCode), fontSize = 13.sp)
                                Column {
                                    Text(
                                        text = proxy.connectionString,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ProtocolBadge(protocol = proxy.protocol)
                                        if (proxy.isChecked) {
                                            AnonymityBadge(anonymity = proxy.anonymity)
                                        }
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LatencyBadge(latencyMs = proxy.latency)
                                SuccessRateBadge(successRate = proxy.successRate)
                                QualityScoreBadge(score = proxy.qualityScore)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TipCard() {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF8F9FF)),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = "Diagnostics & Rotation Strategy",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                )
                Text(
                    text = "Toggle rotation strategy above to switch between Random dispersal, Sequential round-robin, and Quality-Based prioritization during testing and scraping.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = Color(0xFF475569)
                )
            }
        }
    }
}
