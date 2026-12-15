package com.example.muslimmajistir.ui.map

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.location.Address
import android.location.Geocoder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.example.muslimmajistir.R
import com.example.muslimmajistir.databinding.FragmentMapBackgroundBinding
import com.example.muslimmajistir.ui.settings.SettingsActivity
import com.example.muslimmajistir.utils.LocationHelper
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MapBackgroundFragment : Fragment() {

    private data class SearchPlace(
        val title: String,
        val subtitle: String,
        val lat: Double,
        val lng: Double
    )

    private var _binding: FragmentMapBackgroundBinding? = null
    private val binding get() = _binding!!

    private lateinit var locationHelper: LocationHelper
    private var geocodeExecutor: ExecutorService? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingGeocodeRunnable: Runnable? = null
    private var pendingSearchRunnable: Runnable? = null

    private var lastLoadedLat: Double? = null
    private var lastLoadedLng: Double? = null
    private var lastLoadedIsCustom: Boolean? = null
    private var isMapPageLoaded = false
    private var isFetchingLocation = false

    private val searchResults = mutableListOf<SearchPlace>()
    private lateinit var searchAdapter: ArrayAdapter<SearchPlace>

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (!isAdded || _binding == null) return@registerForActivityResult

        if (permissions[android.Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            locationHelper.isUsingCustomLocation()
        ) {
            loadActiveLocationAndMap(forceReload = true)
        } else {
            showLoading(false)
            binding.tvCityName.text = getString(R.string.default_location_bandung)
            binding.tvCoordinates.text = "Koordinat GPS: -6.9175, 107.6191"
            context?.let {
                Toast.makeText(it, "Izin lokasi ditolak, menggunakan posisi default", Toast.LENGTH_SHORT).show()
            }
            loadMap(LocationHelper.DEFAULT_LAT, LocationHelper.DEFAULT_LNG, isCustom = false, forceReload = true)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMapBackgroundBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        locationHelper = LocationHelper(requireContext().applicationContext)
        geocodeExecutor = Executors.newSingleThreadExecutor()

        setupWebView()
        setupSearchFeature()
        setupListeners()
        checkLocationPermission()
    }

    override fun onResume() {
        super.onResume()
        if (!::locationHelper.isInitialized || lastLoadedIsCustom == null) return

        val currentCustom = locationHelper.isUsingCustomLocation()
        if (lastLoadedIsCustom == true && !currentCustom) {
            loadActiveLocationAndMap(forceReload = true)
        }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden) {
            onResume()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        binding.webViewMap.apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK
            settings.userAgentString = "MuslimMajistir/1.0 (com.example.muslimmajistir)"

            addJavascriptInterface(MapJsBridge(), "AndroidMap")

            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (!isAdded || _binding == null) return
                    isMapPageLoaded = true
                    showLoading(false)
                }
            }
        }
    }

    private fun setupSearchFeature() {
        val ctx = requireContext()
        fun dp(v: Int): Int = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
        ).toInt()

        searchAdapter = object : ArrayAdapter<SearchPlace>(ctx, 0, searchResults) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val container = (convertView as? LinearLayout) ?: LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(14), dp(10), dp(14), dp(10))

                    val tvTitle = TextView(ctx).apply {
                        id = android.R.id.text1
                        setTextColor(Color.WHITE)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 1
                    }
                    val tvSub = TextView(ctx).apply {
                        id = android.R.id.text2
                        setTextColor(Color.parseColor("#A8C7BA"))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                        maxLines = 2
                    }
                    addView(tvTitle)
                    addView(tvSub)
                }

                val item = searchResults[position]
                container.findViewById<TextView>(android.R.id.text1).text = item.title
                container.findViewById<TextView>(android.R.id.text2).text = item.subtitle
                return container
            }
        }

        binding.lvSearchResults.adapter = searchAdapter
        binding.lvSearchResults.setOnItemClickListener { _, _, position, _ ->
            if (position in searchResults.indices) {
                selectSearchedPlace(searchResults[position])
            }
        }

        binding.etSearchLocation.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val query = s?.toString()?.trim().orEmpty()
                binding.btnClearSearch.visibility = if (query.isNotEmpty()) View.VISIBLE else View.GONE

                pendingSearchRunnable?.let { mainHandler.removeCallbacks(it) }
                if (query.length < 3) {
                    binding.cardSearchResults.visibility = View.GONE
                    binding.progressSearch.visibility = View.GONE
                    return
                }

                val runnable = Runnable { performLocationSearch(query, showToastIfEmpty = false) }
                pendingSearchRunnable = runnable
                mainHandler.postDelayed(runnable, 600L)
            }
        })

        binding.etSearchLocation.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                pendingSearchRunnable?.let { mainHandler.removeCallbacks(it) }
                val query = binding.etSearchLocation.text?.toString()?.trim().orEmpty()
                if (query.isNotEmpty()) {
                    hideKeyboard()
                    performLocationSearch(query, showToastIfEmpty = true)
                }
                true
            } else {
                false
            }
        }

        binding.btnClearSearch.setOnClickListener {
            pendingSearchRunnable?.let { mainHandler.removeCallbacks(it) }
            binding.etSearchLocation.text?.clear()
            binding.cardSearchResults.visibility = View.GONE
            binding.progressSearch.visibility = View.GONE
        }
    }

    private fun performLocationSearch(query: String, showToastIfEmpty: Boolean) {
        val executor = geocodeExecutor ?: return
        if (executor.isShutdown || !isAdded || _binding == null) return

        binding.progressSearch.visibility = View.VISIBLE
        val appCtx = requireContext().applicationContext

        executor.execute {
            val foundPlaces = mutableListOf<SearchPlace>()

            // 1. Coba Geocoder bawaan Android terlebih dahulu
            try {
                val geocoder = Geocoder(appCtx, Locale("id", "ID"))
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocationName(query, 5)
                addresses?.forEach { addr ->
                    val title = formatAddress(addr)
                    val fullLine = (0..addr.maxAddressLineIndex)
                        .mapNotNull { idx -> addr.getAddressLine(idx) }
                        .joinToString(", ")
                    foundPlaces.add(
                        SearchPlace(
                            title = title,
                            subtitle = fullLine.ifBlank {
                                String.format(Locale.US, "%.4f, %.4f", addr.latitude, addr.longitude)
                            },
                            lat = addr.latitude,
                            lng = addr.longitude
                        )
                    )
                }
            } catch (_: Exception) {
                // Lanjut ke fallback Nominatim jika Geocoder tidak tersedia
            }

            // 2. Fallback ke OpenStreetMap Nominatim jika Geocoder kosong / gagal
            if (foundPlaces.isEmpty()) {
                try {
                    val encoded = URLEncoder.encode(query, "UTF-8")
                    val url = URL("https://nominatim.openstreetmap.org/search?q=$encoded&format=json&addressdetails=1&limit=5")
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 7000
                        readTimeout = 7000
                        setRequestProperty("User-Agent", "MuslimMajistir/1.0 (com.example.muslimmajistir)")
                        setRequestProperty("Accept-Language", "id,en")
                    }

                    if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                        val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                        val jsonArray = JSONArray(responseText)
                        for (i in 0 until jsonArray.length()) {
                            val obj = jsonArray.getJSONObject(i)
                            val displayName = obj.optString("display_name")
                            val lat = obj.optDouble("lat", Double.NaN)
                            val lon = obj.optDouble("lon", Double.NaN)
                            if (!lat.isNaN() && !lon.isNaN() && displayName.isNotBlank()) {
                                val parts = displayName.split(",").map { it.trim() }
                                val title = when {
                                    parts.size >= 2 -> "${parts[0]}, ${parts[1]}"
                                    else -> parts.firstOrNull() ?: query
                                }
                                foundPlaces.add(
                                    SearchPlace(
                                        title = title,
                                        subtitle = displayName,
                                        lat = lat,
                                        lng = lon
                                    )
                                )
                            }
                        }
                    }
                    conn.disconnect()
                } catch (_: Exception) {
                    // Abaikan error jaringan
                }
            }

            mainHandler.post {
                val currentBinding = _binding ?: return@post
                if (!isAdded) return@post

                currentBinding.progressSearch.visibility = View.GONE
                searchResults.clear()
                searchResults.addAll(foundPlaces)
                searchAdapter.notifyDataSetChanged()

                if (foundPlaces.isNotEmpty()) {
                    currentBinding.cardSearchResults.visibility = View.VISIBLE
                } else {
                    currentBinding.cardSearchResults.visibility = View.GONE
                    if (showToastIfEmpty) {
                        context?.let {
                            Toast.makeText(it, "Lokasi \"$query\" tidak ditemukan", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }

    private fun selectSearchedPlace(place: SearchPlace) {
        hideKeyboard()
        binding.cardSearchResults.visibility = View.GONE
        binding.etSearchLocation.clearFocus()

        lastLoadedLat = place.lat
        lastLoadedLng = place.lng
        lastLoadedIsCustom = true

        locationHelper.saveCustomLocation(place.lat, place.lng, place.title)
        locationHelper.updateSavedLocationName(place.title)

        binding.tvCityName.text = place.title
        binding.tvCoordinates.text = String.format(
            Locale.US,
            "Koordinat: %.5f, %.5f (Dipindahkan)",
            place.lat,
            place.lng
        )

        val escapedLabel = escapeJsString(place.title)
        if (isMapPageLoaded) {
            binding.webViewMap.evaluateJavascript(
                "movePinTo(${place.lat}, ${place.lng}, '$escapedLabel');",
                null
            )
        } else {
            loadMap(place.lat, place.lng, isCustom = true, forceReload = true)
        }
    }

    private fun hideKeyboard() {
        val imm = context?.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(binding.etSearchLocation.windowToken, 0)
    }

    private fun escapeJsString(raw: String): String {
        return raw
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\n", " ")
            .replace("\r", "")
    }

    private fun setupListeners() {
        binding.btnSettings.setOnClickListener {
            val ctx = context ?: return@setOnClickListener
            startActivity(Intent(ctx, SettingsActivity::class.java))
        }

        binding.btnResetLocation.setOnClickListener {
            if (isFetchingLocation) return@setOnClickListener
            pendingGeocodeRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingSearchRunnable?.let { mainHandler.removeCallbacks(it) }

            binding.etSearchLocation.text?.clear()
            binding.cardSearchResults.visibility = View.GONE
            hideKeyboard()

            locationHelper.clearCustomLocation()
            context?.let {
                Toast.makeText(it, "Mereset ke lokasi GPS Anda...", Toast.LENGTH_SHORT).show()
            }
            loadActiveLocationAndMap(forceReload = true)
        }
    }

    private fun showLoading(isLoading: Boolean, message: String = "") {
        _binding?.apply {
            if (message.isNotEmpty()) {
                tvLoadingMap.text = message
            }
            layoutLoadingMap.visibility = if (isLoading) View.VISIBLE else View.GONE
            btnResetLocation.isEnabled = !isLoading
            btnResetLocation.visibility = if (isLoading) View.GONE else View.VISIBLE
            progressRefresh.visibility = if (isLoading) View.VISIBLE else View.GONE
        }
    }

    private fun checkLocationPermission() {
        showLoading(true, getString(R.string.detecting_location))
        requestPermissionLauncher.launch(
            arrayOf(
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    private fun loadActiveLocationAndMap(forceReload: Boolean = false) {
        if (isFetchingLocation) return
        isFetchingLocation = true

        showLoading(true, getString(R.string.loading_text))
        binding.tvCityName.text = getString(R.string.detecting_location)

        locationHelper.getActiveLocation { lat, lng, isCustom, isGpsSuccess ->
            isFetchingLocation = false
            val currentBinding = _binding ?: return@getActiveLocation
            if (!isAdded) return@getActiveLocation

            lastLoadedIsCustom = isCustom

            val statusTag = if (isCustom) " (Dipindahkan)" else " (GPS Aktif)"
            currentBinding.tvCoordinates.text = String.format(Locale.US, "Koordinat: %.5f, %.5f%s", lat, lng, statusTag)

            if (isCustom || isGpsSuccess) {
                val cachedName = if (isCustom) locationHelper.getSavedLocationName() else null
                if (!cachedName.isNullOrBlank()) {
                    currentBinding.tvCityName.text = cachedName
                } else {
                    scheduleDebouncedGeocode(lat, lng, isCustom, delayMs = 0L)
                }
            } else {
                currentBinding.tvCityName.text = getString(R.string.default_location_bandung)
                context?.let {
                    Toast.makeText(
                        it,
                        "Pastikan GPS/Lokasi HP aktif untuk titik akurat",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            if (isMapPageLoaded && forceReload) {
                lastLoadedLat = lat
                lastLoadedLng = lng
                val popupLabel = escapeJsString(
                    if (isCustom) {
                        getString(R.string.pin_selected_location)
                    } else {
                        getString(R.string.pin_gps_location)
                    }
                )
                currentBinding.webViewMap.evaluateJavascript("movePinTo($lat, $lng, '$popupLabel');", null)
                showLoading(false)
            } else {
                showLoading(true, getString(R.string.loading_text))
                loadMap(lat, lng, isCustom, forceReload)
            }
        }
    }

    private fun scheduleDebouncedGeocode(lat: Double, lng: Double, isCustom: Boolean, delayMs: Long = 500L) {
        pendingGeocodeRunnable?.let { mainHandler.removeCallbacks(it) }
        val runnable = Runnable {
            if (isAdded && _binding != null) {
                resolveAddressName(lat, lng, isCustom)
            }
        }
        pendingGeocodeRunnable = runnable
        if (delayMs <= 0L) {
            mainHandler.post(runnable)
        } else {
            mainHandler.postDelayed(runnable, delayMs)
        }
    }

    private fun resolveAddressName(lat: Double, lng: Double, isCustom: Boolean) {
        val appCtx = context?.applicationContext ?: return
        val geocoder = Geocoder(appCtx, Locale("id", "ID"))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                geocoder.getFromLocation(lat, lng, 1) { addresses ->
                    if (!isAdded || _binding == null) return@getFromLocation
                    val addressText = formatAddress(addresses.firstOrNull())
                    if (isCustom) locationHelper.updateSavedLocationName(addressText)
                    mainHandler.post {
                        if (isAdded && _binding != null) {
                            _binding?.tvCityName?.text = addressText
                        }
                    }
                }
            } catch (e: Exception) {
                mainHandler.post {
                    if (isAdded && _binding != null) {
                        _binding?.tvCityName?.text = getString(R.string.pin_selected_location)
                    }
                }
            }
        } else {
            val executor = geocodeExecutor ?: return
            if (executor.isShutdown) return
            executor.execute {
                try {
                    @Suppress("DEPRECATION")
                    val addresses = geocoder.getFromLocation(lat, lng, 1)
                    val addressText = formatAddress(addresses?.firstOrNull())
                    if (isCustom) locationHelper.updateSavedLocationName(addressText)
                    mainHandler.post {
                        if (isAdded && _binding != null) {
                            _binding?.tvCityName?.text = addressText
                        }
                    }
                } catch (e: Exception) {
                    mainHandler.post {
                        if (isAdded && _binding != null) {
                            _binding?.tvCityName?.text = if (isCustom) {
                                getString(R.string.pin_selected_location)
                            } else {
                                getString(R.string.pin_gps_location)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun formatAddress(address: Address?): String {
        if (address == null) return getString(R.string.pin_selected_location)
        val district = address.subLocality ?: address.locality ?: ""
        val city = address.subAdminArea ?: address.adminArea ?: ""
        return when {
            district.isNotEmpty() && city.isNotEmpty() -> "$district, $city"
            city.isNotEmpty() -> city
            district.isNotEmpty() -> district
            else -> address.countryName ?: getString(R.string.pin_selected_location)
        }
    }

    private fun loadMap(lat: Double, lng: Double, isCustom: Boolean, forceReload: Boolean = false) {
        if (!forceReload && lastLoadedLat == lat && lastLoadedLng == lng) {
            showLoading(false)
            return
        }
        lastLoadedLat = lat
        lastLoadedLng = lng
        lastLoadedIsCustom = isCustom

        val initialLabel = escapeJsString(
            if (isCustom) {
                getString(R.string.pin_selected_location)
            } else {
                getString(R.string.pin_gps_location)
            }
        )
        val selectedLabel = escapeJsString(getString(R.string.pin_selected_location))

        val htmlContent = """
            <!DOCTYPE html>
            <html>
            <head>
                <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
                <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css"/>
                <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
                <style>
                    body, html, #map { height: 100%; width: 100%; margin: 0; padding: 0; background: #f6fbf7; }
                    .leaflet-control-attribution { font-size: 9px; opacity: 0.7; }
                </style>
            </head>
            <body>
                <div id="map"></div>
                <script>
                    var map = L.map('map', { zoomControl: false }).setView([$lat, $lng], 15);

                    L.tileLayer('https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/{z}/{y}/{x}', {
                        maxZoom: 19,
                        attribution: 'Tiles &copy; Esri'
                    }).addTo(map);

                    var marker = L.marker([$lat, $lng], { draggable: true }).addTo(map)
                        .bindPopup('$initialLabel')
                        .openPopup();

                    var lastSentLat = $lat;
                    var lastSentLng = $lng;

                    function notifyAndroid(lat, lng) {
                        if (Math.abs(lat - lastSentLat) < 0.00005 && Math.abs(lng - lastSentLng) < 0.00005) {
                            return;
                        }
                        lastSentLat = lat;
                        lastSentLng = lng;
                        if (window.AndroidMap && window.AndroidMap.onLocationMoved) {
                            window.AndroidMap.onLocationMoved(lat, lng);
                        }
                    }

                    // Saat marker digeser (drag)
                    marker.on('dragend', function(e) {
                        var pos = marker.getLatLng();
                        marker.setPopupContent('$selectedLabel').openPopup();
                        map.panTo(pos);
                        notifyAndroid(pos.lat, pos.lng);
                    });

                    // Saat peta diketuk di titik baru
                    map.on('click', function(e) {
                        marker.setLatLng(e.latlng);
                        marker.setPopupContent('$selectedLabel').openPopup();
                        map.panTo(e.latlng);
                        notifyAndroid(e.latlng.lat, e.latlng.lng);
                    });

                    // Dipanggil dari Kotlin saat tombol Reset diklik atau hasil pencarian dipilih
                    function movePinTo(lat, lng, label) {
                        lastSentLat = lat;
                        lastSentLng = lng;
                        var newLatLng = L.latLng(lat, lng);
                        marker.setLatLng(newLatLng);
                        marker.setPopupContent(label).openPopup();
                        map.setView(newLatLng, 15);
                    }
                </script>
            </body>
            </html>
        """.trimIndent()

        binding.webViewMap.loadDataWithBaseURL("https://muslimmajistir.app", htmlContent, "text/html", "UTF-8", null)
    }

    inner class MapJsBridge {
        @JavascriptInterface
        fun onLocationMoved(lat: Double, lng: Double) {
            mainHandler.post {
                val currentBinding = _binding ?: return@post
                if (!isAdded) return@post

                currentBinding.cardSearchResults.visibility = View.GONE
                lastLoadedLat = lat
                lastLoadedLng = lng
                lastLoadedIsCustom = true
                locationHelper.saveCustomLocation(lat, lng, null)

                currentBinding.tvCoordinates.text = String.format(
                    Locale.US,
                    "Koordinat: %.5f, %.5f (Dipindahkan)",
                    lat,
                    lng
                )
                currentBinding.tvCityName.text = getString(R.string.detecting_location)
                scheduleDebouncedGeocode(lat, lng, isCustom = true, delayMs = 500L)
            }
        }
    }

    override fun onDestroyView() {
        mainHandler.removeCallbacksAndMessages(null)
        pendingGeocodeRunnable = null
        pendingSearchRunnable = null
        geocodeExecutor?.shutdownNow()
        geocodeExecutor = null

        _binding?.webViewMap?.let { webView ->
            webView.stopLoading()
            webView.removeJavascriptInterface("AndroidMap")
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.removeAllViews()
            webView.destroy()
        }
        isMapPageLoaded = false
        _binding = null
        super.onDestroyView()
    }
}