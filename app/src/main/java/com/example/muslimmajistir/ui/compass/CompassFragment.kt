package com.example.muslimmajistir.ui.compass

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.Animation
import android.view.animation.RotateAnimation
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.example.muslimmajistir.R
import com.example.muslimmajistir.databinding.FragmentCompassBinding
import com.example.muslimmajistir.utils.CompassSensorHelper
import kotlin.math.abs

class CompassFragment : Fragment() {

    private var _binding: FragmentCompassBinding? = null
    private val binding get() = _binding!!

    private lateinit var compassHelper: CompassSensorHelper
    private var currentAzimuth = 0f
    private var simulatedOffset = 0f
    private val baseQiblaAngle = -64.6f // Koordinat Bandung ke Ka'bah (~295.4°)

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCompassBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupCompassSensor()

        binding.btnCalibrate.setOnClickListener {
            simulatedOffset = 0f
            Toast.makeText(requireContext(), "Kompas Dikalibrasi", Toast.LENGTH_SHORT).show()
        }

        binding.btnRotateTest.setOnClickListener {
            // Simulasi pergeseran posisi jika diuji di emulator
            simulatedOffset = if (simulatedOffset == 0f) 24f else 0f
            updateCompassUI(currentAzimuth + simulatedOffset, 295.4f)
        }
    }

    private fun setupCompassSensor() {
        compassHelper = CompassSensorHelper(requireContext()) { azimuth, qiblaDegree ->
            currentAzimuth = azimuth
            updateCompassUI(azimuth + simulatedOffset, qiblaDegree)
        }
    }

    private fun updateCompassUI(azimuth: Float, qiblaDegree: Float) {
        val targetRoseDegree = -azimuth
        val targetNeedleDegree = baseQiblaAngle + azimuth

        // Animasi halus perputaran Dial Mata Angin
        val roseAnim = RotateAnimation(
            -currentAzimuth,
            targetRoseDegree,
            Animation.RELATIVE_TO_SELF, 0.5f,
            Animation.RELATIVE_TO_SELF, 0.5f
        ).apply {
            duration = 200
            fillAfter = true
        }
        binding.compassRose.startAnimation(roseAnim)

        // Animasi Jarum Kiblat
        val needleAnim = RotateAnimation(
            currentAzimuth,
            targetNeedleDegree,
            Animation.RELATIVE_TO_SELF, 0.5f,
            Animation.RELATIVE_TO_SELF, 0.5f
        ).apply {
            duration = 200
            fillAfter = true
        }
        binding.qiblaNeedle.startAnimation(needleAnim)

        // Update Text Angle & Status Alignment
        val diff = abs(azimuth - qiblaDegree) % 360
        val isAligned = diff < 3.0f || diff > 357.0f

        binding.azimuthValue.text = String.format("%.1f°", qiblaDegree)

        if (isAligned) {
            binding.alignmentPill.setBackgroundResource(R.drawable.bg_status_aligned_pill)
            binding.alignmentText.text = "Terkalibrasi • Arah Tepat"
            binding.alignmentText.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.on_primary_container_light)
            )
            binding.tvAzimuthSub.text = "Arah Barat Laut • Deviasi 0.0°"
        } else {
            binding.alignmentPill.setBackgroundResource(R.drawable.bg_status_misaligned_pill)
            binding.alignmentText.text = "Putar Perangkat ke Kiri/Kanan"
            binding.alignmentText.setTextColor(
                ContextCompat.getColor(requireContext(), R.color.on_secondary_container_light)
            )
            binding.tvAzimuthSub.text = String.format("Arah Barat Laut • Deviasi %.1f°", diff)
        }
    }

    override fun onResume() {
        super.onResume()
        compassHelper.start()
    }

    override fun onPause() {
        super.onPause()
        compassHelper.stop()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}