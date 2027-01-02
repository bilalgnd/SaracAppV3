package com.bilalgnd.saracapptv

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.URL
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : Activity() {

    private var webViewContainer: FrameLayout? = null
    private var webView: WebView? = null
    private var statusBadge: LinearLayout? = null
    private var statusDot: View? = null
    private var statusText: TextView? = null
    private var errorOverlay: LinearLayout? = null
    private var txtErrorDetail: TextView? = null
    private var btnRetryWebView: Button? = null
    private var btnOpenExternalBrowser: Button? = null
    private var btnErrorOpenSettings: Button? = null

    private var pairingOverlay: LinearLayout? = null
    private var edtKasaIp: EditText? = null
    private var btnConnectCloud: Button? = null
    private var btnConnectLocal: Button? = null
    private var btnScanLocal: Button? = null
    private var btnStartQrPair: Button? = null
    private var btnCheckUpdate: Button? = null
    private var btnSkipPairing: Button? = null
    private var qrFrame: FrameLayout? = null
    private var qrImageView: ImageView? = null
    private var txtPairCode: TextView? = null

    private lateinit var prefs: SharedPreferences
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor: ExecutorService = Executors.newCachedThreadPool()
    private val healthScheduler: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor()
    private var healthFuture: ScheduledFuture<*>? = null
    private var pairPollingFuture: Future<*>? = null
    private val isPairPolling = AtomicBoolean(false)
    private val isDiscovering = AtomicBoolean(false)
    private var hideBadgeRunnable: Runnable? = null

    private val cloudPrimaryUrl = "https://sarac.bilalgnd.shop/tv-sarac"
    private val cloudFallbackUrl = "https://sarac.bilalgnd.shop/tv"
    private val cloudHealthUrl = "https://sarac.bilalgnd.shop/api/orders"

    private var isUsingLocalFailover = false
    private var triedCloudFallback = false
    private var lastLoadHadError = false
    private var hasLoadedPageSuccessfully = false
    private var consecutiveCloudFailures = 0
    private var consecutiveCloudSuccesses = 0
    private var wasOffline = false
    private var isFatalFallbackActive = false
    private var lastBackPressTime: Long = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            try {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } catch (_: Throwable) {}

            setContentView(R.layout.activity_main)

            try {
                window.decorView?.post { hideSystemUI() }
            } catch (_: Throwable) {}

            prefs = getSharedPreferences("sarac_tv_prefs", Context.MODE_PRIVATE)
            bindViews()
            bindActions()

            initWebViewSafely()
            loadBestUrl()
            startHealthMonitor()
            TvUpdater.checkOnLaunch(this)
        } catch (t: Throwable) {
            showFatalFallbackScreen(t)
        }
    }

    override fun onResume() {
        super.onResume()
        if (!isFatalFallbackActive) {
            try {
                window.decorView?.post { hideSystemUI() }
            } catch (_: Throwable) {}
            TvUpdater.checkIfDue(this)
        }
    }

    private fun bindViews() {
        webViewContainer = findViewById(R.id.webViewContainer)
        statusBadge = findViewById(R.id.statusBadge)
        statusDot = findViewById(R.id.statusDot)
        statusText = findViewById(R.id.statusText)
        errorOverlay = findViewById(R.id.errorOverlay)
        txtErrorDetail = findViewById(R.id.txtErrorDetail)
        btnRetryWebView = findViewById(R.id.btnRetryWebView)
        btnOpenExternalBrowser = findViewById(R.id.btnOpenExternalBrowser)
        btnErrorOpenSettings = findViewById(R.id.btnErrorOpenSettings)

        pairingOverlay = findViewById(R.id.pairingOverlay)
        edtKasaIp = findViewById(R.id.edtKasaIp)
        btnConnectCloud = findViewById(R.id.btnConnectCloud)
        btnConnectLocal = findViewById(R.id.btnConnectLocal)
        btnScanLocal = findViewById(R.id.btnScanLocal)
        btnStartQrPair = findViewById(R.id.btnStartQrPair)
        btnCheckUpdate = findViewById(R.id.btnCheckUpdate)
        btnSkipPairing = findViewById(R.id.btnSkipPairing)
        qrFrame = findViewById(R.id.qrFrame)
        qrImageView = findViewById(R.id.qrImageView)
        txtPairCode = findViewById(R.id.txtPairCode)

        val savedIp = prefs.getString("kasa_local_ip", "") ?: ""
        if (savedIp.isNotEmpty()) {
            edtKasaIp?.setText(savedIp)
        }
    }

    private fun bindActions() {
        btnRetryWebView?.setOnClickListener {
            errorOverlay?.visibility = View.GONE
            initWebViewSafely()
            loadBestUrl()
        }
        btnOpenExternalBrowser?.setOnClickListener {
            openExternalBrowser()
        }
        btnErrorOpenSettings?.setOnClickListener {
            openSettingsOverlay()
        }

        btnConnectCloud?.setOnClickListener {
            closeSettingsOverlay()
            isUsingLocalFailover = false
            triedCloudFallback = false
            loadWebUrl(cloudPrimaryUrl)
            updateStatusBadge("Bulut (sarac.bilalgnd.shop)", "#4CAF50")
        }

        btnConnectLocal?.setOnClickListener {
            val enteredIp = edtKasaIp?.text?.toString()?.trim().orEmpty()
            if (enteredIp.isEmpty()) {
                Toast.makeText(this, "Lütfen Kasa IP adresini girin veya Tarama yapın", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            prefs.edit().putString("kasa_local_ip", enteredIp).apply()
            closeSettingsOverlay()
            isUsingLocalFailover = true
            loadWebUrl("http://$enteredIp:3005/tv-sarac")
            updateStatusBadge("Yerel Wi-Fi ($enteredIp)", "#FFB300")
        }

        btnScanLocal?.setOnClickListener {
            txtPairCode?.text = "Ağda Kasa (port 3005) taranıyor..."
            qrFrame?.visibility = View.GONE
            ioExecutor.execute {
                val found = scanLocalSubnetForKasa()
                mainHandler.post {
                    if (isFinishing || isDestroyed) return@post
                    if (found != null) {
                        prefs.edit().putString("kasa_local_ip", found).apply()
                        edtKasaIp?.setText(found)
                        txtPairCode?.text = "Kasa bulundu: $found"
                        Toast.makeText(this, "Kasa bulundu: $found", Toast.LENGTH_SHORT).show()
                    } else {
                        txtPairCode?.text = "Ağda port 3005 açık Kasa bulunamadı."
                    }
                }
            }
        }

        btnStartQrPair?.setOnClickListener {
            startLocalQrPairingFlow()
        }

        btnCheckUpdate?.setOnClickListener {
            TvUpdater.check(this, manual = true)
        }

        btnSkipPairing?.setOnClickListener {
            closeSettingsOverlay()
        }
    }

    private fun hideSystemUI() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.insetsController?.let { controller ->
                    controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                    controller.systemBarsBehavior =
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                }
            } else {
                @Suppress("DEPRECATION")
                window.decorView?.systemUiVisibility = (
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        or View.SYSTEM_UI_FLAG_FULLSCREEN
                    )
            }
        } catch (_: Throwable) {
            // Safe no-op on non-standard TV ROMs
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun initWebViewSafely(): Boolean {
        if (webView != null) return true
        return try {
            val container = webViewContainer ?: throw IllegalStateException("webViewContainer yok")
            val wv = WebView(this)
            wv.setBackgroundColor(Color.parseColor("#080A0F"))

            val s = wv.settings
            try { s.javaScriptEnabled = true } catch (_: Throwable) {}
            try { s.domStorageEnabled = true } catch (_: Throwable) {}
            try { s.databaseEnabled = true } catch (_: Throwable) {}
            try { s.loadsImagesAutomatically = true } catch (_: Throwable) {}
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1) {
                    s.mediaPlaybackRequiresUserGesture = false
                }
            } catch (_: Throwable) {}
            try { s.cacheMode = WebSettings.LOAD_DEFAULT } catch (_: Throwable) {}
            try { s.useWideViewPort = true } catch (_: Throwable) {}
            try { s.loadWithOverviewMode = true } catch (_: Throwable) {}
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    s.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                }
            } catch (_: Throwable) {}
            try {
                val rawUa = s.userAgentString.orEmpty()
                val chromeVer = Regex("Chrome/([0-9.]+)").find(rawUa)?.groupValues?.getOrNull(1) ?: "126.0.0.0"
                s.userAgentString = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeVer Safari/537.36"
            } catch (_: Throwable) {}
            try {
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    cm.setAcceptThirdPartyCookies(wv, true)
                }
            } catch (_: Throwable) {}

            wv.webViewClient = object : WebViewClient() {
                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    super.onReceivedError(view, request, error)
                    val isMain = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && request?.isForMainFrame == true
                    if (isMain) {
                        val failingUrl = request?.url?.toString().orEmpty()
                        handleMainFrameLoadFailure(failingUrl)
                    }
                }

                @Suppress("OVERRIDE_DEPRECATION")
                override fun onReceivedError(
                    view: WebView?,
                    errorCode: Int,
                    description: String?,
                    failingUrl: String?
                ) {
                    @Suppress("DEPRECATION")
                    super.onReceivedError(view, errorCode, description, failingUrl)
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
                        handleMainFrameLoadFailure(failingUrl.orEmpty())
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    errorResponse: WebResourceResponse?
                ) {
                    super.onReceivedHttpError(view, request, errorResponse)
                    val isMain = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && request?.isForMainFrame == true
                    val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) errorResponse?.statusCode ?: 0 else 0
                    if (isMain && code >= 400) {
                        val failingUrl = request?.url?.toString().orEmpty()
                        handleMainFrameLoadFailure(failingUrl)
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (!lastLoadHadError) {
                        hasLoadedPageSuccessfully = true
                        consecutiveCloudFailures = 0
                        wasOffline = false
                        try { view?.settings?.cacheMode = WebSettings.LOAD_DEFAULT } catch (_: Throwable) {}
                        errorOverlay?.visibility = View.GONE
                        if (!isUsingLocalFailover) {
                            updateStatusBadge("Bulut (Online)", "#4CAF50", autoHide = true)
                        } else {
                            val kasaIp = prefs.getString("kasa_local_ip", "Yerel") ?: "Yerel"
                            updateStatusBadge("Yerel Wi-Fi ($kasaIp)", "#FFB300", autoHide = true)
                        }
                    }
                }
            }

            try {
                wv.webChromeClient = object : WebChromeClient() {
                    override fun onPermissionRequest(request: PermissionRequest?) {
                        if (request == null) return
                        try {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                                val allowed = request.resources.filter {
                                    it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
                                }.toTypedArray()
                                runOnUiThread {
                                    try {
                                        if (allowed.isNotEmpty()) request.grant(allowed) else request.deny()
                                    } catch (_: Throwable) {}
                                }
                            }
                        } catch (_: Throwable) {
                            try { request.deny() } catch (_: Throwable) {}
                        }
                    }
                }
            } catch (_: Throwable) {}

            container.removeAllViews()
            container.addView(
                wv,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            webView = wv
            true
        } catch (t: Throwable) {
            showWebViewError(t)
            false
        }
    }

    private fun handleMainFrameLoadFailure(failingUrl: String) {
        lastLoadHadError = true
        if (hasLoadedPageSuccessfully) {
            wasOffline = true
            updateStatusBadge("Bağlantı koptu, bekleniyor...", "#FF9800")
            return
        }
        if (!isUsingLocalFailover) {
            if (!triedCloudFallback && failingUrl.startsWith(cloudPrimaryUrl)) {
                triedCloudFallback = true
                loadWebUrl(cloudFallbackUrl)
            } else {
                tryLocalFailoverWithCacheFallback()
            }
        } else {
            updateStatusBadge("Yerel Kasa Ulaşılamıyor", "#F44336")
            if (!isDiscovering.get()) {
                discoverKasaAndLoad()
            }
        }
    }

    private fun tryLocalFailoverWithCacheFallback() {
        val cachedLocalIp = prefs.getString("kasa_local_ip", "") ?: ""
        if (cachedLocalIp.isNotEmpty()) {
            ioExecutor.execute {
                val reachable = isPortOpen(cachedLocalIp, 3005, 800)
                mainHandler.post {
                    if (isFinishing || isDestroyed || hasLoadedPageSuccessfully) return@post
                    if (reachable) {
                        isUsingLocalFailover = true
                        updateStatusBadge("Yerel Wi-Fi ($cachedLocalIp)", "#FFB300")
                        loadWebUrl("http://$cachedLocalIp:3005/tv-sarac")
                    } else {
                        try { webView?.settings?.cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK } catch (_: Throwable) {}
                        updateStatusBadge("Çevrimdışı — önbellek yükleniyor", "#FF9800")
                        loadWebUrl(cloudPrimaryUrl)
                    }
                }
            }
        } else {
            try { webView?.settings?.cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK } catch (_: Throwable) {}
            updateStatusBadge("Çevrimdışı — önbellek yükleniyor", "#FF9800")
            discoverKasaAndLoad()
        }
    }

    private fun showWebViewError(t: Throwable) {
        val msg = buildString {
            append("Bu Android TV cihazında yerleşik WebView bileşeni başlatılamadı.\n\n")
            append("Hata: ")
            append(t.javaClass.simpleName)
            if (!t.message.isNullOrBlank()) {
                append(": ")
                append(t.message)
            }
        }
        txtErrorDetail?.text = msg
        errorOverlay?.visibility = View.VISIBLE
        statusBadge?.visibility = View.VISIBLE
        updateStatusBadge("WebView Hatası", "#F44336")
        btnOpenExternalBrowser?.requestFocus()
    }

    private fun loadWebUrl(targetUrl: String) {
        val wv = webView
        if (wv == null) {
            if (!initWebViewSafely()) return
        }
        try {
            lastLoadHadError = false
            webView?.loadUrl(targetUrl)
        } catch (t: Throwable) {
            showWebViewError(t)
        }
    }

    private fun loadBestUrl() {
        val cachedLocalIp = prefs.getString("kasa_local_ip", "") ?: ""
        if (isInternetAvailable()) {
            isUsingLocalFailover = false
            triedCloudFallback = false
            updateStatusBadge("Bulut Bağlanıyor...", "#4CAF50")
            loadWebUrl(cloudPrimaryUrl)
        } else if (cachedLocalIp.isNotEmpty()) {
            isUsingLocalFailover = true
            updateStatusBadge("Yerel Wi-Fi ($cachedLocalIp)", "#FFB300")
            loadWebUrl("http://$cachedLocalIp:3005/tv-sarac")
        } else {
            discoverKasaAndLoad()
        }
    }

    private fun tryLocalFailover() {
        val cachedLocalIp = prefs.getString("kasa_local_ip", "") ?: ""
        if (cachedLocalIp.isNotEmpty()) {
            isUsingLocalFailover = true
            updateStatusBadge("Yerel Wi-Fi ($cachedLocalIp)", "#FFB300")
            loadWebUrl("http://$cachedLocalIp:3005/tv-sarac")
        } else {
            discoverKasaAndLoad()
        }
    }

    private fun discoverKasaAndLoad() {
        if (!isDiscovering.compareAndSet(false, true)) return
        updateStatusBadge("Yerel Kasa Aranıyor...", "#FFB300")
        ioExecutor.execute {
            try {
                val foundIp = scanLocalSubnetForKasa()
                mainHandler.post {
                    if (isFinishing || isDestroyed) return@post
                    if (foundIp != null) {
                        prefs.edit().putString("kasa_local_ip", foundIp).apply()
                        edtKasaIp?.setText(foundIp)
                        isUsingLocalFailover = true
                        updateStatusBadge("Yerel Wi-Fi ($foundIp)", "#FFB300")
                        loadWebUrl("http://$foundIp:3005/tv-sarac")
                    } else {
                        updateStatusBadge("Bağlantı Yok (MENÜ ile ayarlayın)", "#F44336")
                    }
                }
            } catch (_: Throwable) {
                mainHandler.post {
                    if (!isFinishing && !isDestroyed) {
                        updateStatusBadge("Bağlantı Yok", "#F44336")
                    }
                }
            } finally {
                isDiscovering.set(false)
            }
        }
    }

    private fun scanLocalSubnetForKasa(): String? {
        val candidate = prefs.getString("kasa_local_ip", "") ?: ""
        if (candidate.isNotEmpty() && isPortOpen(candidate, 3005, 700)) {
            return candidate
        }

        val prefixes = LinkedHashSet<String>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces != null && interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        val lastDot = ip.lastIndexOf('.')
                        if (lastDot > 0) {
                            prefixes.add(ip.substring(0, lastDot + 1))
                        }
                    }
                }
            }
        } catch (_: Throwable) {}

        prefixes.add("192.168.1.")
        prefixes.add("192.168.0.")

        val probePool = Executors.newFixedThreadPool(32)
        try {
            for (prefix in prefixes) {
                val tasks = ArrayList<Callable<String?>>(254)
                for (host in 1..254) {
                    val ip = "$prefix$host"
                    tasks.add(Callable {
                        if (isPortOpen(ip, 3005, 350)) ip else null
                    })
                }
                val futures = probePool.invokeAll(tasks, 6, TimeUnit.SECONDS)
                for (f in futures) {
                    try {
                        val found = f.get()
                        if (found != null) return found
                    } catch (_: Throwable) {}
                }
            }
        } catch (_: Throwable) {
        } finally {
            probePool.shutdownNow()
        }
        return null
    }

    private fun isPortOpen(ip: String, port: Int, timeoutMs: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(ip, port), timeoutMs)
                true
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun updateStatusBadge(text: String, dotHex: String, autoHide: Boolean = false) {
        hideBadgeRunnable?.let { mainHandler.removeCallbacks(it) }
        hideBadgeRunnable = null

        statusBadge?.visibility = View.VISIBLE
        statusText?.text = text
        try {
            statusDot?.setBackgroundColor(Color.parseColor(dotHex))
        } catch (_: Throwable) {}

        if (autoHide) {
            val r = Runnable {
                if (!isFinishing && !isDestroyed && errorOverlay?.visibility != View.VISIBLE) {
                    statusBadge?.visibility = View.GONE
                }
            }
            hideBadgeRunnable = r
            mainHandler.postDelayed(r, 6000)
        }
    }

    private fun startHealthMonitor() {
        healthFuture?.cancel(true)
        healthFuture = healthScheduler.scheduleWithFixedDelay({
            try {
                if (isFinishing || isDestroyed) return@scheduleWithFixedDelay
                val cloudOnline = checkUrlReachable(cloudHealthUrl)
                val savedLocalIp = if (!cloudOnline) (prefs.getString("kasa_local_ip", "") ?: "") else ""
                val localReachable = if (!cloudOnline && savedLocalIp.isNotEmpty()) isPortOpen(savedLocalIp, 3005, 800) else false
                mainHandler.post {
                    if (isFinishing || isDestroyed) return@post
                    if (cloudOnline) {
                        consecutiveCloudFailures = 0
                        consecutiveCloudSuccesses++
                        TvUpdater.checkIfDue(this)
                        if (isUsingLocalFailover) {
                            if (consecutiveCloudSuccesses >= 2) {
                                isUsingLocalFailover = false
                                triedCloudFallback = false
                                wasOffline = false
                                updateStatusBadge("Bulut (Online)", "#4CAF50", autoHide = true)
                                loadWebUrl(cloudPrimaryUrl)
                            }
                        } else if (!hasLoadedPageSuccessfully) {
                            loadWebUrl(cloudPrimaryUrl)
                        } else if (wasOffline) {
                            wasOffline = false
                            updateStatusBadge("Bulut (Online)", "#4CAF50", autoHide = true)
                            try {
                                webView?.evaluateJavascript(
                                    "if(window.onTvNetworkRecovered)window.onTvNetworkRecovered();",
                                    null
                                )
                            } catch (_: Throwable) {}
                        }
                    } else {
                        consecutiveCloudSuccesses = 0
                        consecutiveCloudFailures++
                        wasOffline = true
                        if (!isUsingLocalFailover) {
                            updateStatusBadge("Wi-Fi/Bulut koptu (tampon aktif)", "#FF9800")
                            if (consecutiveCloudFailures >= 4 && localReachable) {
                                tryLocalFailover()
                            }
                        }
                    }
                }
            } catch (_: Throwable) {}
        }, 15, 15, TimeUnit.SECONDS)
    }

    private fun checkUrlReachable(urlStr: String): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(urlStr)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4000
                instanceFollowRedirects = true
            }
            val code = conn.responseCode
            code in 200..399
        } catch (_: Throwable) {
            false
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun isInternetAvailable(): Boolean {
        return try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val activeNetwork = cm.activeNetwork ?: return false
                val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            } else {
                @Suppress("DEPRECATION")
                cm.activeNetworkInfo?.isConnected == true
            }
        } catch (_: Throwable) {
            true
        }
    }

    private fun openSettingsOverlay() {
        pairingOverlay?.visibility = View.VISIBLE
        statusBadge?.visibility = View.VISIBLE
        val savedIp = prefs.getString("kasa_local_ip", "") ?: ""
        if (savedIp.isNotEmpty() && edtKasaIp?.text.isNullOrBlank()) {
            edtKasaIp?.setText(savedIp)
        }
        btnConnectCloud?.requestFocus()
    }

    private fun closeSettingsOverlay() {
        stopQrPolling()
        pairingOverlay?.visibility = View.GONE
    }

    private fun stopQrPolling() {
        isPairPolling.set(false)
        pairPollingFuture?.cancel(true)
        pairPollingFuture = null
    }

    private fun startLocalQrPairingFlow() {
        stopQrPolling()
        qrFrame?.visibility = View.GONE
        txtPairCode?.text = "Yerel kasa oturumu oluşturuluyor..."

        ioExecutor.execute {
            try {
                var targetIp = edtKasaIp?.text?.toString()?.trim().orEmpty()
                if (targetIp.isEmpty()) {
                    targetIp = prefs.getString("kasa_local_ip", "") ?: ""
                }
                if (targetIp.isEmpty()) {
                    targetIp = scanLocalSubnetForKasa() ?: ""
                }
                if (targetIp.isEmpty()) {
                    mainHandler.post {
                        txtPairCode?.text = "Yerel kasa IP'si bulunamadı. Lütfen IP yazın."
                    }
                    return@execute
                }

                val targetBase = "http://$targetIp:3005"
                val respBody = httpPostJson("$targetBase/api/tv/session", "{}")
                val json = JSONObject(respBody)
                val sessionId = json.optString("sessionId")
                val qrPayload = json.optString("qrPayload")
                if (sessionId.isEmpty() || qrPayload.isEmpty()) {
                    throw IllegalStateException("Geçersiz oturum cevabı")
                }

                val bmp = generateQrBitmap(qrPayload, 440, 440)
                mainHandler.post {
                    if (isFinishing || isDestroyed) return@post
                    edtKasaIp?.setText(targetIp)
                    prefs.edit().putString("kasa_local_ip", targetIp).apply()
                    qrImageView?.setImageBitmap(bmp)
                    qrFrame?.visibility = View.VISIBLE
                    txtPairCode?.text = "Oturum: ${sessionId.takeLast(6).uppercase()}"
                }

                pollPairingStatus(targetBase, targetIp, sessionId)
            } catch (t: Throwable) {
                mainHandler.post {
                    if (!isFinishing && !isDestroyed) {
                        txtPairCode?.text = "QR başlatılamadı: ${t.message ?: t.javaClass.simpleName}"
                    }
                }
            }
        }
    }

    private fun pollPairingStatus(baseUrl: String, kasaIp: String, sessionId: String) {
        isPairPolling.set(true)
        pairPollingFuture = ioExecutor.submit {
            while (isPairPolling.get() && !isFinishing && !isDestroyed) {
                try {
                    Thread.sleep(2000)
                } catch (_: InterruptedException) {
                    break
                }
                if (!isPairPolling.get()) break
                try {
                    val body = httpGet("$baseUrl/api/tv/session/$sessionId")
                    val json = JSONObject(body)
                    if (json.optString("status") == "approved") {
                        val token = json.optString("token")
                        val shopId = json.optString("shopId", "sarac")
                        val localIp = json.optString("localIp", kasaIp).ifBlank { kasaIp }

                        prefs.edit()
                            .putBoolean("is_paired", true)
                            .putString("tv_token", token)
                            .putString("tv_shop_id", shopId)
                            .putString("kasa_local_ip", localIp)
                            .apply()

                        mainHandler.post {
                            if (isFinishing || isDestroyed) return@post
                            closeSettingsOverlay()
                            Toast.makeText(this, "TV başarıyla eşlendi!", Toast.LENGTH_LONG).show()
                            isUsingLocalFailover = true
                            loadWebUrl("http://$localIp:3005/tv-sarac")
                        }
                        break
                    }
                } catch (_: Throwable) {}
            }
        }
    }

    private fun httpGet(urlStr: String): String {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4000
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let { BufferedReader(InputStreamReader(it)).use { r -> r.readText() } } ?: ""
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            text
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun httpPostJson(urlStr: String, jsonBody: String): String {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 4000
                readTimeout = 4000
                setRequestProperty("Content-Type", "application/json")
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(jsonBody) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let { BufferedReader(InputStreamReader(it)).use { r -> r.readText() } } ?: ""
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            text
        } finally {
            try { conn?.disconnect() } catch (_: Throwable) {}
        }
    }

    private fun generateQrBitmap(content: String, width: Int, height: Int): Bitmap {
        val bitMatrix = MultiFormatWriter().encode(content, BarcodeFormat.QR_CODE, width, height)
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.RGB_565)
    }

    private fun openExternalBrowser() {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(cloudPrimaryUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (_: Throwable) {
            Toast.makeText(this, "TV üzerinde harici tarayıcı bulunamadı.", Toast.LENGTH_LONG).show()
        }
    }

    private fun showFatalFallbackScreen(t: Throwable) {
        isFatalFallbackActive = true
        try {
            val root = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.parseColor("#080A0F"))
                setPadding(48, 48, 48, 48)
            }
            val title = TextView(this).apply {
                text = "Saraç TV Başlatma Hatası"
                setTextColor(Color.WHITE)
                textSize = 24f
            }
            val detail = TextView(this).apply {
                text = "${t.javaClass.simpleName}: ${t.message ?: "Bilinmeyen hata"}\n\nURL: $cloudPrimaryUrl"
                setTextColor(Color.parseColor("#FCA5A5"))
                textSize = 15f
                setPadding(0, 24, 0, 24)
            }
            val btn = Button(this).apply {
                text = "Tarayıcıda Aç"
                setOnClickListener { openExternalBrowser() }
            }
            root.addView(title)
            root.addView(detail)
            root.addView(btn)
            setContentView(root)
        } catch (_: Throwable) {}
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU ||
            keyCode == KeyEvent.KEYCODE_SETTINGS ||
            keyCode == KeyEvent.KEYCODE_INFO ||
            keyCode == KeyEvent.KEYCODE_BOOKMARK
        ) {
            if (pairingOverlay?.visibility == View.VISIBLE) {
                closeSettingsOverlay()
            } else {
                openSettingsOverlay()
            }
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (pairingOverlay?.visibility == View.VISIBLE) {
                closeSettingsOverlay()
                return true
            }
            val now = System.currentTimeMillis()
            if (now - lastBackPressTime < 2000) {
                finish()
            } else {
                lastBackPressTime = now
                Toast.makeText(this, "Çıkmak için tekrar 'Geri' tuşuna basın", Toast.LENGTH_SHORT).show()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onDestroy() {
        try {
            hideBadgeRunnable?.let { mainHandler.removeCallbacks(it) }
            stopQrPolling()
            healthFuture?.cancel(true)
            healthScheduler.shutdownNow()
            ioExecutor.shutdownNow()
            webView?.let { wv ->
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv.stopLoading()
                wv.destroy()
            }
            webView = null
        } catch (_: Throwable) {}
        super.onDestroy()
    }
}
