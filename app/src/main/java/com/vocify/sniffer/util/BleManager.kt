package com.vocify.sniffer.util

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.RequiresPermission
import java.nio.charset.StandardCharsets
import java.util.LinkedList
import java.util.Queue
import java.util.UUID


/**
 * Simple BLE Manager that automatically:
 * 1. Connects to any BLE device
 * 2. Discovers and enables all readable/writable characteristics
 * 3. Listens for incoming data
 * 4. Provides simple write functionality
 */
object BleManager {

    private var bluetoothGatt: BluetoothGatt? = null
    private var writeCharacteristic: BluetoothGattCharacteristic? = null
    private val readableCharacteristics = mutableMapOf<UUID, BluetoothGattCharacteristic>()
    private val readQueue: Queue<BluetoothGattCharacteristic> = LinkedList()
    private var isReading = false
    private lateinit var appContext: Context


    // Callbacks
    var onDataReceived: ((String) -> Unit)? = null
    var onDeviceConnected: (() -> Unit)? = null
    var onReadyToWrite: (() -> Unit)? = null

    private val CCC_DESCRIPTOR_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    private var isConnected = false
    private var deviceSetupDone = false

    private val bleBuffer = StringBuilder()


    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun disconnect() {
        bluetoothGatt?.disconnect()
        bluetoothGatt?.close()
        bluetoothGatt = null
        writeCharacteristic = null
        readableCharacteristics.clear()
        isConnected = false
        deviceSetupDone = false
        bleBuffer.setLength(0)   // <— important
    }


    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun connectToDevice(context: Context, device: BluetoothDevice , callback: (BluetoothGatt?) -> Unit) {
        bluetoothGatt = device.connectGatt(context, false, object : BluetoothGattCallback() {

            @SuppressLint("MissingPermission")
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                when {
                    status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED -> {

                        if (!isConnected) {
                            isConnected = true
                            // only run this once
                            gatt.requestMtu(247);
                            //gatt.discoverServices()
                            FileUtils.appendToLogFile(context, "✅ Connected to ${gatt.device.name}")
                            onDeviceConnected?.invoke()
                        }


                    }

                    newState == BluetoothProfile.STATE_DISCONNECTED -> {
                        isConnected = false
                        deviceSetupDone = false
                        FileUtils.appendToLogFile(context, "❌ Disconnected from ${gatt.device.name}")
                    }
                    else -> {
                        FileUtils.appendToLogFile(context, "⚠ Connection failed. Status: $status")
                    }
                }
            }




             @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
             override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    FileUtils.appendToLogFile(context, "MTU set to: " + mtu)
                } else {
                    FileUtils.appendToLogFile(context, "MTU change failed, continuing with default.")
                }
                // Now discover services after MTU is negotiated
                gatt.discoverServices()
            }

