package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.viewmodel.ProxyViewModel

@Composable
fun MainAppScreen(viewModel: ProxyViewModel) {
    var selectedTab by remember { mutableIntStateOf(0) }

    // Intercept back button to return to Dashboard tab
    if (selectedTab != 0) {
        BackHandler {
            selectedTab = 0
        }
    }

    // Screen responsiveness determination
    val configuration = LocalConfiguration.current
    val isExpanded = configuration.screenWidthDp >= 600

    val navigationItems = listOf(
        NavigationItem("Dashboard", Icons.Default.BarChart),
        NavigationItem("Proxies", Icons.Default.ListAlt),
        NavigationItem("Scraper", Icons.Default.CloudDownload),
        NavigationItem("Gateway", Icons.Default.Router),
        NavigationItem("AI Chat", Icons.Default.AutoAwesome)
    )

    if (isExpanded) {
        // Tablet / Desktop Multi-pane Side Navigation Rail Layout
        Row(modifier = Modifier.fillMaxSize()) {
            NavigationRail(
                modifier = Modifier.fillMaxHeight(),
                header = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 16.dp, bottom = 12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(
                                    MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = "Logo",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "PROXY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                fontSize = 9.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            ) {
                navigationItems.forEachIndexed { index, item ->
                    NavigationRailItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(imageVector = item.icon, contentDescription = item.label) },
                        label = { Text(item.label) },
                        modifier = Modifier.testTag("nav_rail_${item.label.lowercase().replace(" ", "_")}")
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                MainContent(selectedTab = selectedTab, viewModel = viewModel)
            }
        }
    } else {
        // Mobile Bottom Navigation Bar Layout
        Scaffold(
            bottomBar = {
                NavigationBar {
                    navigationItems.forEachIndexed { index, item ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            icon = { Icon(imageVector = item.icon, contentDescription = item.label) },
                            label = { Text(item.label) },
                            modifier = Modifier.testTag("nav_bar_${item.label.lowercase().replace(" ", "_")}")
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                MainContent(selectedTab = selectedTab, viewModel = viewModel)
            }
        }
    }
}

@Composable
fun MainContent(selectedTab: Int, viewModel: ProxyViewModel) {
    when (selectedTab) {
        0 -> DashboardScreen(viewModel = viewModel)
        1 -> ProxyListScreen(viewModel = viewModel)
        2 -> ScraperScreen(viewModel = viewModel)
        3 -> SettingsScreen(viewModel = viewModel)
        4 -> GeminiChatScreen(proxyViewModel = viewModel)
    }
}

data class NavigationItem(val label: String, val icon: ImageVector)
