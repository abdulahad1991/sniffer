package com.vocify.sniffer.viewmodel

import android.Manifest
import android.app.Application
import android.bluetooth.BluetoothDevice
import android.content.Context
import androidx.annotation.RequiresPermission
import androidx.lifecycle.AndroidViewModel
import com.vocify.sniffer.data.repository.BLERepository

class BLEViewModel(application: Application) : AndroidViewModel(application) {

    // Pass application context to repository
    private val bleRepository = BLERepository(application.applicationContext)

    val scannedDevices = bleRepository.scannedDevices
    val connectionStatus = bleRepository.connectionStatus
    val receivedLogs = bleRepository.receivedLogs

    @RequiresPermission(Manifest.permission.BLUETOOTH_SCAN)
    fun startScan(context: Context) = bleRepository.startScan(context)

    @RequiresPermission(Manifest.permission.BLUETOOTH_SCAN)
    fun stopScan() = bleRepository.stopScan()

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun connectToDevice(context: Context, device: BluetoothDevice) {
        bleRepository.connect(context, device)
    }

    @RequiresPermission(allOf = [Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN])
    fun disconnectDevice() {
        bleRepository.disconnect()
    }

//    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
//    fun sendCommand(command: String) {
//        bleRepository.sendCommand(command)
//    }

    fun clearScannedDevices() {
        bleRepository.scannedDevices.postValue(emptyList())
    }
}


