package com.vocify.sniffer.ui.adapters

import android.Manifest
import android.app.AlertDialog
import android.bluetooth.BluetoothDevice
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.EditText
import androidx.core.app.ActivityCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.vocify.sniffer.data.repository.BLERepository
import com.vocify.sniffer.databinding.ItemDeviceBinding
import com.vocify.sniffer.util.FileUtils
import java.io.BufferedReader
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DeviceAdapter(
    private val onDeviceClick: (BluetoothDevice) -> Unit
) : ListAdapter<BluetoothDevice, DeviceAdapter.DeviceViewHolder>(DeviceDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DeviceViewHolder {
        val binding = ItemDeviceBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return DeviceViewHolder(binding)
    }

    override fun onBindViewHolder(holder: DeviceViewHolder, position: Int) {
        val device = getItem(position)
        holder.bind(device)
    }


    inner class DeviceViewHolder(private val binding: ItemDeviceBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(device: BluetoothDevice) {
            val context = binding.root.context

            if (ActivityCompat.checkSelfPermission(
                    context, Manifest.permission.BLUETOOTH_CONNECT
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
//            val prefs = context.getSharedPreferences("device_names", Context.MODE_PRIVATE)

            val savedName = BLERepository(context).getSavedName(device.address)
            val displayName = savedName ?: device.name ?: "Unnamed"
            binding.deviceName.text = displayName
            binding.deviceAddress.text = device.address




                binding.root.setOnClickListener {
                    if (displayName == "Unnamed"){
                    val editText = EditText(context)
                    editText.setText(displayName)
                    AlertDialog.Builder(context).setTitle("Set Device Name").setView(editText)
                        .setPositiveButton("Save") { _, _ ->
                            BLERepository(context).saveCustomName(
                                device.address,
                                editText.text.toString()
                            )
//                        prefs.edit().putString(device.address, editText.text.toString()).apply()
                            binding.deviceName.text = editText.text.toString()
                            val connectedDevice = "MyDevice - ${binding.deviceName.text}"
                            val timeStamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())

                            val logText = "$timeStamp - Connected to device: $connectedDevice\n"
                            val stackTraceText = FileUtils.getStackTraceLogs()

                            FileUtils.saveLogFile(context, "sniffer_logs.txt", logText)
                            FileUtils.saveLogFile(context, "sniffer_stacktrace.txt", stackTraceText)

                            print("clicked")
                            onDeviceClick(device)
                        }.setNegativeButton("Cancel", null).show()
                    true

                }
                    else{
                        val connectedDevice = "MyDevice - ${binding.deviceName.text}"
                        val timeStamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())

                        val logText = "$timeStamp - Connected to device: $connectedDevice\n"
                        val stackTraceText = FileUtils.getStackTraceLogs()

                        FileUtils.saveLogFile(context, "sniffer_logs.txt", logText)
                        FileUtils.saveLogFile(context, "sniffer_stacktrace.txt", stackTraceText)
                        print("clicked")
                        onDeviceClick(device)
                    }

                }

        }
    }

    class DeviceDiffCallback : DiffUtil.ItemCallback<BluetoothDevice>() {
        override fun areItemsTheSame(oldItem: BluetoothDevice, newItem: BluetoothDevice): Boolean {
            return oldItem.address == newItem.address
        }

        override fun areContentsTheSame(
            oldItem: BluetoothDevice, newItem: BluetoothDevice
        ): Boolean {
            return oldItem == newItem
        }
    }










}
