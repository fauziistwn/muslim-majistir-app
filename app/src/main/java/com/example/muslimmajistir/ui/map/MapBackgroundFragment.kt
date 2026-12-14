package com.example.muslimmajistir.ui.map

import android.annotation.SuppressLint
import android.location.Address
import android.location.Geocoder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.example.muslimmajistir.R
import com.example.muslimmajistir.databinding.FragmentMapBackgroundBinding
import com.example.muslimmajistir.utils.LocationHelper
import com.example.muslimmajistir.utils.SettingsDialogHelper
import java.util.Locale
import java.util.concurrent.Executors

class MapBackgroundFragment : Fragment() {

    private var _binding: FragmentMapBackgroundBinding? = null
    private val binding get() = _binding!!

    private lateinit var locationHelper: LocationHelper
    private val geocodeExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var lastLoadedLat: Double? = null
    private var lastLoadedLng: Double? = null
    private var isMapPageLoaded = false

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[android.Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            locationHelper.isUsingCustomLocation()
        ) {
            loadActiveLocationAndMap(forceReload = true)
        } else {
            showLoading(false)
            binding.tvCityName.text = getString(R.string.default_location_bandung)
            binding.tvCoordinates.text = "Koordinat GPS: -6.9175, 107.6191"
            Toast.makeText(requireContext(), "Izin lokasi ditolak, menggunakan posisi default", Toast.LENGTH_SHORT).show()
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

        locationHelper = LocationHelper(requireContext())
        setupWebView()
        setupListeners()
        checkLocationPermission()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        binding.webViewMap.apply {
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.userAgentString = "MuslimMajistir/1.0 (com.example.muslimmajistir)"

            addJavascriptInterface(MapJsBridge(), "AndroidMap")

            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    isMapPageLoaded = true
                    showLoading(false)
                }
            }
        }
    }

    private fun setupListeners() {
        binding.btnSettings.setOnClickListener {
            startActivity(android.content.Intent(requireContext(), com.example.muslimmajistir.ui.settings.SettingsActivity::class.java))
        }

        binding.btnResetLocation.setOnClickListener {
            locationHelper.clearCustomLocation()
            Toast.makeText(requireContext(), "Mereset ke lokasi GPS Anda...", Toast.LENGTH_SHORT).show()
            loadActiveLocationAndMap(forceReload = true)
        }
    }

    private fun showLoading(isLoading: Boolean, message: String = getString(R.string.detecting_location)) {
        _binding?.apply {
            tvLoadingMap.text = message
            layoutLoadingMap.visibility = if (isLoading) View.VISIBLE else View.GONE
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
        showLoading(true, getString(R.string.loading_text))
        binding.tvCityName.text = getString(R.string.detecting_location)

        locationHelper.getActiveLocation { lat, lng, isCustom, isGpsSuccess ->
            if (_binding == null) return@getActiveLocation

            val statusTag = if (isCustom) " (Dipindahkan)" else " (GPS Aktif)"
            binding.tvCoordinates.text = String.format(Locale.US, "Koordinat: %.5f, %.5f%s", lat, lng, statusTag)

            if (isCustom || isGpsSuccess) {
                val cachedName = if (isCustom) locationHelper.getSavedLocationName() else null
                if (!cachedName.isNullOrBlank()) {
                    binding.tvCityName.text = cachedName
                } else {
                    resolveAddressName(lat, lng, isCustom)
                }
            } else {
                binding.tvCityName.text = getString(R.string.default_location_bandung)
                Toast.makeText(
                    requireContext(),
                    "Pastikan GPS/Lokasi HP aktif untuk titik akurat",
                    Toast.LENGTH_SHORT
                ).show()
            }

            if (isMapPageLoaded && forceReload) {
                // Pindahkan pin langsung via JS tanpa memuat ulang halaman WebView
                lastLoadedLat = lat
                lastLoadedLng = lng
                val popupLabel = (if (isCustom) {
                    getString(R.string.pin_selected_location)
                } else {
                    getString(R.string.pin_gps_location)
                }).replace("'", "\\'")
                binding.webViewMap.evaluateJavascript("movePinTo($lat, $lng, '$popupLabel');", null)
                showLoading(false)
            } else {
                showLoading(true, getString(R.string.loading_text))
                loadMap(lat, lng, isCustom, forceReload)
            }
        }
    }

    private fun resolveAddressName(lat: Double, lng: Double, isCustom: Boolean) {
        val ctx = context ?: return
        val geocoder = Geocoder(ctx, Locale("id", "ID"))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocation(lat, lng, 1) { addresses ->
                if (_binding == null) return@getFromLocation
                val addressText = formatAddress(addresses.firstOrNull())
                if (isCustom) locationHelper.updateSavedLocationName(addressText)
                mainHandler.post {
                    _binding?.tvCityName?.text = addressText
                }
            }
        } else {
            geocodeExecutor.execute {
                try {
                    @Suppress("DEPRECATION")
                    val addresses = geocoder.getFromLocation(lat, lng, 1)
                    val addressText = formatAddress(addresses?.firstOrNull())
                    if (isCustom) locationHelper.updateSavedLocationName(addressText)
                    mainHandler.post {
                        _binding?.tvCityName?.text = addressText
                    }
                } catch (e: Exception) {
                    mainHandler.post {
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
        val initialLabel = (if (isCustom) {
            getString(R.string.pin_selected_location)
        } else {
            getString(R.string.pin_gps_location)
        }).replace("'", "\\'")
        val selectedLabel = getString(R.string.pin_selected_location).replace("'", "\\'")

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
                    var map = L.map('map', { zoomControl: false, preferCanvas: true }).setView([$lat, $lng], 15);

                    L.tileLayer('https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/{z}/{y}/{x}', {
                        maxZoom: 19,
                        attribution: 'Tiles &copy; Esri'
                    }).addTo(map);

                    var marker = L.marker([$lat, $lng], { draggable: true }).addTo(map)
                        .bindPopup('$initialLabel')
                        .openPopup();

                    function notifyAndroid(lat, lng) {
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

                    // Dipanggil dari Kotlin saat tombol Reset diklik
                    function movePinTo(lat, lng, label) {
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
                if (_binding == null) return@post
                lastLoadedLat = lat
                lastLoadedLng = lng
                locationHelper.saveCustomLocation(lat, lng, null)

                binding.tvCoordinates.text = String.format(
                    Locale.US,
                    "Koordinat: %.5f, %.5f (Dipindahkan)",
                    lat,
                    lng
                )
                binding.tvCityName.text = getString(R.string.detecting_location)
                resolveAddressName(lat, lng, isCustom = true)
            }
        }
    }

    override fun onDestroyView() {
        mainHandler.removeCallbacksAndMessages(null)
        binding.webViewMap.apply {
            stopLoading()
            loadUrl("about:blank")
            clearHistory()
            removeAllViews()
            destroy()
        }
        geocodeExecutor.shutdownNow()
        super.onDestroyView()
        _binding = null
    }
}