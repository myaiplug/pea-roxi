package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProxyEntity
import com.example.ui.components.ActiveDeviceProxyBanner
import com.example.ui.components.AnonymityBadge
import com.example.ui.components.LatencyBadge
import com.example.ui.components.ProtocolBadge
import com.example.ui.components.QualityScoreBadge
import com.example.ui.components.SuccessRateBadge
import com.example.ui.components.WhitelistBadge
import com.example.ui.components.WhitelistPinButton
import com.example.ui.components.getFlagEmoji
import com.example.ui.viewmodel.ProxyViewModel

@Composable
fun ProxyListScreen(viewModel: ProxyViewModel) {
    val context = LocalContext.current
    val allProxies by viewModel.allProxies.collectAsState()
    val filteredProxies by viewModel.filteredProxies.collectAsState()
    val uniqueCountries by viewModel.uniqueCountries.collectAsState()

    // State bindings
    val searchQuery by viewModel.searchQuery.collectAsState()
    val filterProtocol by viewModel.filterProtocol.collectAsState()
    val filterCountry by viewModel.filterCountry.collectAsState()
    val filterCity by viewModel.filterCity.collectAsState()
    val filterAnonymity by viewModel.filterAnonymity.collectAsState()
    val maxLatencyFilter by viewModel.maxLatencyFilter.collectAsState()
    val appliedDeviceProxy by viewModel.appliedDeviceProxy.collectAsState()
    val pinnedCount by viewModel.pinnedCount.collectAsState()
    val filterOnlyPinned by viewModel.filterOnlyPinned.collectAsState()

    // Dialog & selection states
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedProxyForSheet by remember { mutableStateOf<ProxyEntity?>(null) }
    var selectedProxyForDesktop by remember { mutableStateOf<ProxyEntity?>(null) }
    var showExportDropdown by remember { mutableStateOf(false) }
    var showFiltersPanel by remember { mutableStateOf(false) }

    // Dropdown expand states
    var protoMenuExpanded by remember { mutableStateOf(false) }
    var countryMenuExpanded by remember { mutableStateOf(false) }

    // Responsiveness check
    val configuration = LocalConfiguration.current
    val isWideScreen = configuration.screenWidthDp >= 840

    // Auto-select first proxy for desktop view if none selected
    val activeDesktopProxy = selectedProxyForDesktop ?: filteredProxies.firstOrNull()

    // Anonymity counts
    val eliteCount = allProxies.count { it.anonymity.equals("Elite", ignoreCase = true) }
    val anonCount = allProxies.count { it.anonymity.equals("Anonymous", ignoreCase = true) }
    val transCount = allProxies.count { it.anonymity.equals("Transparent", ignoreCase = true) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (isWideScreen) {
            // DESKTOP RESPONSIVE TWO-PANE (LIST - DETAIL) LAYOUT
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left Pane: Search, Anonymity Quick Filter Bar, and Proxy List (60% width)
                Column(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ActiveDeviceProxyBanner(
                        appliedProxy = appliedDeviceProxy,
                        onDisconnect = { viewModel.clearAppliedDeviceProxy(context) }
                    )

                    ProxyListHeader(
                        filteredCount = filteredProxies.size,
                        pinnedCount = pinnedCount,
                        filterOnlyPinned = filterOnlyPinned,
                        onToggleOnlyPinned = { viewModel.filterOnlyPinned.value = !filterOnlyPinned },
                        showFiltersPanel = showFiltersPanel,
                        onToggleFilters = { showFiltersPanel = !showFiltersPanel },
                        onPinHighPerformers = { viewModel.pinHighPerformers(70) },
                        onExportCsv = { viewModel.exportProxies(context, "CSV") },
                        onExportJson = { viewModel.exportProxies(context, "JSON") }
                    )

                    // Quick Search Field
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.searchQuery.value = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_field"),
                        placeholder = { Text("Search by IP, port, or location...") },
                        leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null) },
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    // Dedicated Anonymity Quick Filter Bar
                    AnonymityQuickFilterRow(
                        currentFilter = filterAnonymity,
                        totalCount = allProxies.size,
                        eliteCount = eliteCount,
                        anonCount = anonCount,
                        transCount = transCount,
                        onSelectFilter = { viewModel.filterAnonymity.value = it }
                    )

                    // Collapsible Advanced Filters Drawer
                    AnimatedVisibility(visible = showFiltersPanel) {
                        AdvancedFiltersCard(
                            filterProtocol = filterProtocol,
                            filterCountry = filterCountry,
                            filterCity = filterCity,
                            filterAnonymity = filterAnonymity,
                            maxLatencyFilter = maxLatencyFilter,
                            filterOnlyPinned = filterOnlyPinned,
                            uniqueCountries = uniqueCountries,
                            onProtocolChange = { viewModel.filterProtocol.value = it },
                            onCountryChange = { viewModel.filterCountry.value = it },
                            onCityChange = { viewModel.filterCity.value = it },
                            onAnonymityChange = { viewModel.filterAnonymity.value = it },
                            onLatencyChange = { viewModel.maxLatencyFilter.value = it },
                            onToggleOnlyPinned = { viewModel.filterOnlyPinned.value = it },
                            onReset = {
                                viewModel.searchQuery.value = ""
                                viewModel.filterProtocol.value = "All"
                                viewModel.filterCountry.value = "All"
                                viewModel.filterCity.value = ""
                                viewModel.filterAnonymity.value = "All"
                                viewModel.maxLatencyFilter.value = 5000L
                                viewModel.filterOnlyPinned.value = false
                            }
                        )
                    }

                    // Proxy List
                    if (filteredProxies.isEmpty()) {
                        EmptyProxyState()
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredProxies, key = { it.id }) { proxy ->
                                val isSelected = activeDesktopProxy?.id == proxy.id
                                ProxyListItem(
                                    proxy = proxy,
                                    isSelected = isSelected,
                                    onTogglePin = { viewModel.togglePinProxy(proxy) },
                                    onClick = { selectedProxyForDesktop = proxy }
                                )
                            }
                        }
                    }
                }

                // Right Pane: Sticky Proxy Detail & Inspection Station (42% width)
                Box(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                ) {
                    if (activeDesktopProxy != null) {
                        ProxyDetailStation(
                            proxy = activeDesktopProxy,
                            viewModel = viewModel
                        )
                    } else {
                        Card(
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Select a proxy to inspect details & tunnel configuration",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // MOBILE COMPACT SINGLE-PANE LAYOUT
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ActiveDeviceProxyBanner(
                    appliedProxy = appliedDeviceProxy,
                    onDisconnect = { viewModel.clearAppliedDeviceProxy(context) }
                )

                ProxyListHeader(
                    filteredCount = filteredProxies.size,
                    pinnedCount = pinnedCount,
                    filterOnlyPinned = filterOnlyPinned,
                    onToggleOnlyPinned = { viewModel.filterOnlyPinned.value = !filterOnlyPinned },
                    showFiltersPanel = showFiltersPanel,
                    onToggleFilters = { showFiltersPanel = !showFiltersPanel },
                    onPinHighPerformers = { viewModel.pinHighPerformers(70) },
                    onExportCsv = { viewModel.exportProxies(context, "CSV") },
                    onExportJson = { viewModel.exportProxies(context, "JSON") }
                )

                // Quick Search Field
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.searchQuery.value = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_field"),
                    placeholder = { Text("Search by IP, port, or location...") },
                    leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null) },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                // Dedicated Anonymity Quick Filter Bar
                AnonymityQuickFilterRow(
                    currentFilter = filterAnonymity,
                    totalCount = allProxies.size,
                    eliteCount = eliteCount,
                    anonCount = anonCount,
                    transCount = transCount,
                    onSelectFilter = { viewModel.filterAnonymity.value = it }
                )

                // Collapsible Advanced Filters Drawer
                AnimatedVisibility(visible = showFiltersPanel) {
                    AdvancedFiltersCard(
                        filterProtocol = filterProtocol,
                        filterCountry = filterCountry,
                        filterCity = filterCity,
                        filterAnonymity = filterAnonymity,
                        maxLatencyFilter = maxLatencyFilter,
                        filterOnlyPinned = filterOnlyPinned,
                        uniqueCountries = uniqueCountries,
                        onProtocolChange = { viewModel.filterProtocol.value = it },
                        onCountryChange = { viewModel.filterCountry.value = it },
                        onCityChange = { viewModel.filterCity.value = it },
                        onAnonymityChange = { viewModel.filterAnonymity.value = it },
                        onLatencyChange = { viewModel.maxLatencyFilter.value = it },
                        onToggleOnlyPinned = { viewModel.filterOnlyPinned.value = it },
                        onReset = {
                            viewModel.searchQuery.value = ""
                            viewModel.filterProtocol.value = "All"
                            viewModel.filterCountry.value = "All"
                            viewModel.filterCity.value = ""
                            viewModel.filterAnonymity.value = "All"
                            viewModel.maxLatencyFilter.value = 5000L
                            viewModel.filterOnlyPinned.value = false
                        }
                    )
                }

                // Proxy List
                if (filteredProxies.isEmpty()) {
                    EmptyProxyState()
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredProxies, key = { it.id }) { proxy ->
                            ProxyListItem(
                                proxy = proxy,
                                isSelected = false,
                                onTogglePin = { viewModel.togglePinProxy(proxy) }
                            ) {
                                selectedProxyForSheet = proxy
                            }
                        }
                    }
                }
            }
        }

        // Floating Action Button to Add Manual Proxy
        FloatingActionButton(
            onClick = { showAddDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
                .testTag("add_proxy_fab"),
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = "Add Proxy")
        }

        // ADD MANUAL PROXY DIALOG
        if (showAddDialog) {
            AddManualProxyDialog(
                onDismiss = { showAddDialog = false },
                onAdd = { ip, port, proto ->
                    viewModel.addManualProxy(ip, port, proto)
                    showAddDialog = false
                    Toast.makeText(context, "Proxy Added successfully!", Toast.LENGTH_SHORT).show()
                }
            )
        }

        // INTERACTIVE PROXY OPTION DIALOG / ACTION SHEET (MOBILE)
        selectedProxyForSheet?.let { proxy ->
            ProxyOptionsDialog(
                proxy = proxy,
                viewModel = viewModel,
                onDismiss = { selectedProxyForSheet = null }
            )
        }
    }
}