            @SuppressLint("MissingPermission")
            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    FileUtils.appendToLogFile(context, "❌ Service discovery failed")
                    return
                }

                if (deviceSetupDone) return
                deviceSetupDone = true
                FileUtils.appendToLogFile(context, "✅ Services discovered. Setting up device...")
                setupDevice(context, gatt)
            }


            override fun onCharacteristicChanged(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray
            ) {
                super.onCharacteristicChanged(gatt, characteristic, value)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {

                    val charUuid = characteristic.uuid.toString()
                    if (value.isNotEmpty()) {
//                        val dataString = String(value, StandardCharsets.UTF_8).trim()
//                        val hex = value.joinToString(" ") { String.format("%02X", it) }
//
//                        FileUtils.appendToLogFile(context, "📥 Received onCharacteristicChangedNew : '$charUuid' (HEX: $hex)")
//                        onDataReceived?.invoke(dataString)

                        processBleData(context,value)
                    }
                    else {
                        FileUtils.appendToLogFile(context, "⚠️ Received onCharacteristicChangedNew null data from ${characteristic.uuid}")
                    }
                }else{
                    @Suppress("DEPRECATION") {
                        super.onCharacteristicChanged(gatt, characteristic)

                        val value = characteristic.value
                        val charUuid = characteristic.uuid.toString()
                        if (value != null) {
//                            val dataString = String(value, StandardCharsets.UTF_8).trim()
//                            val hex = value.joinToString(" ") { String.format("%02X", it) }
//
//                            FileUtils.appendToLogFile(
//                                context,
//                                "📥 Received: '$charUuid' (HEX: $hex)"
//                            )
//                            onDataReceived?.invoke(dataString)


                            processBleData(context,value)
                        } else {
                            FileUtils.appendToLogFile(
                                context,
                                "⚠️ Received null data from ${characteristic.uuid}"
                            )
                        }
                    }
                    FileUtils.appendToLogFile(context, "⚠️ Received onCharacteristicChangedNEW in android 12-")
                }

            }

            override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    FileUtils.appendToLogFile(context, "⚠️ Received onCharacteristicChangedOLD in android 13+")
                    } else {
                    @Suppress("DEPRECATION") {
                        super.onCharacteristicChanged(gatt, characteristic)

                        val value = characteristic.value
                        val charUuid = characteristic.uuid.toString()
                        if (value != null) {
//                            val dataString = String(value, StandardCharsets.UTF_8).trim()
//                            val hex = value.joinToString(" ") { String.format("%02X", it) }
//
//                            FileUtils.appendToLogFile(
//                                context,
//                                "📥 Received: '$charUuid' (HEX: $hex)"
//                            )
//                            onDataReceived?.invoke(dataString)
                            processBleData(context,value)
                        } else {
                            FileUtils.appendToLogFile(
                                context,
                                "⚠️ Received null data from ${characteristic.uuid}"
                            )
                        }
                    }
                }


            }

            override fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
                val statusText = if (status == BluetoothGatt.GATT_SUCCESS) "✅ Write successful" else "❌ Write failed ($status)"
                FileUtils.appendToLogFile(context, statusText)
            }

            override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    FileUtils.appendToLogFile(context, "✅ Notifications enabled")
                    onReadyToWrite?.invoke()
                } else {
                    FileUtils.appendToLogFile(context, "❌ Failed to enable notifications")
                }
            }

            override fun onReliableWriteCompleted(
                gatt: BluetoothGatt?,
                status: Int
            ) {
                super.onReliableWriteCompleted(gatt, status)

                FileUtils.appendToLogFile(context, "✅ onReliableWriteCompleted method call")
            }

//            override fun onCharacteristicRead(
//                gatt: BluetoothGatt,
//                characteristic: BluetoothGattCharacteristic,
//                value: ByteArray,
//                status: Int
//            ) {
//                super.onCharacteristicRead(gatt, characteristic, value, status)
//
//                if (status == BluetoothGatt.GATT_SUCCESS) {
//
//                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
//                        val dataString = value.toString(StandardCharsets.UTF_8).trim()
//                        FileUtils.appendToLogFile(context, "📥 Read onCharacteristicReadNEW: '$dataString'")
//                        onDataReceived?.invoke(dataString)
//                    }else {
//                        FileUtils.appendToLogFile(context, "⚠️ Read onCharacteristicReadNEW in android 12-")
//                    }
//                } else {
//                    FileUtils.appendToLogFile(context, "❌ Read onCharacteristicReadNew failed for: ${characteristic.uuid}")
//                }
//
//
//                isReading = false
//                processNextRead(context)
//
//            }



