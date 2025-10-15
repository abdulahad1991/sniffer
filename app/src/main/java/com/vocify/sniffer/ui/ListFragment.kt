package com.vocify.sniffer.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.vocify.sniffer.databinding.FragmentListBinding
import com.vocify.sniffer.ui.adapters.DeviceAdapter
import com.vocify.sniffer.viewmodel.BLEViewModel

class ListFragment : Fragment() {

    private var _binding: FragmentListBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: BLEViewModel
    private lateinit var adapter: DeviceAdapter

    private lateinit var permissionLauncher: ActivityResultLauncher<Array<String>>


    @SuppressLint("MissingPermission")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        permissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            val allGranted = permissions.all { it.value }

            if (allGranted) {
                // ✅ Safe to scan now
//                @SuppressLint("MissingPermission")
                viewModel.startScan(requireContext())
            } else {
                Toast.makeText(requireContext(), "Bluetooth permissions not granted", Toast.LENGTH_SHORT).show()
            }
        }
    }



    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel = ViewModelProvider(this)[BLEViewModel::class.java]

        adapter = DeviceAdapter { device ->
            if (hasBluetoothPermissions()) {
                @Suppress("MissingPermission")
                viewModel.connectToDevice(requireContext(), device)

                val intent = Intent(requireContext(), TerminalActivity::class.java)
                startActivity(intent)            } else {
                Toast.makeText(requireContext(), "Bluetooth permission not granted", Toast.LENGTH_SHORT).show()
                requestBluetoothPermissions()
            }
        }

        viewModel.connectionStatus.observe(viewLifecycleOwner) { isConnected ->
            if (isConnected) {
                binding.btnScan.visibility = View.GONE  // hide scan button
                binding.btnDisconnect.visibility = View.VISIBLE  // show disconnect button
            } else {
                binding.btnScan.visibility = View.VISIBLE  // show scan button
                binding.btnDisconnect.visibility = View.GONE  // hide disconnect button
            }
        }
        binding.recyclerViewDevices.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerViewDevices.adapter = adapter

        viewModel.scannedDevices.observe(viewLifecycleOwner) {
            adapter.submitList(it)
        }



//        viewModel.receivedLogs.observe(viewLifecycleOwner) {
//            binding.logTextView.append("$it\n")
//        }
//
//        binding.btnSend.setOnClickListener {
//
//            val command = binding.commandInput.text.toString()
//            if (command.isNotBlank()) {
//                if (hasBluetoothPermissions()) {
//                @Suppress("MissingPermission")
//                viewModel.sendCommand(command)
//                binding.commandInput.setText("")}
//                {
//                    requestBluetoothPermissions()
//                }
//            }
//        }

        binding.btnScan.setOnClickListener {

            checkAndRequestBluetoothPermissions()
        }

        binding.btnDisconnect.setOnClickListener {

            binding.btnScan.visibility = View.VISIBLE  // hide scan button
            binding.btnDisconnect.visibility = View.GONE  // show disconnect button
            if (hasBluetoothPermissions()) {
                @Suppress("MissingPermission")
                viewModel.disconnectDevice()

                // Stop scanning
                @Suppress("MissingPermission")
                viewModel.stopScan()

                // Clear the list of scanned devices
                adapter.submitList(emptyList())  // This clears the adapter

                // Optionally also clear from repository if needed
                viewModel.clearScannedDevices()
                adapter.submitList(emptyList())
            } else {
                requestBluetoothPermissions()
            }
        }
    }

    private fun hasBluetoothPermissions(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.BLUETOOTH_SCAN
            ) == PackageManager.PERMISSION_GRANTED &&
                    ContextCompat.checkSelfPermission(
                        requireContext(),
                        Manifest.permission.BLUETOOTH_CONNECT
                    ) == PackageManager.PERMISSION_GRANTED
        }
        return true // Permissions are not required below Android 12
    }


    private fun checkAndRequestBluetoothPermissions() {
        val requiredPermissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            requiredPermissions += listOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        }

        val notGranted = requiredPermissions.filter {
            ContextCompat.checkSelfPermission(requireContext(), it) != PackageManager.PERMISSION_GRANTED
        }

        if (notGranted.isNotEmpty()) {
            permissionLauncher.launch(notGranted.toTypedArray())
        } else {
            // ✅ Already granted
            viewModel.startScan(requireContext())
            binding.btnScan.visibility = View.GONE  // hide scan button
            binding.btnDisconnect.visibility = View.VISIBLE  // show disconnect button
        }
    }
    private fun requestBluetoothPermissions() {
        val requiredPermissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            requiredPermissions += listOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        }

        permissionLauncher.launch(requiredPermissions.toTypedArray())
        if (hasBluetoothPermissions()) {
            @Suppress("MissingPermission")
            viewModel.startScan(requireContext())
            binding.btnScan.visibility = View.GONE  // hide scan button
            binding.btnDisconnect.visibility = View.VISIBLE  // show disconnect button
        } else {
            requestBluetoothPermissions()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