@Composable
fun ProxyListHeader(
    filteredCount: Int,
    pinnedCount: Int,
    filterOnlyPinned: Boolean,
    onToggleOnlyPinned: () -> Unit,
    showFiltersPanel: Boolean,
    onToggleFilters: () -> Unit,
    onPinHighPerformers: () -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit
) {
    var showExportDropdown by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (filterOnlyPinned) "Whitelisted Proxies" else "Proxy Hunter List",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                )
                if (pinnedCount > 0) {
                    Box(
                        modifier = Modifier
                            .background(Color(0xFFFEF3C7), shape = RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(imageVector = Icons.Filled.PushPin, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(11.dp))
                            Text(text = "$pinnedCount", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB45309))
                        }
                    }
                }
            }
            Text(
                text = if (filterOnlyPinned) "$filteredCount pinned high-performers (protected from rotation & pruning)"
                else "Found $filteredCount matching proxies • $pinnedCount whitelisted",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            // Whitelist Filter Toggle Button
            IconButton(
                onClick = onToggleOnlyPinned,
                modifier = Modifier.background(
                    if (filterOnlyPinned) Color(0xFFFEF3C7) else Color.Transparent,
                    shape = CircleShape
                ).border(
                    1.dp,
                    if (filterOnlyPinned) Color(0xFFF59E0B) else Color.Transparent,
                    CircleShape
                )
            ) {
                Icon(
                    imageVector = if (filterOnlyPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = "Toggle Whitelist filter",
                    tint = if (filterOnlyPinned) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Filter Toggle Button
            IconButton(
                onClick = onToggleFilters,
                modifier = Modifier.background(
                    if (showFiltersPanel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    shape = CircleShape
                )
            ) {
                Icon(imageVector = Icons.Default.FilterList, contentDescription = "Toggle Filters")
            }

            // Export & Whitelist Batch Actions Menu
            Box {
                IconButton(onClick = { showExportDropdown = true }) {
                    Icon(imageVector = Icons.Default.Share, contentDescription = "Options")
                }
                DropdownMenu(
                    expanded = showExportDropdown,
                    onDismissRequest = { showExportDropdown = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(imageVector = Icons.Filled.PushPin, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(16.dp))
                                Text("Auto-Pin 70+ Performers")
                            }
                        },
                        onClick = {
                            showExportDropdown = false
                            onPinHighPerformers()
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Export to CSV") },
                        onClick = {
                            showExportDropdown = false
                            onExportCsv()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Export to JSON") },
                        onClick = {
                            showExportDropdown = false
                            onExportJson()
                        }
                    )
                }
            }
        }
    }
}

/**
 * Dedicated Horizontal Filter Bar specifically for Anonymity Level toggling.
 */
@Composable
fun AnonymityQuickFilterRow(
    currentFilter: String,
    totalCount: Int,
    eliteCount: Int,
    anonCount: Int,
    transCount: Int,
    onSelectFilter: (String) -> Unit
) {
    val filters = listOf(
        Triple("All", "All ($totalCount)", Color(0xFF3B82F6)),
        Triple("Elite", "Elite ($eliteCount)", Color(0xFF7C3AED)),
        Triple("Anonymous", "Anonymous ($anonCount)", Color(0xFFD97706)),
        Triple("Transparent", "Transparent ($transCount)", Color(0xFF64748B))
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        filters.forEach { (key, label, accentColor) ->
            val isSelected = currentFilter.equals(key, ignoreCase = true)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (isSelected) accentColor.copy(alpha = 0.15f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    )
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) accentColor else Color(0xFFE2E8F0),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .clickable { onSelectFilter(key) }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag("filter_anonymity_$key")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (key != "All") {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(accentColor, shape = CircleShape)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp
                        ),
                        color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun AdvancedFiltersCard(
    filterProtocol: String,
    filterCountry: String,
    filterCity: String,
    filterAnonymity: String,
    maxLatencyFilter: Long,
    filterOnlyPinned: Boolean,
    uniqueCountries: List<String>,
    onProtocolChange: (String) -> Unit,
    onCountryChange: (String) -> Unit,
    onCityChange: (String) -> Unit,
    onAnonymityChange: (String) -> Unit,
    onLatencyChange: (Long) -> Unit,
    onToggleOnlyPinned: (Boolean) -> Unit,
    onReset: () -> Unit
) {
    var protoMenuExpanded by remember { mutableStateOf(false) }
    var countryMenuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "Advanced Filter Configuration", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))

                // Whitelist Pinned Only Switch
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = null,
                        tint = if (filterOnlyPinned) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Whitelist Only",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (filterOnlyPinned) Color(0xFFB45309) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    androidx.compose.material3.Switch(
                        checked = filterOnlyPinned,
                        onCheckedChange = onToggleOnlyPinned,
                        modifier = Modifier.size(width = 36.dp, height = 24.dp)
                    )
                }
            }

            // Location Filters: Country & City
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Protocol Select
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Protocol", style = MaterialTheme.typography.labelSmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(8.dp))
                            .clickable { protoMenuExpanded = true }
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = filterProtocol)
                            Icon(imageVector = Icons.Default.ExpandMore, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = protoMenuExpanded,
                            onDismissRequest = { protoMenuExpanded = false }
                        ) {
                            listOf("All", "HTTP", "SOCKS4", "SOCKS5").forEach { protocol ->
                                DropdownMenuItem(
                                    text = { Text(protocol) },
                                    onClick = {
                                        onProtocolChange(protocol)
                                        protoMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Country Filter Box
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "Country", style = MaterialTheme.typography.labelSmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(8.dp))
                            .clickable { countryMenuExpanded = true }
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (filterCountry == "All") "All Countries" else filterCountry,
                                maxLines = 1
                            )
                            Icon(imageVector = Icons.Default.ExpandMore, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = countryMenuExpanded,
                            onDismissRequest = { countryMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Countries") },
                                onClick = {
                                    onCountryChange("All")
                                    countryMenuExpanded = false
                                }
                            )
                            uniqueCountries.forEach { country ->
                                DropdownMenuItem(
                                    text = { Text(country) },
                                    onClick = {
                                        onCountryChange(country)
                                        countryMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // City / Location Custom Filter Input
            Column {
                Text(text = "City or Region Location", style = MaterialTheme.typography.labelSmall)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = filterCity,
                    onValueChange = onCityChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("e.g. Frankfurt, New York, Tokyo...") },
                    shape = RoundedCornerShape(8.dp),
                    singleLine = true
                )
            }

            // Anonymity Level Filter Options
            Column {
                Text(text = "Anonymity Level", style = MaterialTheme.typography.labelSmall)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("All", "Elite", "Anonymous", "Transparent").forEach { level ->
                        val isSelected = filterAnonymity.equals(level, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surface
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onAnonymityChange(level) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = level,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 10.sp
                                ),
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Latency Filter Slider & Quick Preset Buttons
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Max Latency Threshold", style = MaterialTheme.typography.labelSmall)
                    Text(
                        text = if (maxLatencyFilter >= 5000L) "Unlimited" else "${maxLatencyFilter}ms",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))

                // Quick Latency Preset Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        200L to "< 200ms",
                        500L to "< 500ms",
                        1000L to "< 1000ms",
                        2000L to "< 2000ms",
                        5000L to "All"
                    ).forEach { (threshold, label) ->
                        val isSelected = maxLatencyFilter == threshold
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else Color(0xFFE2E8F0),
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .clickable { onLatencyChange(threshold) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 9.sp
                                ),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Slider(
                    value = maxLatencyFilter.toFloat(),
                    onValueChange = { onLatencyChange(it.toLong()) },
                    valueRange = 100f..5000f,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Reset Button
            OutlinedButton(
                onClick = onReset,
                modifier = Modifier.align(Alignment.End),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(text = "Reset Filters")
            }
        }
    }
}

@Composable
fun EmptyProxyState() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.FilterList,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "No proxies matched current criteria",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Try clearing filters, scraping fresh seeds, or running checks.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}

/**
 * Individual Proxy list item card with selection indicator for wide screens.
 */
@Composable
fun ProxyListItem(
    proxy: ProxyEntity,
    isSelected: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("proxy_item_${proxy.ip}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.surface
        ),
        border = androidx.compose.foundation.BorderStroke(
            width = if (isSelected) 1.5.dp else if (proxy.isPinned) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary
            else if (proxy.isPinned) Color(0xFFF59E0B)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Connection Info & Protocol
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = proxy.connectionString,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    )
                    ProtocolBadge(protocol = proxy.protocol)
                    if (proxy.isPinned) {
                        WhitelistBadge()
                    }
                }

                // Country / Location Line
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(text = getFlagEmoji(proxy.countryCode), fontSize = 14.sp)
                    Text(
                        text = proxy.country,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Status parameters row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LatencyBadge(latencyMs = proxy.latency)
                    if (proxy.isChecked && proxy.isWorking) {
                        AnonymityBadge(anonymity = proxy.anonymity)
                    }
                }
            }

            // Pin button and status badges on the right
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (proxy.isChecked) {
                        QualityScoreBadge(score = proxy.qualityScore)
                        SuccessRateBadge(successRate = proxy.successRate)
                    } else {
                        Box(
                            modifier = Modifier
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "UNTESTED",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (onTogglePin != null) {
                    WhitelistPinButton(
                        isPinned = proxy.isPinned,
                        onToggle = onTogglePin
                    )
                }
            }
        }
    }
}

