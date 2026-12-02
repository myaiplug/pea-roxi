package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RotationStrategy
import com.example.ui.components.RotationStrategySelector
import com.example.ui.viewmodel.ProxyViewModel

@Composable
fun SettingsScreen(viewModel: ProxyViewModel) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    // State Collectors
    val targetUrl by viewModel.targetUrl.collectAsState()
    val timeoutMs by viewModel.timeoutMs.collectAsState()
    val threadCount by viewModel.threadCount.collectAsState()
    val resolveGeoIP by viewModel.resolveGeoIP.collectAsState()

    val isRotatorRunning by viewModel.isRotatorRunning.collectAsState()
    val rotatedLogs by viewModel.rotatedProxyLogs.collectAsState()
    val activeRotatedProxy by viewModel.activeRotatedProxy.collectAsState()
    val rotationInterval by viewModel.rotationIntervalSeconds.collectAsState()
    val rotationStrategy by viewModel.rotationStrategy.collectAsState()

    var activeTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Column {
            Text(
                text = "Settings & Gateway",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Configure engine performance, rotating gateway, or check cross-platform setup instructions",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Tabs
        TabRow(selectedTabIndex = activeTab) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                text = { Text("Performance", fontSize = 12.sp) }
            )
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                text = { Text("Rotator", fontSize = 12.sp) }
            )
            Tab(
                selected = activeTab == 2,
                onClick = { activeTab = 2 },
                text = { Text("Traffic Gen", fontSize = 12.sp) }
            )
            Tab(
                selected = activeTab == 3,
                onClick = { activeTab = 3 },
                text = { Text("Setup", fontSize = 12.sp) }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        when (activeTab) {
            0 -> PerformanceTab(
                targetUrl = targetUrl,
                onTargetUrlChange = { viewModel.targetUrl.value = it },
                timeoutMs = timeoutMs,
                onTimeoutChange = { viewModel.timeoutMs.value = it },
                threadCount = threadCount,
                onThreadCountChange = { viewModel.threadCount.value = it },
                resolveGeoIP = resolveGeoIP,
                onResolveGeoIPChange = { viewModel.resolveGeoIP.value = it },
                rotationStrategy = rotationStrategy,
                onStrategySelected = { viewModel.setRotationStrategy(it) },
                viewModel = viewModel
            )
            1 -> RotatorTab(
                isRotatorRunning = isRotatorRunning,
                activeRotatedProxy = activeRotatedProxy,
                rotationInterval = rotationInterval,
                onIntervalChange = { viewModel.rotationIntervalSeconds.value = it },
                rotationStrategy = rotationStrategy,
                onStrategySelected = { viewModel.setRotationStrategy(it) },
                rotatedLogs = rotatedLogs,
                onStart = { viewModel.startRotator() },
                onStop = { viewModel.stopRotator() },
                onClearLogs = { viewModel.clearRotatorLogs() }
            )
            2 -> TrafficGenTab(
                viewModel = viewModel,
                rotationStrategy = rotationStrategy,
                onStrategySelected = { viewModel.setRotationStrategy(it) }
            )
            3 -> InstructionsTab(clipboardManager = clipboardManager)
        }
    }
}

