package com.vocify.sniffer.data.repository
import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.annotation.RequiresPermission
import androidx.core.app.ActivityCompat
import androidx.lifecycle.MutableLiveData
import com.vocify.sniffer.util.BleManager

class BLERepository(private val context: Context) {

    val scannedDevices = MutableLiveData<List<BluetoothDevice>>()
    val logs = MutableLiveData<MutableList<String>>(mutableListOf())
    val connectionStatus = MutableLiveData<Boolean>()
    val receivedLogs = MutableLiveData<MutableList<String>>(mutableListOf())

    private val foundDevices = mutableListOf<BluetoothDevice>()
    private var bluetoothLeScanner: BluetoothLeScanner? = null
    private var scanCallback: ScanCallback? = null

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences("device_names", Context.MODE_PRIVATE)
    }

    /** Save a custom name for a device */
    fun saveCustomName(macAddress: String, name: String) {
        prefs.edit().putString(macAddress, name).apply()
    }

    /** Get a saved custom name for a device */
    fun getSavedName(macAddress: String): String? {
        return prefs.getString(macAddress, null)
    }

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun connect(context: Context, device: BluetoothDevice) {
        BleManager.connectToDevice(context, device) {
            logs.value?.add("Connected to: ${device.address}")
            connectionStatus.postValue(true)
        }
    }

//    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
//    fun sendCommand(command: String) {
//        // Send via BleManager
//        BleManager.sendCommand(command.toByteArray())
//        logs.value?.add("Sent: $command")
//        receivedLogs.value?.add("Sent: $command")
//    }

    @RequiresPermission(allOf = [Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN])
    fun disconnect() {
        stopScan()
        BleManager.disconnect()

        scannedDevices.postValue(emptyList())
        logs.value?.add("Disconnected")
        connectionStatus.postValue(false)
    }

    @SuppressLint("MissingPermission")
    @RequiresPermission(Manifest.permission.BLUETOOTH_SCAN)
    fun startScan(context: Context) {
        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val bluetoothAdapter = bluetoothManager.adapter
        bluetoothLeScanner = bluetoothAdapter.bluetoothLeScanner

        foundDevices.clear()

        scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device
                if (ActivityCompat.checkSelfPermission(
                        context,
                        Manifest.permission.BLUETOOTH_CONNECT
                    ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) return

                // Pick the best available name
                val advertisedName = result.scanRecord?.deviceName
                val savedName = getSavedName(device.address)

                val finalName = savedName ?: advertisedName ?: device.name
                val displayName = finalName ?: "*******"

//                foundDevices.clear();
                if (!foundDevices.any { it.address == device.address }
//                    device.address == "CO:B8:C8:4B:EB:14" || device.address == "C0:B8:C8:4B:EB:14"

                ) {
                    foundDevices.add(device)
                    scannedDevices.postValue(foundDevices.toList())
                    val manufacturerData = result.scanRecord?.getManufacturerSpecificData(0xFFFF)
                    Log.e("Found Devices: ", "$displayName - ${device.address}")
                    Log.e("Found manufacturerData: ", "$displayName - ${manufacturerData}")
                    Log.e("Total Devices: ", "${foundDevices.size}")
                }
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                for (result in results) {
                    val device = result.device
                    if (!foundDevices.any { it.address == device.address }) {
                        foundDevices.add(device)
                    }
                }
                scannedDevices.postValue(foundDevices.toList())
            }

            override fun onScanFailed(errorCode: Int) {
                Log.e("BLE", "Scan failed: $errorCode")
            }
        }

        bluetoothLeScanner?.startScan(scanCallback)
    }

    @RequiresPermission(Manifest.permission.BLUETOOTH_SCAN)
    fun stopScan() {
        bluetoothLeScanner?.stopScan(scanCallback)
        scannedDevices.postValue(emptyList())
    }
}


