package com.example.ui.viewmodel

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.core.app.NotificationCompat
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.api.ProxyScraper
import com.example.data.local.AppDatabase
import com.example.data.model.ProxyEntity
import com.example.data.model.RotationStrategy
import com.example.data.repository.ProxyRepository
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI

class ProxyViewModel(
    application: Application,
    private val repository: ProxyRepository
) : AndroidViewModel(application) {

    private val TAG = "ProxyViewModel"

    // Raw proxies from DB
    val allProxies: StateFlow<List<ProxyEntity>> = repository.allProxies.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val workingProxies: StateFlow<List<ProxyEntity>> = repository.workingProxies.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val pinnedProxies: StateFlow<List<ProxyEntity>> = repository.pinnedProxies.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val pinnedCount: StateFlow<Int> = repository.pinnedCount.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    // Scraping states
    private val _isScraping = MutableStateFlow(false)
    val isScraping = _isScraping.asStateFlow()

    private val _scrapeProgress = MutableStateFlow("")
    val scrapeProgress = _scrapeProgress.asStateFlow()

    private val _selectedSources = MutableStateFlow(ProxyScraper.defaultSources)
    val selectedSources = _selectedSources.asStateFlow()

    // Checking states
    private val _isChecking = MutableStateFlow(false)
    val isChecking = _isChecking.asStateFlow()

    private val _checkedCount = MutableStateFlow(0)
    val checkedCount = _checkedCount.asStateFlow()

    private val _workingCount = MutableStateFlow(0)
    val workingCount = _workingCount.asStateFlow()

    private val _failedCount = MutableStateFlow(0)
    val failedCount = _failedCount.asStateFlow()

    private val _lastTestedProxy = MutableStateFlow<ProxyEntity?>(null)
    val lastTestedProxy = _lastTestedProxy.asStateFlow()

    // Customizable Proxy Rotation Strategy
    val rotationStrategy = MutableStateFlow(RotationStrategy.QUALITY_BASED)
    private val rotatorSequentialIndex = AtomicInteger(0)

    fun setRotationStrategy(strategy: RotationStrategy) {
        rotationStrategy.value = strategy
    }

    // Configurable check target parameters
    val targetUrl = MutableStateFlow("https://www.google.com")
    val timeoutMs = MutableStateFlow(5000L)
    val threadCount = MutableStateFlow(10) // default 10 threads
    val resolveGeoIP = MutableStateFlow(true) // resolve location using Geo-IP API

    // Rotator / Simulated Gateway engine states
    private val _isRotatorRunning = MutableStateFlow(false)
    val isRotatorRunning = _isRotatorRunning.asStateFlow()

    private val _rotatedProxyLogs = MutableStateFlow<List<RotatorLog>>(emptyList())
    val rotatedProxyLogs = _rotatedProxyLogs.asStateFlow()

    private val _activeRotatedProxy = MutableStateFlow<ProxyEntity?>(null)
    val activeRotatedProxy = _activeRotatedProxy.asStateFlow()

    val rotationIntervalSeconds = MutableStateFlow(10) // 10s default

    private var rotatorJob: Job? = null
    private var checkerJob: Job? = null

    // Traffic Generator states
    val isTrafficRunning = MutableStateFlow(false)
    val trafficLogs = MutableStateFlow<List<String>>(emptyList())
    val trafficTargetUrl = MutableStateFlow("https://whatismyipaddress.com/")
    val trafficTimeoutSeconds = MutableStateFlow(5)
    val trafficSuccessRateThreshold = MutableStateFlow(50) // User defined threshold %
    private var trafficJob: Job? = null

    // UI Filtering parameters
    val searchQuery = MutableStateFlow("")
    val filterProtocol = MutableStateFlow("All") // All, HTTP, SOCKS4, SOCKS5
    val filterCountry = MutableStateFlow("All") // All, or Country name
    val filterCity = MutableStateFlow("") // Filter by city/location substring
    val filterAnonymity = MutableStateFlow("All") // All, Elite, Anonymous, Transparent
    val maxLatencyFilter = MutableStateFlow(5000L) // in ms, max slider limit
    val filterOnlyPinned = MutableStateFlow(false) // Whitelist manager view only
    val dashboardLocationFilter = MutableStateFlow("All") // Location filter on real-time Dashboard

    // Auto-pruning configuration
    val autoPruneMinQuality = MutableStateFlow(30) // Minimum quality score threshold to retain unpinned proxies
    val autoPruneMaxLatency = MutableStateFlow(3000L) // Max latency in ms

    // Active applied proxy on device network settings: Pair(ProxyEntity, SelectedProtocol)
    val appliedDeviceProxy = MutableStateFlow<Pair<ProxyEntity, String>?>(null)

    private val defaultProxySelector: ProxySelector? = ProxySelector.getDefault()
    private val baseTrafficClient: okhttp3.OkHttpClient by lazy {
        okhttp3.OkHttpClient.Builder()
            .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .build()
    }

    // Combined filtered proxy lists for the UI list view
    val filteredProxies: StateFlow<List<ProxyEntity>> = combine(
        allProxies,
        searchQuery,
        filterProtocol,
        filterCountry,
        combine(filterCity, filterAnonymity, maxLatencyFilter, filterOnlyPinned) { city, anon, maxLat, onlyPinned ->
            FilterExtra(city, anon, maxLat, onlyPinned)
        }
    ) { proxies, query, proto, country, extras ->
        val cityFilter = extras.city
        val anon = extras.anon
        val maxLatency = extras.maxLatency
        val onlyPinned = extras.onlyPinned
        proxies.filter { proxy ->
            val matchesPinned = !onlyPinned || proxy.isPinned

            val matchesQuery = query.isEmpty() ||
                    proxy.ip.contains(query, ignoreCase = true) ||
                    proxy.port.toString().contains(query) ||
                    proxy.country.contains(query, ignoreCase = true)

            val matchesProtocol = proto == "All" || proxy.protocol.equals(proto, ignoreCase = true)
            val matchesCountry = country == "All" || proxy.country.equals(country, ignoreCase = true)
            val matchesCity = cityFilter.isBlank() || proxy.country.contains(cityFilter, ignoreCase = true)
            val matchesAnonymity = anon == "All" || proxy.anonymity.equals(anon, ignoreCase = true)
            val matchesLatency = maxLatency >= 5000L || proxy.latency <= 0L || proxy.latency <= maxLatency

            matchesPinned && matchesQuery && matchesProtocol && matchesCountry && matchesCity && matchesAnonymity && matchesLatency
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Real-time Dashboard filtered view by location (supports country, city, or country code)
    val dashboardFilteredProxies: StateFlow<List<ProxyEntity>> = combine(
        allProxies,
        dashboardLocationFilter
    ) { proxies, location ->
        val base = proxies.filter { it.isWorking }.ifEmpty { proxies }
        val query = location.trim()
        val filtered = if (query.isEmpty() || query.equals("All", ignoreCase = true)) {
            base
        } else {
            base.filter { proxy ->
                proxy.country.contains(query, ignoreCase = true) ||
                    proxy.countryCode.equals(query, ignoreCase = true)
            }
        }
        filtered.sortedWith(
            compareByDescending<ProxyEntity> { it.qualityScore }
                .thenBy { if (it.latency > 0) it.latency else Long.MAX_VALUE }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    /**
     * Directly applies proxy IP and port to the app's network ProxySelector while keeping
     * Firebase AI Logic, App Check, GeoIP, and scraper endpoints direct so a slow or dead
     * proxy never blocks core app services. Supports HTTP, SOCKS4, and SOCKS5.
     */
    fun applyProxyToDeviceNetwork(proxy: ProxyEntity, protocol: String, context: Context) {
        try {
            val proto = protocol.uppercase()
            val proxyType = when (proto) {
                "SOCKS4", "SOCKS5" -> Proxy.Type.SOCKS
                else -> Proxy.Type.HTTP
            }
            val appliedJavaProxy = Proxy(proxyType, InetSocketAddress(proxy.ip, proxy.port))

            clearGlobalProxyProperties()
            if (proto == "SOCKS4" || proto == "SOCKS5") {
                System.setProperty("socksProxyVersion", if (proto == "SOCKS4") "4" else "5")
            }

            ProxySelector.setDefault(object : ProxySelector() {
                override fun select(uri: URI?): List<Proxy> {
                    val host = uri?.host?.lowercase().orEmpty()
                    return if (shouldBypassAppliedProxy(host)) {
                        listOf(Proxy.NO_PROXY)
                    } else {
                        listOf(appliedJavaProxy)
                    }
                }

                override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) {
                    defaultProxySelector?.connectFailed(uri, sa, ioe)
                }
            })

            appliedDeviceProxy.value = proxy to proto
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("Proxy Settings", "${proxy.ip}:${proxy.port}")
            clipboard.setPrimaryClip(clip)
            Toast.makeText(
                context,
                "Applied $proto proxy ${proxy.ip}:${proxy.port} to session network & copied to clipboard!",
                Toast.LENGTH_LONG
            ).show()
        } catch (e: Exception) {
            Toast.makeText(context, "Error applying proxy: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Clears applied device proxy settings, restoring direct network connection.
     */
    fun clearAppliedDeviceProxy(context: Context) {
        try {
            clearGlobalProxyProperties()
            ProxySelector.setDefault(defaultProxySelector)
            appliedDeviceProxy.value = null
            Toast.makeText(context, "Device network proxy removed. Direct connection restored.", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(context, "Error clearing proxy: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun clearGlobalProxyProperties() {
        System.clearProperty("http.proxyHost")
        System.clearProperty("http.proxyPort")
        System.clearProperty("https.proxyHost")
        System.clearProperty("https.proxyPort")
        System.clearProperty("socksProxyHost")
        System.clearProperty("socksProxyPort")
        System.clearProperty("socksProxyVersion")
    }

    private fun shouldBypassAppliedProxy(host: String): Boolean {
        if (host.isEmpty() || host == "localhost" || host == "127.0.0.1" || host == "::1") {
            return true
        }
        return host == "googleapis.com" ||
            host.endsWith(".googleapis.com") ||
            host == "google.com" ||
            host.endsWith(".google.com") ||
            host.endsWith(".gstatic.com") ||
            host.endsWith(".firebaseio.com") ||
            host.endsWith(".firebaseapp.com") ||
            host.endsWith(".recaptcha.net") ||
            host == "freeipapi.com" ||
            host == "raw.githubusercontent.com" ||
            host == "api.proxyscrape.com"
    }

    override fun onCleared() {
        super.onCleared()
        clearGlobalProxyProperties()
        ProxySelector.setDefault(defaultProxySelector)
    }

    fun deleteProxy(proxy: ProxyEntity) {
        viewModelScope.launch {
            repository.deleteProxy(proxy)
        }
    }

    /**
     * Toggles the pinned/whitelist status of a proxy.
     * Pinned proxies are immune to rotation removal, automated cleanup, and database pruning.
     */
    fun togglePinProxy(proxy: ProxyEntity) {
        viewModelScope.launch {
            repository.togglePinProxy(proxy)
        }
    }

    fun setPinProxy(id: Int, isPinned: Boolean) {
        viewModelScope.launch {
            repository.setPinProxy(id, isPinned)
        }
    }

    /**
     * Automatically pins all currently discovered high-performing proxies (quality >= minQuality, e.g. 70+).
     */
    fun pinHighPerformers(minQuality: Int = 70) {
        viewModelScope.launch {
            val highPerformers = allProxies.value.filter { it.isWorking && it.qualityScore >= minQuality && !it.isPinned }
            for (p in highPerformers) {
                repository.setPinProxy(p.id, true)
            }
        }
    }

    /**
     * Executes auto-pruning session: deletes low-quality or slow proxies, but STRICTLY
     * protects any whitelisted (pinned) proxies.
     */
    fun runAutoPruneSession(minQuality: Int, maxLatency: Long, onComplete: ((Int) -> Unit)? = null) {
        viewModelScope.launch {
            val prunedCount = repository.pruneBelowQuality(minQuality, maxLatency)
            onComplete?.invoke(prunedCount)
        }
    }

    // Extracted unique countries list for the filtering dropdown
    val uniqueCountries: StateFlow<List<String>> = allProxies.combine(MutableStateFlow("")) { list, _ ->
        list.map { it.country }.distinct().sorted()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun toggleSourceSelection(source: ProxyScraper.ScrapeSource) {
        val current = _selectedSources.value.toMutableList()
        if (current.contains(source)) {
            if (current.size > 1) { // keep at least one source
                current.remove(source)
            }
        } else {
            current.add(source)
        }
        _selectedSources.value = current
    }

    /**
     * Start scraper
     */
    fun startScraping() {
        if (_isScraping.value) return
        _isScraping.value = true
        _scrapeProgress.value = "Initializing scraper [Strategy: ${rotationStrategy.value.shortName}]..."

        viewModelScope.launch {
            try {
                val totalScraped = repository.scrapeProxies(_selectedSources.value, rotationStrategy.value) { name, count ->
                    _scrapeProgress.value = "Fetched $count proxies from $name [${rotationStrategy.value.shortName}]"
                }
                _scrapeProgress.value = "Finished! Added $totalScraped unique proxies."
            } catch (e: Exception) {
                _scrapeProgress.value = "Scraping failed: ${e.message}"
            } finally {
                _isScraping.value = false
            }
        }
    }

    /**
     * Start Proxy Checker
     */
    fun startChecking() {
        if (_isChecking.value) return
        _isChecking.value = true
        _checkedCount.value = 0
        _workingCount.value = 0
        _failedCount.value = 0
        _lastTestedProxy.value = null

        checkerJob = viewModelScope.launch {
            try {
                repository.checkAllStoredProxies(
                    targetUrl = targetUrl.value,
                    timeoutMs = timeoutMs.value,
                    threadCount = threadCount.value,
                    resolveGeoIP = resolveGeoIP.value,
                    strategy = rotationStrategy.value
                ) { checked, working, failed, lastProxy ->
                    _checkedCount.value = checked
                    _workingCount.value = working
                    _failedCount.value = failed
                    _lastTestedProxy.value = lastProxy
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error checking proxies: ${e.message}")
            } finally {
                _isChecking.value = false
            }
        }
    }

    /**
     * Stop currently running checker
     */
    fun stopChecking() {
        checkerJob?.cancel()
        _isChecking.value = false
    }

    /**
     * Clear all proxies from Database
     */
    fun clearAllProxies() {
        viewModelScope.launch {
            repository.deleteAll()
        }
    }

    /**
     * Clear only non-working / checked failed proxies
     */
    fun clearFailedProxies() {
        viewModelScope.launch {
            repository.deleteFailed()
        }
    }

    /**
     * Add a custom proxy manually
     */
    fun addManualProxy(ip: String, port: Int, protocol: String) {
        viewModelScope.launch {
            val entity = ProxyEntity(
                ip = ip.trim(),
                port = port,
                protocol = protocol,
                isWorking = false,
                isChecked = false
            )
            repository.insertOrReplace(entity)
        }
    }

    /**
     * Local Proxy Rotation Engine (Simulation + Client Gateway logs)
     * Demonstrates real-time rotation through the user's working proxies.
     */
    fun startRotator() {
        if (_isRotatorRunning.value) return
        _isRotatorRunning.value = true

        rotatorJob = viewModelScope.launch(Dispatchers.Default) {
            addRotatorLog("Starting rotation gateway [Strategy: ${rotationStrategy.value.title}]...", "SYSTEM")
            while (_isRotatorRunning.value) {
                val workers = workingProxies.value
                
                if (workers.isEmpty()) {
                    addRotatorLog("No working proxies available. Scrape or test proxies first!", "ERROR")
                    delay(5000)
                    continue
                }

                // Pick next working proxy based on customizable rotation strategy
                val proxy = when (rotationStrategy.value) {
                    RotationStrategy.RANDOM -> workers.random()
                    RotationStrategy.SEQUENTIAL -> {
                        val idx = Math.abs(rotatorSequentialIndex.getAndIncrement()) % workers.size
                        workers[idx]
                    }
                    RotationStrategy.QUALITY_BASED -> {
                        // Prioritize highest quality score and lowest latency
                        val sorted = workers.sortedWith(
                            compareByDescending<ProxyEntity> { it.qualityScore }
                                .thenBy { if (it.latency > 0) it.latency else Long.MAX_VALUE }
                        )
                        val topTier = sorted.take(3.coerceAtMost(sorted.size))
                        topTier.random()
                    }
                }

                _activeRotatedProxy.value = proxy
                addRotatorLog(
                    "[${rotationStrategy.value.shortName}] Rotated IP active: ${proxy.ip}:${proxy.port} (${proxy.protocol}) - Latency: ${proxy.latency}ms - Quality: ${proxy.qualityScore}/100 - Anonymity: ${proxy.anonymity}",
                    "ROTATION"
                )

                // Simulate client traffic hitting this gateway IP
                val endpoints = listOf("/api/v1/data", "/v2/auth/login", "/v1/search?q=nodes", "/index.html", "/assets/hero.jpg")
                val randomEndpoint = endpoints.random()
                addRotatorLog("Traffic forward: Client requested $randomEndpoint -> Routed via ${proxy.ip}:${proxy.port}", "FORWARD")

                delay(rotationIntervalSeconds.value * 1000L)
            }
        }
    }

    fun stopRotator() {
        rotatorJob?.cancel()
        _isRotatorRunning.value = false
        _activeRotatedProxy.value = null
        addRotatorLog("Rotation gateway stopped.", "SYSTEM")
    }

    private fun addRotatorLog(message: String, type: String) {
        val currentLogs = _rotatedProxyLogs.value.toMutableList()
        currentLogs.add(0, RotatorLog(message, type, System.currentTimeMillis()))
        if (currentLogs.size > 50) currentLogs.removeAt(currentLogs.size - 1)
        _rotatedProxyLogs.value = currentLogs
    }

    fun clearRotatorLogs() {
        _rotatedProxyLogs.value = emptyList()
    }

    /**
     * Copy proxy details to Clipboard
     */
    fun copyProxyToClipboard(context: Context, proxy: ProxyEntity) {
        val connectionString = proxy.connectionString
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Proxy Address", connectionString)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "Copied $connectionString to Clipboard", Toast.LENGTH_SHORT).show()
    }

    /**
     * Open device proxy/Wi-Fi settings to let user manually configure
     */
    fun openDeviceProxySettings(context: Context) {
        try {
            val intent = Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            context.startActivity(intent)
            Toast.makeText(context, "Opening Wi-Fi settings (Configure Proxy in networks details)", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(context, "Could not open settings automatically. Please open Settings manually.", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Start the traffic generator sequence
     */
    fun startTrafficGenerator() {
        if (isTrafficRunning.value) return
        isTrafficRunning.value = true
        trafficLogs.value = emptyList()

        trafficJob = viewModelScope.launch(Dispatchers.IO) {
            val rawWorkers = workingProxies.value
            if (rawWorkers.isEmpty()) {
                addTrafficLog("No working proxies available.")
                isTrafficRunning.value = false
                return@launch
            }

            // Order proxies based on active rotation strategy
            val workers = when (rotationStrategy.value) {
                RotationStrategy.RANDOM -> rawWorkers.shuffled()
                RotationStrategy.SEQUENTIAL -> rawWorkers.sortedBy { it.id }
                RotationStrategy.QUALITY_BASED -> rawWorkers.sortedWith(
                    compareByDescending<ProxyEntity> { it.qualityScore }
                        .thenBy { if (it.latency > 0) it.latency else Long.MAX_VALUE }
                )
            }

            val target = trafficTargetUrl.value
            val delaySeconds = trafficTimeoutSeconds.value

            var successCount = 0
            var failCount = 0
            var notificationSent = false

            addTrafficLog("Starting sequence [Strategy: ${rotationStrategy.value.shortName}]: ${workers.size} proxies, ${delaySeconds}s interval.")

            for (proxy in workers) {
                if (!isTrafficRunning.value) break
                addTrafficLog("Connecting via ${proxy.protocol}://${proxy.ip}:${proxy.port}")

                try {
                    val proxyAddress = java.net.InetSocketAddress(proxy.ip, proxy.port)
                    val proxyType = when (proxy.protocol.uppercase()) {
                        "HTTP" -> java.net.Proxy.Type.HTTP
                        "SOCKS4", "SOCKS5" -> java.net.Proxy.Type.SOCKS
                        else -> java.net.Proxy.Type.HTTP
                    }
                    val javaProxy = java.net.Proxy(proxyType, proxyAddress)

                    val client = baseTrafficClient.newBuilder()
                        .proxy(javaProxy)
                        .build()

                    val request = okhttp3.Request.Builder()
                        .url(target)
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                        .build()

                    val response = client.newCall(request).execute()
                    val code = response.code
                    response.close()
                    addTrafficLog("SUCCESS: HTTP $code from ${proxy.ip}")
                    successCount++
                } catch (e: Exception) {
                    addTrafficLog("FAILED: ${proxy.ip} - ${e.localizedMessage}")
                    failCount++
                }

                val totalAttempted = successCount + failCount
                val successRate = (successCount.toFloat() / totalAttempted * 100).toInt()
                
                // Check threshold after at least 5 attempts
                if (totalAttempted >= 5 && successRate < trafficSuccessRateThreshold.value && !notificationSent) {
                    addTrafficLog("ALERT: Success rate dropped to $successRate% (Threshold: ${trafficSuccessRateThreshold.value}%)")
                    sendNotification("Proxy Group Alert", "Traffic Gen success rate dropped to $successRate%")
                    notificationSent = true
                }

                if (isTrafficRunning.value) {
                    addTrafficLog("Waiting ${delaySeconds}s before next proxy...")
                    kotlinx.coroutines.delay(delaySeconds * 1000L)
                }
            }

            addTrafficLog("Sequence completed. All proxies used.")
            isTrafficRunning.value = false
        }
    }

    /**
     * Stop the traffic generator
     */
    fun stopTrafficGenerator() {
        isTrafficRunning.value = false
        trafficJob?.cancel()
        addTrafficLog("Traffic generator stopped.")
    }

    private fun addTrafficLog(msg: String) {
        val currentLogs = trafficLogs.value.toMutableList()
        val timestamp = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
        currentLogs.add(0, "[$timestamp] $msg")
        if (currentLogs.size > 100) currentLogs.removeAt(currentLogs.size - 1)
        trafficLogs.value = currentLogs
    }

    private fun sendNotification(title: String, message: String) {
        val context = getApplication<Application>()
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "proxy_alert_channel"
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Proxy Alerts", NotificationManager.IMPORTANCE_HIGH)
            notificationManager.createNotificationChannel(channel)
        }
        
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
            
        notificationManager.notify(1, notification)
    }

    /**
     * Launch browser to test proxy
     */
    fun testInBrowser(context: Context) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://whatismyipaddress.com/"))
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "Could not launch browser.", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Export proxies from the active list filter as CSV or JSON.
     */
    fun exportProxies(context: Context, format: String) {
        exportProxiesList(context, filteredProxies.value, format)
    }

    /**
     * Export a provided list of proxies (e.g., Dashboard location-filtered results) as CSV or JSON
     * and trigger the Android share sheet.
     */
    fun exportProxiesList(context: Context, list: List<ProxyEntity>, format: String) {
        if (list.isEmpty()) {
            Toast.makeText(context, "No proxies in the current list to export!", Toast.LENGTH_SHORT).show()
            return
        }

        viewModelScope.launch {
            try {
                val fileName = "proxies_export_${System.currentTimeMillis()}.${format.lowercase()}"
                val file = File(context.cacheDir, fileName)
                val fileOutputStream = FileOutputStream(file)

                withContext(Dispatchers.IO) {
                    if (format.uppercase() == "CSV") {
                        val header = "IP,Port,Protocol,Country,CountryCode,Latency,Anonymity,QualityScore,SuccessRate,TotalChecks,SuccessfulChecks,IsWorking,IsPinned,LastChecked\n"
                        fileOutputStream.write(header.toByteArray())
                        list.forEach { proxy ->
                            val line = "${proxy.ip},${proxy.port},${proxy.protocol},\"${proxy.country.replace("\"", "\"\"")}\",${proxy.countryCode},${proxy.latency},${proxy.anonymity},${proxy.qualityScore},${proxy.successRate},${proxy.totalChecks},${proxy.successfulChecks},${if (proxy.isWorking) 1 else 0},${if (proxy.isPinned) 1 else 0},${proxy.lastChecked}\n"
                            fileOutputStream.write(line.toByteArray())
                        }
                    } else { // JSON format
                        val arrayBuilder = StringBuilder("[\n")
                        list.forEachIndexed { index, proxy ->
                            val jsonString = """  {
    "ip": "${proxy.ip}",
    "port": ${proxy.port},
    "protocol": "${proxy.protocol}",
    "country": "${proxy.country.replace("\"", "\\\"")}",
    "countryCode": "${proxy.countryCode}",
    "latency": ${proxy.latency},
    "anonymity": "${proxy.anonymity}",
    "qualityScore": ${proxy.qualityScore},
    "successRate": ${proxy.successRate},
    "totalChecks": ${proxy.totalChecks},
    "successfulChecks": ${proxy.successfulChecks},
    "isWorking": ${proxy.isWorking},
    "isPinned": ${proxy.isPinned},
    "lastChecked": ${proxy.lastChecked}
  }"""
                            arrayBuilder.append(jsonString)
                            if (index < list.size - 1) arrayBuilder.append(",\n")
                        }
                        arrayBuilder.append("\n]")
                        fileOutputStream.write(arrayBuilder.toString().toByteArray())
                    }
                    fileOutputStream.close()
                }

                // Use FileProvider to share
                val contentUri: Uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )

                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = if (format.uppercase() == "CSV") "text/csv" else "application/json"
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    putExtra(Intent.EXTRA_SUBJECT, "Exported Proxies List")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }

                val chooser = Intent.createChooser(shareIntent, "Export Proxies via")
                chooser.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                context.startActivity(chooser)

            } catch (e: Exception) {
                Log.e(TAG, "Failed to export proxies: ${e.message}", e)
                Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    data class RotatorLog(
        val message: String,
        val type: String, // SYSTEM, ROTATION, FORWARD, ERROR
        val timestamp: Long
    )
}

class ProxyViewModelFactory(
    private val application: Application,
    private val repository: ProxyRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ProxyViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ProxyViewModel(application, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

data class FilterExtra(
    val city: String,
    val anon: String,
    val maxLatency: Long,
    val onlyPinned: Boolean
)