@Composable
fun PerformanceTab(
    targetUrl: String,
    onTargetUrlChange: (String) -> Unit,
    timeoutMs: Long,
    onTimeoutChange: (Long) -> Unit,
    threadCount: Int,
    onThreadCountChange: (Int) -> Unit,
    resolveGeoIP: Boolean,
    onResolveGeoIPChange: (Boolean) -> Unit,
    rotationStrategy: RotationStrategy,
    onStrategySelected: (RotationStrategy) -> Unit,
    viewModel: ProxyViewModel
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Build,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Diagnostics & Engine Configuration",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            // Target URL
            Column {
                Text(text = "Testing target URL", style = MaterialTheme.typography.labelSmall)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = targetUrl,
                    onValueChange = onTargetUrlChange,
                    modifier = Modifier.fillMaxWidth().testTag("config_target_url"),
                    shape = RoundedCornerShape(8.dp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                )
                Text(
                    text = "The checker sends an HTTP payload to verify connectivity. We recommend leaving this as google.com or httpbin.org.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            // Connection Timeout Slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Connect Timeout Limit", style = MaterialTheme.typography.labelSmall)
                    Text(
                        text = "${timeoutMs}ms",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Slider(
                    value = timeoutMs.toFloat(),
                    onValueChange = { onTimeoutChange(it.toLong()) },
                    valueRange = 1000f..10000f,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Threads concurrency count Slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Max Concurrent Threads", style = MaterialTheme.typography.labelSmall)
                    Text(
                        text = "$threadCount threads",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Slider(
                    value = threadCount.toFloat(),
                    onValueChange = { onThreadCountChange(it.toInt()) },
                    valueRange = 1f..50f,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "A higher thread count accelerates checks but consumes more network bandwidth and hardware resources.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            // System-wide Rotation Strategy Selector
            RotationStrategySelector(
                selectedStrategy = rotationStrategy,
                onStrategySelected = onStrategySelected
            )

            HorizontalDivider()

            // Resolve GeoIP Location Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Resolve Location (Geo-IP)",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Query country of alive proxies from public GeoIP API",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = resolveGeoIP,
                    onCheckedChange = onResolveGeoIPChange
                )
            }

            HorizontalDivider()

            // Database Wipe Action Button
            Button(
                onClick = { viewModel.clearAllProxies() },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE74C3C)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().testTag("wipe_db_button")
            ) {
                Text(text = "Wipe Saved Proxies Database", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun RotatorTab(
    isRotatorRunning: Boolean,
    activeRotatedProxy: com.example.data.model.ProxyEntity?,
    rotationInterval: Int,
    onIntervalChange: (Int) -> Unit,
    rotationStrategy: RotationStrategy,
    onStrategySelected: (RotationStrategy) -> Unit,
    rotatedLogs: List<ProxyViewModel.RotatorLog>,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onClearLogs: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isWide = configuration.screenWidthDp >= 840

    if (isWide) {
        // Desktop / Tablet 2-Column Side-by-Side Layout
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left Column: Controls & Strategy Selector
            Column(
                modifier = Modifier.weight(0.48f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                RotatorControlsCard(
                    isRotatorRunning = isRotatorRunning,
                    activeRotatedProxy = activeRotatedProxy,
                    rotationInterval = rotationInterval,
                    onIntervalChange = onIntervalChange,
                    onStart = onStart,
                    onStop = onStop,
                    onClearLogs = onClearLogs
                )

                RotationStrategySelector(
                    selectedStrategy = rotationStrategy,
                    onStrategySelected = onStrategySelected
                )
            }

            // Right Column: Live Terminal Feed
            Box(modifier = Modifier.weight(0.52f)) {
                RotatorLogsCard(rotatedLogs = rotatedLogs, height = 480.dp)
            }
        }
    } else {
        // Mobile Compact Stacked Layout
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            RotatorControlsCard(
                isRotatorRunning = isRotatorRunning,
                activeRotatedProxy = activeRotatedProxy,
                rotationInterval = rotationInterval,
                onIntervalChange = onIntervalChange,
                onStart = onStart,
                onStop = onStop,
                onClearLogs = onClearLogs
            )

            RotationStrategySelector(
                selectedStrategy = rotationStrategy,
                onStrategySelected = onStrategySelected
            )

            RotatorLogsCard(rotatedLogs = rotatedLogs, height = 220.dp)
        }
    }
}

@Composable
fun RotatorControlsCard(
    isRotatorRunning: Boolean,
    activeRotatedProxy: com.example.data.model.ProxyEntity?,
    rotationInterval: Int,
    onIntervalChange: (Int) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onClearLogs: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Loop,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Proxy Rotation Gateway",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            Text(
                text = "Runs a local simulated rotative forwarding client. Automatically cycles connection routes through your online proxies using the active strategy.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Current Rotating IP Panel
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isRotatorRunning) Color(0xFF2ECC71).copy(alpha = 0.1f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "ACTIVE GATEWAY OUTBOUND IP",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = activeRotatedProxy?.connectionString ?: "GATEWAY INACTIVE",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = if (isRotatorRunning) Color(0xFF2ECC71) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        activeRotatedProxy?.let {
                            Text(
                                text = "${it.protocol} • ${it.country} • Quality ${it.qualityScore}/100 • ${it.anonymity}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(
                                if (isRotatorRunning) Color(0xFF2ECC71) else Color(0xFFE74C3C),
                                shape = RoundedCornerShape(6.dp)
                            )
                    )
                }
            }

            // Rotation Interval
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Rotation Period", style = MaterialTheme.typography.labelSmall)
                    Text(
                        text = "Every ${rotationInterval}s",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Slider(
                    value = rotationInterval.toFloat(),
                    onValueChange = { onIntervalChange(it.toInt()) },
                    valueRange = 5f..60f,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { if (isRotatorRunning) onStop() else onStart() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRotatorRunning) Color(0xFFE74C3C) else Color(0xFF2ECC71)
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).testTag("toggle_rotator_button")
                ) {
                    Icon(
                        imageVector = if (isRotatorRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = if (isRotatorRunning) "Stop Rotator" else "Start Rotator")
                }

                OutlinedButton(
                    onClick = onClearLogs,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(0.7f)
                ) {
                    Text(text = "Clear Logs")
                }
            }
        }
    }
}

