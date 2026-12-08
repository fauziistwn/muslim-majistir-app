package com.example.muslimmajistir.ui.map

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.example.muslimmajistir.databinding.FragmentMapBackgroundBinding
import com.example.muslimmajistir.utils.LocationHelper

class MapBackgroundFragment : Fragment() {

    private var _binding: FragmentMapBackgroundBinding? = null
    private val binding get() = _binding!!

    private lateinit var locationHelper: LocationHelper

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[android.Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            loadUserLocationAndMap()
        } else {
            Toast.makeText(requireContext(), "Izin lokasi ditolak, menggunakan posisi default", Toast.LENGTH_SHORT).show()
            loadMap(-6.9175, 107.6191)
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
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            // User-Agent resmi aplikasi agar request tile OSM diizinkan server
            settings.userAgentString = "MuslimMajistirApp/1.0 (Android)"
            webViewClient = WebViewClient()
        }
    }

    private fun setupListeners() {
        binding.switchBlur.setOnCheckedChangeListener { _, isChecked ->
            binding.blurOverlay.visibility = if (isChecked) View.VISIBLE else View.GONE
        }

        binding.btnRefreshLocation.setOnClickListener {
            loadUserLocationAndMap()
            Toast.makeText(requireContext(), "Memperbarui lokasi...", Toast.LENGTH_SHORT).show()
        }
    }

    private fun checkLocationPermission() {
        requestPermissionLauncher.launch(
            arrayOf(
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    private fun loadUserLocationAndMap() {
        locationHelper.getUserLocation { lat, lng, isSuccess ->
            binding.tvCoordinates.text = String.format("Koordinat GPS: %.4f, %.4f", lat, lng)
            if (isSuccess) {
                binding.tvCityName.text = "Lokasi Pengguna Aktif"
            } else {
                binding.tvCityName.text = "Bandung, Jawa Barat (Default)"
            }
            loadMap(lat, lng)
        }
    }

    private fun loadMap(lat: Double, lng: Double) {
        // Tile Server diganti ke Standard OpenStreetMap (Gratis & Tanpa API Key)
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
                    
                    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
                        maxZoom: 19,
                        subdomains: ['a', 'b', 'c']
                    }).addTo(map);
                    
                    L.marker([$lat, $lng]).addTo(map)
                        .bindPopup('Posisi Anda')
                        .openPopup();
                </script>
            </body>
            </html>
        """.trimIndent()

        binding.webViewMap.loadDataWithBaseURL("https://openstreetmap.org", htmlContent, "text/html", "UTF-8", null)
    }


    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}