//            override fun onCharacteristicRead(
//                gatt: BluetoothGatt,
//                characteristic: BluetoothGattCharacteristic,
//                status: Int
//            ) {
//                if (status == BluetoothGatt.GATT_SUCCESS) {
//
//                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
//                        FileUtils.appendToLogFile(context, "⚠️ Read onCharacteristicReadOld in android 13+")
//                    }else {
//                        @Suppress("DEPRECATION") {
//                            val value = characteristic.value
//                            val dataString = value?.toString(StandardCharsets.UTF_8)?.trim() ?: ""
//                            FileUtils.appendToLogFile(context, "📥 Read onCharacteristicReadOld response: '$dataString'")
//                            onDataReceived?.invoke(dataString)
//                        }
//                    }
//                } else {
//                    FileUtils.appendToLogFile(context, "❌ Read onCharacteristicReadOld failed for: ${characteristic.uuid}")
//                }
//
//
//                isReading = false
//                processNextRead(context) // Continue with next queued read
//            }
        })

        callback(bluetoothGatt)
    }

    /**
     * Automatically find and setup the first writable characteristic
     * and enable notifications on all notifiable characteristics
     */
    @SuppressLint("MissingPermission")
    private fun setupDevice(context: Context, gatt: BluetoothGatt) {
        // Microchip UART BLE Service and Characteristics
        val targetServiceUuid = UUID.fromString("49535343-fe7d-4ae5-8fa9-9fafd205e455")
        val rxCharUuid = UUID.fromString("49535343-8841-43f4-a8d4-ecbe34729bb3") // RX (Notify)
        val txCharUuid = UUID.fromString("49535343-1e4d-4bd9-ba61-23c647249616") // TX (Write)

        fun propsToStr(p: Int) = propertiesToString(p)

        // Identify RX (notify/indicate) and TX (write) characteristics
        var rxChar: BluetoothGattCharacteristic? = null
        var txChar: BluetoothGattCharacteristic? = null

        // Prefer the custom service if present, else scan all services
        val targetService = gatt.services.firstOrNull { it.uuid == targetServiceUuid }
        if (targetService != null) {
            FileUtils.appendToLogFile(context, "🎯 Using Microchip UART service: ${targetService.uuid}")

            // Target specific characteristic UUIDs
            rxChar = targetService.getCharacteristic(rxCharUuid)
            txChar = targetService.getCharacteristic(txCharUuid)

            // Log all characteristics for debugging
            targetService.characteristics.forEach { c ->
                FileUtils.appendToLogFile(context, "   ➡ ${c.uuid} | ${propsToStr(c.properties)}")
            }

            if (rxChar != null) {
                FileUtils.appendToLogFile(context, "✅ Found RX characteristic: ${rxChar.uuid}")
            } else {
                FileUtils.appendToLogFile(context, "⚠️ RX characteristic not found, using fallback")
            }

            if (txChar != null) {
                FileUtils.appendToLogFile(context, "✅ Found TX characteristic: ${txChar.uuid}")
            } else {
                FileUtils.appendToLogFile(context, "⚠️ TX characteristic not found, using fallback")
            }

            // Fallback to generic detection if specific UUIDs not found
            if (rxChar == null || txChar == null) {
                targetService.characteristics.forEach { c ->
                    val p = c.properties
                    if (txChar == null && ((p and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                                (p and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0)) {
                        txChar = c
                    }
                    if (rxChar == null && ((p and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ||
                                (p and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0)) {
                        rxChar = c
                    }
                }
            }
        } else {
            FileUtils.appendToLogFile(context, "⚠️ Microchip service not found, scanning all services")
            gatt.services.forEach { s ->
                FileUtils.appendToLogFile(context, "🔍 Service: ${s.uuid}")
                s.characteristics.forEach { c ->
                    FileUtils.appendToLogFile(context, "   ➡ ${c.uuid} | ${propsToStr(c.properties)}")
                    val p = c.properties
                    if (txChar == null && ((p and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                                (p and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0)) {
                        txChar = c
                    }
                    if (rxChar == null && ((p and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ||
                                (p and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0)) {
                        rxChar = c
                    }
                }
            }
        }

        // Set TX (write target)
        writeCharacteristic = txChar ?: rxChar
        writeCharacteristic?.let {
            FileUtils.appendToLogFile(context, "✍️ Write characteristic: ${it.uuid} | ${propsToStr(it.properties)}")
        } ?: run {
            FileUtils.appendToLogFile(context, "⚠️ No writable characteristic found.")
        }

        // Enable notifications/indications ONLY on the chosen RX characteristic
        rxChar?.let { c ->
            val p = c.properties
            if ((p and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) {
                enableNotification(gatt, c)
                FileUtils.appendToLogFile(context, "🔔 Enabling NOTIFY on ${c.uuid}")
            } else if ((p and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) {
                enableIndication(gatt, c)
                FileUtils.appendToLogFile(context, "🔔 Enabling INDICATE on ${c.uuid}")
            }
        } ?: run {
            FileUtils.appendToLogFile(context, "⚠️ No RX (NOTIFY/INDICATE) characteristic found.")
            // If there’s nothing to subscribe to, allow writes anyway
            onReadyToWrite?.invoke()
        }

        // Queue READs only for non-stream, info/config characteristics.
        readableCharacteristics.clear()
        gatt.services.forEach { s ->
            s.characteristics.forEach { c ->
                val isReadable = (c.properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0
                val isRx = (rxChar != null && c.uuid == rxChar!!.uuid)
                if (isReadable && !isRx) readableCharacteristics[c.uuid] = c
            }
        }
        var delay = 0L
        for (c in readableCharacteristics.values) {
            Handler(Looper.getMainLooper()).postDelayed({ readData(context, c) }, delay)
            delay += 400L
        }
    }


    // Helper to convert property bits to readable text
    private fun propertiesToString(properties: Int): String {
        val list = mutableListOf<String>()
        if ((properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0) list.add("READ")
        if ((properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) list.add("WRITE")
        if ((properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) list.add("WRITE_NO_RESPONSE")
        if ((properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) list.add("NOTIFY")
        if ((properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) list.add("INDICATE")
        return list.joinToString(", ")
    }





    /**
     * Send data to the device (uses the automatically discovered write characteristic)
     */
    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun sendData(context: Context, data: String): Boolean {
        val gatt = bluetoothGatt
        val characteristic = writeCharacteristic

        if (gatt == null) {
            FileUtils.appendToLogFile(context, "❌ Not connected to device")
            return false
        }

        if (characteristic == null) {
            FileUtils.appendToLogFile(context, "❌ No writable characteristic available")
            return false
        }

        val bytes = "$data\r\n".toByteArray(StandardCharsets.UTF_8)
        FileUtils.appendToLogFile(context, "📤 Sending: '$data'")

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val status = gatt.writeCharacteristic(characteristic, bytes, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
                status == BluetoothStatusCodes.SUCCESS
            } else {
                @Suppress("DEPRECATION"){
                characteristic.value = bytes
                characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                gatt.writeCharacteristic(characteristic)
                }
                true
            }
        } catch (e: Exception) {
            FileUtils.appendToLogFile(context, "❌ Send failed: ${e.message}")
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun readData(context: Context, characteristic: BluetoothGattCharacteristic) {
        appContext = context.applicationContext
        enqueueRead(context, characteristic)
    }


    @SuppressLint("MissingPermission")
    private fun enqueueRead(context: Context, characteristic: BluetoothGattCharacteristic) {
        readQueue.add(characteristic)
        if (!isReading) {
            processNextRead(context)
        }
    }

    @SuppressLint("MissingPermission")
    private fun processNextRead(context: Context) {
        val nextChar = readQueue.poll() ?: run {
            isReading = false
            return
        }
        isReading = true
        try {
            bluetoothGatt?.readCharacteristic(nextChar)
            FileUtils.appendToLogFile(context, "📤 Read request sent for: ${nextChar.uuid}")
        } catch (e: Exception) {
            FileUtils.appendToLogFile(context, "❌ Read failed: ${e.message}")
            isReading = false
            processNextRead(context) // Move to next queued read
        }
    }

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    private fun enableNotification(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
        gatt.setCharacteristicNotification(characteristic, true)
        val descriptor = characteristic.getDescriptor(CCC_DESCRIPTOR_UUID)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(
                descriptor,
                BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            )
        } else {
            @Suppress("DEPRECATION") {
                descriptor?.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                gatt.writeDescriptor(descriptor)
            }
        }
    }
    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    private fun enableIndication(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {

        gatt.setCharacteristicNotification(characteristic, true)
        val descriptor = characteristic.getDescriptor(CCC_DESCRIPTOR_UUID)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(
                descriptor,
                BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
            )
        } else {
            @Suppress("DEPRECATION") {
                descriptor?.value = BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                gatt.writeDescriptor(descriptor)
            }
        }



    }



    private fun processBleData(context: Context, value: ByteArray) {
        // Always log raw hex (helps if payload is binary)
        val hex = value.joinToString(" ") { String.format("%02X", it) }
        FileUtils.appendToLogFile(context, "📥 RX HEX: $hex")

        // Try text decode without throwing away bytes; many firmwares send ASCII with \r\n
        val chunk = value.toString(Charsets.US_ASCII)
        bleBuffer.append(chunk)

        // Split on CRLF, fall back to LF
        while (true) {
            val eol = bleBuffer.indexOf("\r\n").takeIf { it >= 0 } ?: bleBuffer.indexOf("\n")
            if (eol < 0) break

            val line = bleBuffer.substring(0, eol).trim()
            bleBuffer.delete(0, eol + 1)

            if (line.isNotEmpty()) {
                FileUtils.appendToLogFile(context, "📃 RX LINE: $line")
                onDataReceived?.invoke(line)
            }
        }
    }



}