@Composable
fun RotatorLogsCard(
    rotatedLogs: List<ProxyViewModel.RotatorLog>,
    height: androidx.compose.ui.unit.Dp
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Black),
        modifier = Modifier.fillMaxWidth().height(height)
    ) {
        Column(modifier = Modifier.padding(14.dp).fillMaxSize()) {
            Text(
                text = "Gateway Routing Live Feed",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFF2ECC71)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (rotatedLogs.isEmpty()) {
                    Text(
                        text = "> Log terminal ready. Start the rotator server to observe traffic...",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = Color.Gray,
                        modifier = Modifier.padding(4.dp)
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(rotatedLogs) { log ->
                            val color = when (log.type) {
                                "ERROR" -> Color(0xFFE74C3C)
                                "ROTATION" -> Color(0xFF3498DB)
                                "FORWARD" -> Color(0xFF1ABC9C)
                                else -> Color(0xFF2ECC71)
                            }
                            Text(
                                text = "[${log.type}] ${log.message}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp
                                ),
                                color = color,
                                modifier = Modifier.padding(vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InstructionsTab(clipboardManager: ClipboardManager) {
    val context = LocalContext.current

    val setupGuides = listOf(
        SetupGuide(
            os = "Android Mobile (Wi-Fi)",
            steps = "1. Go to Android Settings > Network & Internet > Wi-Fi.\n2. Tap the gear/cog next to your active network.\n3. Tap 'Edit/Modify Network' (pencil icon).\n4. Expand 'Advanced options'.\n5. Change 'Proxy' to 'Manual'.\n6. Enter the copied Proxy IP as 'Proxy hostname' and the port. Tap Save."
        ),
        SetupGuide(
            os = "iOS Mobile (iPhone / iPad)",
            steps = "1. Open iOS Settings > Wi-Fi.\n2. Tap the blue (i) info icon next to your active network.\n3. Scroll to the bottom and tap 'Configure Proxy'.\n4. Select 'Manual'.\n5. Enter the Server (IP) and Port. Tap Save."
        ),
        SetupGuide(
            os = "Windows Desktop (10 / 11)",
            steps = "1. Open Windows Settings (Win + I) > Network & Internet.\n2. Tap 'Proxy' on the left side list.\n3. Scroll to 'Manual proxy setup' and toggle 'Use a proxy server' to ON.\n4. Enter the verified Proxy IP and Port. Click Save."
        ),
        SetupGuide(
            os = "macOS Desktop",
            steps = "1. Open Apple Menu > System Settings > Network.\n2. Select your active service (Wi-Fi/Ethernet) and tap 'Details...'.\n3. Tap 'Proxies' in the sidebar.\n4. Toggle 'Web Proxy (HTTP)' or 'SOCKS Proxy' to ON.\n5. Fill in the IP and Port. Save."
        ),
        SetupGuide(
            os = "Linux Desktop (GNOME / KDE / CLI)",
            steps = "1. GNOME/KDE: Settings > Network > Network Proxy > Select Manual.\n2. Or via terminal:\ngsettings set org.gnome.system.proxy mode 'manual'\ngsettings set org.gnome.system.proxy.http host '[IP]'\ngsettings set org.gnome.system.proxy.http port [PORT]\n3. For SOCKS5: gsettings set org.gnome.system.proxy.socks host '[IP]'; gsettings set org.gnome.system.proxy.socks port [PORT]"
        ),
        SetupGuide(
            os = "Terminal (cURL & Bash)",
            steps = "To route terminal commands through an HTTP or SOCKS proxy:\n\ncurl -x http://[IP]:[PORT] https://api.ipify.org\n\nFor SOCKS5:\ncurl -x socks5h://[IP]:[PORT] https://api.ipify.org\n\nGlobal export:\nexport all_proxy=socks5h://[IP]:[PORT]"
        ),
        SetupGuide(
            os = "Python (Requests)",
            steps = "import requests\n\nproxies = {\n    'http': 'http://[IP]:[PORT]',\n    'https': 'http://[IP]:[PORT]',\n}\n\nr = requests.get('https://api.ipify.org', proxies=proxies)\nprint(r.text)"
        ),
        SetupGuide(
            os = "Node.js (Axios / Fetch)",
            steps = "const axios = require('axios');\n\naxios.get('https://api.ipify.org', {\n  proxy: {\n    host: '[IP]',\n    port: [PORT]\n  }\n}).then(r => console.log(r.data));"
        )
    )

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LibraryBooks,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Cross-Platform Setup Guides",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            setupGuides.forEach { guide ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF8F9FF)),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = guide.os,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )

                            IconButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(guide.steps))
                                    Toast.makeText(context, "Copied guide to Clipboard", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Copy guide",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = guide.steps,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = if (guide.os.contains("cURL") || guide.os.contains("Python") || guide.os.contains("Axios")) FontFamily.Monospace else FontFamily.Default
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TrafficGenTab(
    viewModel: com.example.ui.viewmodel.ProxyViewModel,
    rotationStrategy: RotationStrategy,
    onStrategySelected: (RotationStrategy) -> Unit
) {
    val isRunning by viewModel.isTrafficRunning.collectAsState()
    val targetUrl by viewModel.trafficTargetUrl.collectAsState()
    val timeoutSeconds by viewModel.trafficTimeoutSeconds.collectAsState()
    val logs by viewModel.trafficLogs.collectAsState()
    val workingProxies by viewModel.workingProxies.collectAsState()

    val configuration = LocalConfiguration.current
    val isWide = configuration.screenWidthDp >= 840

    if (isWide) {
        // Desktop / Tablet 2-Column Side-by-Side Layout
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier.weight(0.48f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TrafficGenControlsCard(
                    isRunning = isRunning,
                    targetUrl = targetUrl,
                    onTargetUrlChange = { viewModel.trafficTargetUrl.value = it },
                    timeoutSeconds = timeoutSeconds,
                    onTimeoutChange = { viewModel.trafficTimeoutSeconds.value = it },
                    threshold = viewModel.trafficSuccessRateThreshold.collectAsState().value,
                    onThresholdChange = { viewModel.trafficSuccessRateThreshold.value = it },
                    workingProxiesCount = workingProxies.size,
                    onToggleTraffic = {
                        if (isRunning) viewModel.stopTrafficGenerator()
                        else viewModel.startTrafficGenerator()
                    }
                )

                RotationStrategySelector(
                    selectedStrategy = rotationStrategy,
                    onStrategySelected = onStrategySelected
                )
            }

            Box(modifier = Modifier.weight(0.52f)) {
                TrafficGenLogsCard(logs = logs, isRunning = isRunning, height = 480.dp)
            }
        }
    } else {
        // Mobile Compact Stacked Layout
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TrafficGenControlsCard(
                isRunning = isRunning,
                targetUrl = targetUrl,
                onTargetUrlChange = { viewModel.trafficTargetUrl.value = it },
                timeoutSeconds = timeoutSeconds,
                onTimeoutChange = { viewModel.trafficTimeoutSeconds.value = it },
                threshold = viewModel.trafficSuccessRateThreshold.collectAsState().value,
                onThresholdChange = { viewModel.trafficSuccessRateThreshold.value = it },
                workingProxiesCount = workingProxies.size,
                onToggleTraffic = {
                    if (isRunning) viewModel.stopTrafficGenerator()
                    else viewModel.startTrafficGenerator()
                }
            )

            RotationStrategySelector(
                selectedStrategy = rotationStrategy,
                onStrategySelected = onStrategySelected
            )

            TrafficGenLogsCard(logs = logs, isRunning = isRunning, height = 260.dp)
        }
    }
}

@Composable
fun TrafficGenControlsCard(
    isRunning: Boolean,
    targetUrl: String,
    onTargetUrlChange: (String) -> Unit,
    timeoutSeconds: Int,
    onTimeoutChange: (Int) -> Unit,
    threshold: Int,
    onThresholdChange: (Int) -> Unit,
    workingProxiesCount: Int,
    onToggleTraffic: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Automated Traffic Generator",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Sequentially visits target URL routing each request through verified working proxies using the chosen rotation strategy.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = targetUrl,
                onValueChange = onTargetUrlChange,
                label = { Text("Target URL") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                enabled = !isRunning
            )
            Spacer(modifier = Modifier.height(12.dp))

            Column {
                Text(
                    text = "Interval / Timeout: ${timeoutSeconds}s",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = timeoutSeconds.toFloat(),
                    onValueChange = { onTimeoutChange(it.toInt()) },
                    valueRange = 1f..60f,
                    enabled = !isRunning
                )
            }
            Spacer(modifier = Modifier.height(12.dp))

            Column {
                Text(
                    text = "Alert Threshold: ${threshold}% Success Rate",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = threshold.toFloat(),
                    onValueChange = { onThresholdChange(it.toInt()) },
                    valueRange = 10f..100f,
                    enabled = !isRunning
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            if (workingProxiesCount == 0) {
                Text(
                    text = "Warning: No working proxies available. Check proxies first.",
                    color = Color(0xFFE74C3C),
                    style = MaterialTheme.typography.labelSmall
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            Button(
                onClick = onToggleTraffic,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRunning) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = "Action",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isRunning) "Stop Generator" else "Start Generator",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun TrafficGenLogsCard(
    logs: List<String>,
    isRunning: Boolean,
    height: androidx.compose.ui.unit.Dp
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
        modifier = Modifier.fillMaxWidth().height(height)
    ) {
        Column(modifier = Modifier.padding(16.dp).fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Live Log Output",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF94A3B8)
                )
                if (isRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        color = Color(0xFF10B981),
                        strokeWidth = 2.dp
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color.Black, RoundedCornerShape(8.dp))
                    .padding(8.dp)
            ) {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(logs) { log ->
                        Text(
                            text = log,
                            color = if (log.contains("SUCCESS")) Color(0xFF10B981) else if (log.contains("FAILED") || log.contains("ALERT")) Color(0xFFEF4444) else Color(0xFFE2E8F0),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

data class SetupGuide(val os: String, val steps: String)
