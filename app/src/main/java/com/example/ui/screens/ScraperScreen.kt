package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.data.api.ProxyScraper
import com.example.ui.components.RotationStrategySelector
import com.example.ui.viewmodel.ProxyViewModel

@Composable
fun ScraperScreen(viewModel: ProxyViewModel) {
    val context = LocalContext.current
    val isScraping by viewModel.isScraping.collectAsState()
    val progressMessage by viewModel.scrapeProgress.collectAsState()
    val selectedSources by viewModel.selectedSources.collectAsState()
    val rotationStrategy by viewModel.rotationStrategy.collectAsState()

    var customScrapeUrl by remember { mutableStateOf("") }
    var customSourceName by remember { mutableStateOf("") }

    val configuration = LocalConfiguration.current
    val isWideScreen = configuration.screenWidthDp >= 840

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Proxy Scraper Engine",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Harvest proxies from public pools using ${rotationStrategy.title}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (isWideScreen) {
            // DESKTOP TWO-COLUMN LAYOUT
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left Column: Sources Checklist & Strategy
                Column(
                    modifier = Modifier.weight(0.48f),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SourcesChecklistCard(
                        selectedSources = selectedSources,
                        onToggleSource = { viewModel.toggleSourceSelection(it) }
                    )

                    RotationStrategySelector(
                        selectedStrategy = rotationStrategy,
                        onStrategySelected = { viewModel.setRotationStrategy(it) }
                    )
                }

                // Right Column: Custom URL & Live Terminal & Scrape Action
                Column(
                    modifier = Modifier.weight(0.52f),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CustomUrlScraperCard(
                        customSourceName = customSourceName,
                        onSourceNameChange = { customSourceName = it },
                        customScrapeUrl = customScrapeUrl,
                        onScrapeUrlChange = { customScrapeUrl = it },
                        onAddSource = { name, url ->
                            val customSource = ProxyScraper.ScrapeSource(
                                name = if (name.isNotEmpty()) name else "Custom Source",
                                url = url,
                                protocol = "HTTP"
                            )
                            viewModel.toggleSourceSelection(customSource)
                            customScrapeUrl = ""
                            customSourceName = ""
                            Toast.makeText(context, "Custom source added to checklist!", Toast.LENGTH_SHORT).show()
                        }
                    )

                    ScraperLiveTerminal(
                        isScraping = isScraping,
                        progressMessage = progressMessage,
                        strategyName = rotationStrategy.shortName
                    )

                    // Execute Scrape Button
                    Button(
                        onClick = { viewModel.startScraping() },
                        enabled = !isScraping,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("execute_scrape_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isScraping) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(text = "Extracting Proxies...")
                        } else {
                            Icon(imageVector = Icons.Default.Cached, contentDescription = "Scrape")
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(text = "Execute Scrape (${rotationStrategy.shortName})", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }
            }
        } else {
            // MOBILE COMPACT STACKED LAYOUT
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Strategy Selector
                RotationStrategySelector(
                    selectedStrategy = rotationStrategy,
                    onStrategySelected = { viewModel.setRotationStrategy(it) }
                )

                // Seed sources
                SourcesChecklistCard(
                    selectedSources = selectedSources,
                    onToggleSource = { viewModel.toggleSourceSelection(it) }
                )

                // Custom URL
                CustomUrlScraperCard(
                    customSourceName = customSourceName,
                    onSourceNameChange = { customSourceName = it },
                    customScrapeUrl = customScrapeUrl,
                    onScrapeUrlChange = { customScrapeUrl = it },
                    onAddSource = { name, url ->
                        val customSource = ProxyScraper.ScrapeSource(
                            name = if (name.isNotEmpty()) name else "Custom Source",
                            url = url,
                            protocol = "HTTP"
                        )
                        viewModel.toggleSourceSelection(customSource)
                        customScrapeUrl = ""
                        customSourceName = ""
                        Toast.makeText(context, "Custom source added to checklist!", Toast.LENGTH_SHORT).show()
                    }
                )

                // Live Terminal
                ScraperLiveTerminal(
                    isScraping = isScraping,
                    progressMessage = progressMessage,
                    strategyName = rotationStrategy.shortName
                )

                // Trigger Button
                Button(
                    onClick = { viewModel.startScraping() },
                    enabled = !isScraping,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("execute_scrape_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (isScraping) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(text = "Extracting Proxies...")
                    } else {
                        Icon(imageVector = Icons.Default.Cached, contentDescription = "Scrape")
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(text = "Execute Scrape (${rotationStrategy.shortName})", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun SourcesChecklistCard(
    selectedSources: List<ProxyScraper.ScrapeSource>,
    onToggleSource: (ProxyScraper.ScrapeSource) -> Unit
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CloudDownload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Seed Proxy Sources",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            Text(
                text = "Select endpoints to scrape. These are fast, updated hourly, and free-use.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(4.dp))

            ProxyScraper.defaultSources.forEach { source ->
                val isChecked = selectedSources.contains(source)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleSource(source) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { onToggleSource(source) },
                            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = source.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "Protocol: ${source.protocol}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (isChecked) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CustomUrlScraperCard(
    customSourceName: String,
    onSourceNameChange: (String) -> Unit,
    customScrapeUrl: String,
    onScrapeUrlChange: (String) -> Unit,
    onAddSource: (name: String, url: String) -> Unit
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Add Custom Scraping URL",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            Text(
                text = "Input any public raw text URL containing 'IP:Port' proxies. The engine automatically extracts matching IPv4 addresses.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = customSourceName,
                onValueChange = onSourceNameChange,
                label = { Text("Source Label") },
                placeholder = { Text("e.g. My Premium List") },
                shape = RoundedCornerShape(8.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = customScrapeUrl,
                onValueChange = onScrapeUrlChange,
                label = { Text("Raw Text URL") },
                placeholder = { Text("e.g. https://website.com/proxies.txt") },
                shape = RoundedCornerShape(8.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val trimmedUrl = customScrapeUrl.trim()
                    val trimmedLabel = customSourceName.trim()
                    if (trimmedUrl.startsWith("http://") || trimmedUrl.startsWith("https://")) {
                        onAddSource(trimmedLabel, trimmedUrl)
                    }
                },
                enabled = customScrapeUrl.isNotBlank(),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.align(Alignment.End)
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "Add Source")
            }
        }
    }
}

@Composable
fun ScraperLiveTerminal(
    isScraping: Boolean,
    progressMessage: String,
    strategyName: String
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Black),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Scraper Live Terminal [$strategyName]",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF2ECC71)
                )
                if (isScraping) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFF2ECC71)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
                    .background(Color.Black)
            ) {
                Text(
                    text = if (progressMessage.isEmpty()) {
                        "> Scraper engine ready.\n> Waiting for user action..."
                    } else {
                        "> $progressMessage\n> Task executing..."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = Color(0xFF2ECC71),
                    modifier = Modifier.padding(4.dp)
                )
            }
        }
    }
}