/**
 * Direct device network settings apply card.
 * Provides clear options for HTTP, SOCKS4, and SOCKS5 protocols,
 * applying IP and port directly to current device network configuration.
 */
@Composable
fun DeviceNetworkApplyCard(
    proxy: ProxyEntity,
    viewModel: ProxyViewModel
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val appliedDeviceProxy by viewModel.appliedDeviceProxy.collectAsState()

    var selectedProtocol by remember(proxy.id, proxy.protocol) {
        mutableStateOf(if (proxy.protocol.isNotBlank()) proxy.protocol.uppercase() else "HTTP")
    }

    val isCurrentProxyApplied = appliedDeviceProxy?.first?.id == proxy.id &&
            appliedDeviceProxy?.second.equals(selectedProtocol, ignoreCase = true)

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrentProxyApplied) Color(0xFFECFDF5)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isCurrentProxyApplied) Color(0xFF10B981)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        ),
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.SettingsEthernet,
                        contentDescription = null,
                        tint = if (isCurrentProxyApplied) Color(0xFF059669) else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Device Network Settings",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }

                if (isCurrentProxyApplied) {
                    Box(
                        modifier = Modifier
                            .background(Color(0xFF059669), shape = RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "APPLIED",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            ),
                            color = Color.White
                        )
                    }
                }
            }

            Text(
                text = "Apply IP (${proxy.ip}) & Port (${proxy.port}) to your device network settings. Select target protocol:",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Protocol Selection Tabs: HTTP, SOCKS4, SOCKS5
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("HTTP", "SOCKS4", "SOCKS5").forEach { proto ->
                    val isSelected = selectedProtocol.equals(proto, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surface
                            )
                            .border(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { selectedProtocol = proto }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = proto,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Direct Apply Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isCurrentProxyApplied) {
                    OutlinedButton(
                        onClick = { viewModel.clearAppliedDeviceProxy(context) },
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFCA5A5))
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Disconnect", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = {
                            viewModel.applyProxyToDeviceNetwork(proxy, selectedProtocol, context)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Apply to Device", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = {
                        viewModel.copyProxyToClipboard(context, proxy)
                        viewModel.openDeviceProxySettings(context)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(imageVector = Icons.Default.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Wi-Fi Settings", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            // CLI / Terminal Command Snippet
            val cliCommand = when (selectedProtocol.uppercase()) {
                "SOCKS4" -> "export all_proxy=\"socks4://${proxy.ip}:${proxy.port}\""
                "SOCKS5" -> "export all_proxy=\"socks5h://${proxy.ip}:${proxy.port}\""
                else -> "export http_proxy=\"http://${proxy.ip}:${proxy.port}\" https_proxy=\"http://${proxy.ip}:${proxy.port}\""
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F172A), shape = RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = cliCommand,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    ),
                    color = Color(0xFF38BDF8),
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
                IconButton(
                    onClick = {
                        clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(cliCommand))
                        Toast.makeText(context, "Copied command to clipboard!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(imageVector = Icons.Default.ContentCopy, contentDescription = "Copy Command", tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

/**
 * Sticky Detail & Inspection Station for Desktop / Tablet Two-Pane Layout.
 */
@Composable
fun ProxyDetailStation(
    proxy: ProxyEntity,
    viewModel: ProxyViewModel
) {
    val context = LocalContext.current
    var isSimulatingConnect by remember { mutableStateOf(false) }
    var connectionLogs by remember { mutableStateOf<List<String>>(emptyList()) }

    Card(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(18.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header: Flag + Connection Info
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = getFlagEmoji(proxy.countryCode), fontSize = 28.sp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = proxy.connectionString,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 19.sp
                        )
                        Text(
                            text = "${proxy.country} • ${proxy.protocol}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                QualityScoreBadge(score = proxy.qualityScore)
            }

            // Quick Badges
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProtocolBadge(protocol = proxy.protocol)
                AnonymityBadge(anonymity = proxy.anonymity)
                LatencyBadge(latencyMs = proxy.latency)
                SuccessRateBadge(successRate = proxy.successRate)
            }

            HorizontalDivider()

            // Dedicated Device Network Settings Card (HTTP, SOCKS4, SOCKS5)
            DeviceNetworkApplyCard(proxy = proxy, viewModel = viewModel)

            // Simulation Tunnel Station
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSimulatingConnect) Color(0xFF2ECC71).copy(alpha = 0.1f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.VpnKey,
                                contentDescription = null,
                                tint = if (isSimulatingConnect) Color(0xFF2ECC71) else MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isSimulatingConnect) "Tunnel Active" else "Simulate Forwarding Gateway",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        IconButton(
                            onClick = {
                                isSimulatingConnect = !isSimulatingConnect
                                if (isSimulatingConnect) {
                                    connectionLogs = listOf(
                                        "Allocating local port forwarding listener...",
                                        "Mapping ${proxy.protocol} proxy tunnel -> ${proxy.ip}:${proxy.port}",
                                        "Anonymity: ${proxy.anonymity} - Rating: ${proxy.qualityScore}/100",
                                        "Handshake verified! Forwarding socket opened at 127.0.0.1:8080"
                                    )
                                } else {
                                    connectionLogs = emptyList()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.PowerSettingsNew,
                                contentDescription = null,
                                tint = if (isSimulatingConnect) Color(0xFF2ECC71) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (isSimulatingConnect) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(90.dp)
                                .background(Color.Black, shape = RoundedCornerShape(6.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items(connectionLogs) { log ->
                                Text(
                                    text = "> $log",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp
                                    ),
                                    color = Color(0xFF2ECC71)
                                )
                            }
                        }
                    }
                }
            }

            // Quick Actions List
            Button(
                onClick = { viewModel.togglePinProxy(proxy) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (proxy.isPinned) Color(0xFFFEF3C7) else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (proxy.isPinned) Color(0xFFB45309) else MaterialTheme.colorScheme.onPrimaryContainer
                ),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (proxy.isPinned) Color(0xFFF59E0B) else Color.Transparent
                )
            ) {
                Icon(
                    imageVector = if (proxy.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = if (proxy.isPinned) Color(0xFFB45309) else MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (proxy.isPinned) "Pinned in Whitelist (Protected)" else "Pin to Whitelist (Protect)",
                    fontWeight = FontWeight.Bold
                )
            }

            Button(
                onClick = { viewModel.copyProxyToClipboard(context, proxy) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Copy Connection String")
            }

            OutlinedButton(
                onClick = { viewModel.testInBrowser(context) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(imageVector = Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Verify IP in Browser")
            }

            OutlinedButton(
                onClick = {
                    viewModel.deleteProxy(proxy)
                    Toast.makeText(context, "Proxy Deleted!", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFEF4444))
            ) {
                Icon(imageVector = Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Remove Proxy")
            }
        }
    }
}

/**
 * Add manual proxy details dialog
 */
@Composable
fun AddManualProxyDialog(
    onDismiss: () -> Unit,
    onAdd: (ip: String, port: Int, protocol: String) -> Unit
) {
    var ip by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("") }
    var protocol by remember { mutableStateOf("HTTP") }
    var protocolMenuExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Add Custom Proxy", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = ip,
                    onValueChange = { ip = it },
                    label = { Text("IP Address") },
                    placeholder = { Text("e.g. 192.168.1.1") },
                    shape = RoundedCornerShape(8.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_ip_field")
                )

                OutlinedTextField(
                    value = port,
                    onValueChange = { port = it },
                    label = { Text("Port Number") },
                    placeholder = { Text("e.g. 8080") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(8.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_port_field")
                )

                Column {
                    Text(text = "Protocol", style = MaterialTheme.typography.labelSmall)
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(8.dp))
                            .clickable { protocolMenuExpanded = true }
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = protocol)
                            Icon(imageVector = Icons.Default.ExpandMore, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = protocolMenuExpanded,
                            onDismissRequest = { protocolMenuExpanded = false }
                        ) {
                            listOf("HTTP", "SOCKS4", "SOCKS5").forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item) },
                                    onClick = {
                                        protocol = item
                                        protocolMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedPort = port.toIntOrNull()
                    if (ip.isNotBlank() && parsedPort != null && parsedPort in 1..65535) {
                        onAdd(ip, parsedPort, protocol)
                    }
                },
                enabled = ip.isNotBlank() && port.isNotBlank()
            ) {
                Text(text = "Add Proxy")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(text = "Cancel")
            }
        }
    )
}

/**
 * Custom Interactive Action Sheet Dialog for selected proxy (Used on Mobile)
 */
@Composable
fun ProxyOptionsDialog(
    proxy: ProxyEntity,
    viewModel: ProxyViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var isSimulatingConnect by remember { mutableStateOf(false) }
    var connectionLogs by remember { mutableStateOf<List<String>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = getFlagEmoji(proxy.countryCode), fontSize = 24.sp)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = proxy.connectionString,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 18.sp
                    )
                    Text(
                        text = "${proxy.protocol} proxy • Quality ${proxy.qualityScore}/100 • ${proxy.anonymity}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                HorizontalDivider()

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSimulatingConnect) Color(0xFF2ECC71).copy(alpha = 0.1f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.VpnKey,
                                    contentDescription = null,
                                    tint = if (isSimulatingConnect) Color(0xFF2ECC71) else MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isSimulatingConnect) "Tunnel Activated!" else "Simulate Local Gateway",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }

                            IconButton(
                                onClick = {
                                    isSimulatingConnect = !isSimulatingConnect
                                    if (isSimulatingConnect) {
                                        connectionLogs = listOf(
                                            "Initializing local proxy server...",
                                            "Mapping protocol ${proxy.protocol} tunnel -> ${proxy.ip}:${proxy.port}",
                                            "Anonymity: ${proxy.anonymity}",
                                            "Connection verified! Tunnel active at 127.0.0.1:8080"
                                        )
                                    } else {
                                        connectionLogs = emptyList()
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PowerSettingsNew,
                                    contentDescription = "Power",
                                    tint = if (isSimulatingConnect) Color(0xFF2ECC71) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (isSimulatingConnect) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(90.dp)
                                    .background(Color.Black, shape = RoundedCornerShape(4.dp))
                                    .padding(6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                items(connectionLogs) { log ->
                                    Text(
                                        text = "> $log",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 9.sp
                                        ),
                                        color = Color(0xFF2ECC71)
                                    )
                                }
                            }
                        }
                    }
                }

                // Dedicated Device Network Settings Card (HTTP, SOCKS4, SOCKS5)
                DeviceNetworkApplyCard(proxy = proxy, viewModel = viewModel)

                // Whitelist Pin Action
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { viewModel.togglePinProxy(proxy) }
                        .background(if (proxy.isPinned) Color(0xFFFEF3C7).copy(alpha = 0.5f) else Color.Transparent)
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (proxy.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = null,
                        tint = if (proxy.isPinned) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            text = if (proxy.isPinned) "Pinned in Whitelist" else "Pin to Whitelist",
                            fontWeight = FontWeight.Bold,
                            color = if (proxy.isPinned) Color(0xFFB45309) else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (proxy.isPinned) "Protected from rotation removal & auto-pruning" else "Immune to pruning and rotation cycle removal",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Copy details Action
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.copyProxyToClipboard(context, proxy) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(text = "Copy Connection String", fontWeight = FontWeight.Bold)
                        Text(text = "Copies IP:Port to clipboard", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // Verify with whatismyip Action
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.testInBrowser(context) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(text = "Verify System IP", fontWeight = FontWeight.Bold)
                        Text(text = "Opens whatismyipaddress.com in browser", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // Delete Action
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            viewModel.deleteProxy(proxy)
                            onDismiss()
                            Toast.makeText(context, "Proxy Deleted!", Toast.LENGTH_SHORT).show()
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.Delete, contentDescription = null, tint = Color(0xFFE74C3C))
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(text = "Remove Proxy", fontWeight = FontWeight.Bold, color = Color(0xFFE74C3C))
                        Text(text = "Permanently deletes this proxy from local DB", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(text = "Done")
            }
        }
    )
}
