package com.example.muslimmajistir.ui.compass

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.Animation
import android.view.animation.RotateAnimation
import androidx.fragment.app.Fragment
import com.example.muslimmajistir.databinding.FragmentCompassBinding
import com.example.muslimmajistir.utils.CompassSensorHelper

class CompassFragment : Fragment() {

    private var _binding: FragmentCompassBinding? = null
    private val binding get() = _binding!!

    private lateinit var compassHelper: CompassSensorHelper
    private var currentAzimuth = 0f

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCompassBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        compassHelper = CompassSensorHelper(requireContext()) { azimuth, qiblaDegree ->
            val targetDegree = azimuth - qiblaDegree

            // Animasi rotasi jarum kompas
            val rotateAnim = RotateAnimation(
                -currentAzimuth,
                -targetDegree,
                Animation.RELATIVE_TO_SELF, 0.5f,
                Animation.RELATIVE_TO_SELF, 0.5f
            ).apply {
                duration = 200
                fillAfter = true
            }

            binding.imgCompass.startAnimation(rotateAnim)
            currentAzimuth = targetDegree

            binding.tvQiblaDegree.text = "Arah Kiblat: %.1f°".format(qiblaDegree)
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