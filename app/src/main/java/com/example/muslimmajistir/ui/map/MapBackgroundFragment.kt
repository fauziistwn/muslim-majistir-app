package com.example.muslimmajistir.ui.map

import android.annotation.SuppressLint
import android.location.Geocoder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.example.muslimmajistir.databinding.FragmentMapBackgroundBinding
import com.example.muslimmajistir.utils.LocationHelper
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

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[android.Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            loadUserLocationAndMap(forceReload = true)
        } else {
            showLoading(false)
            binding.tvCityName.text = "Bandung, Jawa Barat (Default)"
            binding.tvCoordinates.text = "Koordinat GPS: -6.9175, 107.6191"
            Toast.makeText(requireContext(), "Izin lokasi ditolak, menggunakan posisi default", Toast.LENGTH_SHORT).show()
            loadMap(LocationHelper.DEFAULT_LAT, LocationHelper.DEFAULT_LNG, forceReload = true)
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

            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    showLoading(false)
                }
            }
        }
    }

    private fun setupListeners() {
        binding.btnRefreshLocation.setOnClickListener {
            loadUserLocationAndMap(forceReload = true)
        }
    }

    private fun showLoading(isLoading: Boolean, message: String = "Mendeteksi lokasi GPS...") {
        _binding?.apply {
            tvLoadingMap.text = message
            layoutLoadingMap.visibility = if (isLoading) View.VISIBLE else View.GONE
            btnRefreshLocation.visibility = if (isLoading) View.GONE else View.VISIBLE
            progressRefresh.visibility = if (isLoading) View.VISIBLE else View.GONE
        }
    }

    private fun checkLocationPermission() {
        showLoading(true, "Memeriksa izin lokasi...")
        requestPermissionLauncher.launch(
            arrayOf(
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    private fun loadUserLocationAndMap(forceReload: Boolean = false) {
        showLoading(true, "Mendeteksi lokasi GPS...")
        binding.tvCityName.text = "Mendeteksi lokasi..."

        locationHelper.getUserLocation { lat, lng, isSuccess ->
            if (_binding == null) return@getUserLocation

            binding.tvCoordinates.text = String.format(Locale.US, "Koordinat GPS: %.5f, %.5f", lat, lng)

            if (isSuccess) {
                resolveAddressName(lat, lng)
            } else {
                binding.tvCityName.text = "Bandung, Jawa Barat (GPS Nonaktif)"
                Toast.makeText(
                    requireContext(),
                    "Pastikan GPS/Lokasi HP aktif untuk titik akurat",
                    Toast.LENGTH_SHORT
                ).show()
            }

            showLoading(true, "Memuat peta lokasi...")
            loadMap(lat, lng, forceReload)
        }
    }

    private fun resolveAddressName(lat: Double, lng: Double) {
        val ctx = context ?: return
        val geocoder = Geocoder(ctx, Locale("id", "ID"))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocation(lat, lng, 1) { addresses ->
                if (_binding == null) return@getFromLocation
                val addressText = formatAddress(addresses.firstOrNull())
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
                    mainHandler.post {
                        _binding?.tvCityName?.text = addressText
                    }
                } catch (e: Exception) {
                    mainHandler.post {
                        _binding?.tvCityName?.text = "Lokasi Pengguna Aktif"
                    }
                }
            }
        }
    }

    private fun formatAddress(address: android.location.Address?): String {
        if (address == null) return "Lokasi Pengguna Aktif"
        val district = address.subLocality ?: address.locality ?: ""
        val city = address.subAdminArea ?: address.adminArea ?: ""
        return when {
            district.isNotEmpty() && city.isNotEmpty() -> "$district, $city"
            city.isNotEmpty() -> city
            district.isNotEmpty() -> district
            else -> "Lokasi Pengguna Aktif"
        }
    }

    private fun loadMap(lat: Double, lng: Double, forceReload: Boolean = false) {
        // Hindari memuat ulang WebView jika titik koordinat belum berubah
        if (!forceReload && lastLoadedLat == lat && lastLoadedLng == lng) {
            showLoading(false)
            return
        }
        lastLoadedLat = lat
        lastLoadedLng = lng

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
                    var map = L.map('map', { zoomControl: false, preferCanvas: true }).setView([$lat, $lng], 16);

                    L.tileLayer('https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/{z}/{y}/{x}', {
                        maxZoom: 19,
                        attribution: 'Tiles &copy; Esri'
                    }).addTo(map);

                    L.marker([$lat, $lng]).addTo(map)
                        .bindPopup('Posisi Anda Saat Ini')
                        .openPopup();
                </script>
            </body>
            </html>
        """.trimIndent()

        binding.webViewMap.loadDataWithBaseURL("https://muslimmajistir.app", htmlContent, "text/html", "UTF-8", null)
    }

    override fun onDestroyView() {
        // Bersihkan WebView agar tidak membebani RAM saat berpindah tab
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