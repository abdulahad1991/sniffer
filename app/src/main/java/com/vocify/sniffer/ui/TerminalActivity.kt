package com.vocify.sniffer.ui
import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.EditText
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.annotation.RequiresPermission
import androidx.lifecycle.lifecycleScope
import com.vocify.sniffer.R
import com.vocify.sniffer.util.BleManager
import com.vocify.sniffer.util.FileUtils
import com.vocify.sniffer.util.FileUtils.uploadSensorData
import kotlinx.coroutines.launch

class TerminalActivity : ComponentActivity() {


    // api ket AIzaSyD5NbT9eemUOdwrTl5HbJV78tgPR49BY_I
    
    private lateinit var commandInput: EditText
    private lateinit var logTextView: TextView
    private lateinit var logTextView2: TextView
    private lateinit var logTextView3: TextView
    private lateinit var sendButton: Button

    // Row 1 buttons
    private lateinit var button1: Button
    private lateinit var button2: Button
    private lateinit var button3: Button
    private lateinit var button4: Button

    // Row 2 buttons
    private lateinit var button5: Button
    private lateinit var button6: Button
    private lateinit var button7: Button
    private lateinit var button8: Button

    private var commandsToSend = listOf( "#NSTA,60", "#NSTD,60", "#NSAS,0","INFO")

    private var currentCommandIndex = 0

    var device: BluetoothDevice? = null

    private lateinit var logScrollView: ScrollView
    private lateinit var logScrollView2: ScrollView
    private lateinit var logScrollView3: ScrollView


    private val spaceSeparatedPattern = Regex("^[0-9. ]+\$")
    private val commaSeparatedPattern = Regex("^[0-9., ]+$")


    private val sensorDataBuffer = mutableListOf<String>()
    private val LINES_THRESHOLD = 20


    private var selectedOption: String = ""  // Default empty for Bed Bug
    private lateinit var bedBugOption: TextView
    private lateinit var obamaOption: TextView


    @SuppressLint("MissingPermission")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.terminal_layout) // replace with your actual XML file name

        // Initialize views
        commandInput = findViewById(R.id.editTextText)
        logTextView = findViewById(R.id.textView)
        logTextView2 = findViewById(R.id.textView2)
        logTextView3 = findViewById(R.id.textView3)
        sendButton = findViewById(R.id.button)

        button1 = findViewById(R.id.button1)
        button2 = findViewById(R.id.button2)
        button3 = findViewById(R.id.button3)
        button4 = findViewById(R.id.button4)

        button5 = findViewById(R.id.button5)
        button6 = findViewById(R.id.button6)
        button7 = findViewById(R.id.button7)
        button8 = findViewById(R.id.button8)


        logScrollView = findViewById(R.id.logScrollView)
        logScrollView2 = findViewById(R.id.logScrollView2)
        logScrollView3 = findViewById(R.id.logScrollView3)


        // Initialize toggle buttons


        bedBugOption = findViewById(R.id.bedBugOption)
        obamaOption = findViewById(R.id.obamaOption)

        // Default selection = Bed Bug
        setToggleSelection(isObama = false)

        // Click listeners
        bedBugOption.setOnClickListener {
            setToggleSelection(isObama = false)
        }

        obamaOption.setOnClickListener {
            setToggleSelection(isObama = true)
        }


        device = intent.getParcelableExtra("device")




        logTextView.text = "" // at start of onCreate()


        BleManager.onDeviceConnected = {
            runOnUiThread {
                appendLog("✅ Device connected and services discovered.")
            }
        }

        BleManager.onReadyToWrite = {
            runOnUiThread {
                autoSendStartupCommands(this)
                appendLog("✅ Device ready to send commands.")
            }
        }


//        BleManager.onDataReceived = { data ->
//            // Handle incoming data
//
//
//            logTextView2.append("$data\n")
//
//        }



        BleManager.onDataReceived = { data ->


            runOnUiThread {
              //  appendLog("Received: $data")
                logTextView2.append("$data\n")
                logScrollView2.postDelayed({
                    logScrollView2.fullScroll(ScrollView.FOCUS_DOWN)
                }, 100)


                parseIncomingLine(data)
                FileUtils.appendToLogFile(this, "📥 Received from BLE: $data")
                FileUtils.appendToTraceFile(this)
            }

        }

        // Send button click
        sendButton.setOnClickListener {
            val command = commandInput.text.toString()
            if (command.isNotBlank()) {
                appendLog("Sent Command: $command")

                sendAndLogCommand(this, command)
                commandInput.text.clear()
            }
        }

        // Row 1 button clicks
        button1.setOnClickListener {
            appendLog("Sent Command: Exper")
            sendAndLogCommand(this,"Exper")
            }


        button2.setOnClickListener {
            appendLog("Sent Command: Stop")
            sendAndLogCommand(this,"Stop") }
        button3.setOnClickListener {
            appendLog("Sent Command: INFO")
            sendAndLogCommand(this,"INFO")
//            logTextView3.append("DataReceived\n")
//            logScrollView3.postDelayed({
//                logScrollView3.fullScroll(ScrollView.FOCUS_DOWN)
//            }, 100)
        }
        button4.setOnClickListener {
            appendLog("Sent Command: SETTINGS")
            sendAndLogCommand(this,"SETTINGS")


//            val handler = Handler(Looper.getMainLooper())
//
//
//
//            for (i in 0 until dataToSend.size){
//
//                    handler.postDelayed({
//                        parseIncomingLine(dataToSend[i])
//                    }, (i * 1000).toLong())
//
//
//            }


        }

        // Row 2 button clicks
        button5.setOnClickListener {
//            appendLog("Sent Command: HELP")
//            sendAndLogCommand(this,"HELP")


            if(device!=null) {
                BleManager.connectToDevice(this, device!!) {
                    appendLog("Re Connected to: ${device!!.address}")
//                    connectionStatus.postValue(true)
                }
            }
        }
        button6.setOnClickListener {
            appendLog("Sent Command: #NSTA,60")
            sendAndLogCommand(this,"#NSTA,60")
        }

        button7.setOnClickListener { appendLog("Sent Command: #NSTD,60")
            sendAndLogCommand(this,"#NSTD,60")
        }
        button8.setOnClickListener { appendLog("Sent Command: #NSAS,0")
            sendAndLogCommand(this,"#NSAS,0")
        }
    }



    private fun setToggleSelection(isObama: Boolean) {
        if (isObama) {
            selectedOption = "/coffee"
            obamaOption.setBackgroundResource(R.drawable.toggle_right_selected)
            obamaOption.setTextColor(resources.getColor(android.R.color.white, null))

            bedBugOption.setBackgroundResource(R.drawable.toggle_left_unselected)
            bedBugOption.setTextColor(resources.getColor(android.R.color.black, null))
        } else {
            selectedOption = ""
            bedBugOption.setBackgroundResource(R.drawable.toggle_left_selected)
            bedBugOption.setTextColor(resources.getColor(android.R.color.white, null))

            obamaOption.setBackgroundResource(R.drawable.toggle_right_unselected)
            obamaOption.setTextColor(resources.getColor(android.R.color.black, null))
        }

    }



    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    private fun sendAndLogCommand(context: Context ,command: String) {
//        try {
//            // 🟢 Send to BLE device
//            BleManager.sendCommand(command.toByteArray())
//
//            val logEntry = "Sent: $command"
//            appendLog(logEntry)
//
//            // 📝 Append to log file
//            FileUtils.saveLogFile(context, "sniffer_logs.txt", logEntry)
//            FileUtils.saveLogFile(context, "sniffer_stacktrace.txt", FileUtils.getStackTraceLogs())
//
//        } catch (e: Exception) {
//            val error = "Error sending command: ${e.message}"
//            appendLog(error)
//
//            FileUtils.saveLogFile(context, "sniffer_logs.txt", error)
//            FileUtils.saveLogFile(context, "sniffer_stacktrace.txt", FileUtils.getStackTraceLogs())
//        }



//        var dummyCommand = "$command\r\n"
//        val bytes = dummyCommand.toByteArray()



//        FileUtils.appendToLogFile(context,"📤 Sending command: Sent Command: $command")
//        FileUtils.appendToTraceFile(context)

        try {
            val success = BleManager.sendData(context,command)
            if (success) {
                FileUtils.appendToLogFile(context,"✅ Command sent successfully.")
                FileUtils.appendToTraceFile(context)
            } else {
                FileUtils.appendToLogFile(context,"❌ BluetoothGatt or Characteristic is null")
                FileUtils.appendToTraceFile(context)
            }
        } catch (e: Exception) {
            FileUtils.appendToTraceFile(context)
            FileUtils.appendToLogFile(context,"❌ Error sending command: ${e.localizedMessage}")
        }
    }



    /** Helper function to add logs to the text view */
    private fun appendLog(message: String) {
        logTextView.append("$message\n")
        logScrollView.postDelayed({
            logScrollView.fullScroll(ScrollView.FOCUS_DOWN)
        }, 100)
    }

    @SuppressLint("MissingPermission")
    private fun autoSendStartupCommands(context : Context) {
        if (currentCommandIndex >= commandsToSend.size) {
            appendLog("✅ All startup commands sent.")
            FileUtils.appendToLogFile(context,"✅ All startup commands sent.")
            return
        }

        val command = commandsToSend[currentCommandIndex]
        appendLog("Auto Sending: $command")
        FileUtils.appendToLogFile(context,"Auto Sending: $command")
        sendAndLogCommand(this, command)

        // Wait 2 seconds for a response
        logTextView.postDelayed({

                currentCommandIndex++
                autoSendStartupCommands(context)

        }, 1000) // wait 1 seconds per command
    }


    fun parseIncomingLine(line: String) {
        val trimmed = line.trim()

        FileUtils.appendToLogFile(this, "📥 Inside parseIncomingLine")
        when {
            spaceSeparatedPattern.matches(trimmed) && trimmed.contains(" ") -> {
                FileUtils.appendToLogFile(this, "📥 Inside parseIncomingLine with space separated values ")
                handleSpaceData(trimmed)
            }

            // Case 2: comma-separated numbers
            commaSeparatedPattern.matches(trimmed) && trimmed.contains(",") -> {
                FileUtils.appendToLogFile(this, "📥 Inside parseIncomingLine with comma separated values ")
                val cleaned = trimmed.replace(" ", "") // remove any accidental spaces
                handleCommaSeparatedData(cleaned) // your special action
            }

            trimmed == "OK" || trimmed == "WRONG COMMAND" -> {
              //  logCommandResponse(trimmed)
            }
            trimmed.contains("CHANGE_TO_SAMPLE!") -> {
              //  handleShiftChange(trimmed)
            }
            else -> {
              //  logUnknown(trimmed)
            }
        }
    }

    fun handleSpaceData(data: String) {
        // Split by any whitespace, remove empties


        FileUtils.appendToLogFile(this, "📥 Inside handleSensorData")

        val values = data.split(Regex("\\s+")).filter { it.isNotBlank() }

        val sanitisedLine = values.joinToString(" ").replace(" ", ",")



        if (
            sanitisedLine.endsWith(",1")
        ) {


            FileUtils.appendToLogFile(this, "📥 Inside handleSensorData with line end with ,1")
        // Add to buffer
        sensorDataBuffer.add(sanitisedLine)

        // Update UI

        println("Sanitised Line: ${sanitisedLine}")

            FileUtils.appendToLogFile(this, "📥 Inside handleSensorData with total lines ${sanitisedLine}")

        if (sensorDataBuffer.size >= LINES_THRESHOLD) {

            lifecycleScope.launch {
                try {

                    FileUtils.appendToLogFile(this@TerminalActivity, "📥 Inside handleSensorData with total lines ${sanitisedLine}, and api call")
                     val result =
                        uploadSensorData(this@TerminalActivity, sensorDataBuffer.joinToString("\n"),selectedOption)
//                    println("Upload success: $result")

                    FileUtils.appendToLogFile(this@TerminalActivity, "📥 Inside handleSensorData with total lines ${sanitisedLine}, and api result ${result}\n")
                    logTextView3.append("$result\n")
                    logScrollView3.postDelayed({
                        logScrollView3.fullScroll(ScrollView.FOCUS_DOWN)
                    }, 100)

                } catch (e: Exception) {
                    println("Upload failed: ${e.message}")
                    FileUtils.appendToLogFile(this@TerminalActivity, "📥 Inside handleSensorData with total lines ${sanitisedLine}, and api failed ${e.message}\n")
                    logTextView3.append("Upload failed: ${e.message}\n")
                    logScrollView3.postDelayed({
                        logScrollView3.fullScroll(ScrollView.FOCUS_DOWN)
                    }, 100)
                    //  hideLoader()
                }

                sensorDataBuffer.removeAt(0)
                FileUtils.appendToLogFile(this@TerminalActivity, "📥 Inside handleSensorData with total lines after removing 1 ${sanitisedLine}")
            }

//            sendDataToApi(sensorDataBuffer.joinToString("\n"))




        }

    }
        else{
            println("Air Sanitised Line: ${sanitisedLine}")

            FileUtils.appendToLogFile(this@TerminalActivity, "📥 Inside handleSensorData Air Sanitised Line ${sanitisedLine}")
        }
    }


    fun handleCommaSeparatedData(data: String) {


        FileUtils.appendToLogFile(this, "📥 Inside handleSensorData")

//        val values = data.split(Regex("\\s+")).filter { it.isNotBlank() }
//
//        val sanitisedLine = values.joinToString(" ").replace(" ", ",")
//


        if (
            data.endsWith(",1")
        ) {


            FileUtils.appendToLogFile(this, "📥 Inside handleSensorData with line end with ,1")
            // Add to buffer
            sensorDataBuffer.add(data)

            // Update UI

            println("Sanitised Line: ${data}")

            FileUtils.appendToLogFile(this, "📥 Inside handleSensorData with total lines ${data}")

            if (sensorDataBuffer.size >= LINES_THRESHOLD) {

                lifecycleScope.launch {
                    try {

                        FileUtils.appendToLogFile(this@TerminalActivity, "📥 Inside handleSensorData with total lines ${data}, and api call")
                        val result =
                            uploadSensorData(this@TerminalActivity, sensorDataBuffer.joinToString("\n"),selectedOption)
//                    println("Upload success: $result")

                        FileUtils.appendToLogFile(this@TerminalActivity, "📥 Inside handleSensorData with total lines ${data}, and api result ${result}\n")
                        logTextView3.append("$result\n")
                        logScrollView3.postDelayed({
                            logScrollView3.fullScroll(ScrollView.FOCUS_DOWN)
                        }, 100)

                    } catch (e: Exception) {
                        println("Upload failed: ${e.message}")
                        FileUtils.appendToLogFile(this@TerminalActivity, "📥 Inside handleSensorData with total lines ${data}, and api failed ${e.message}\n")
                        logTextView3.append("Upload failed: ${e.message}\n")
                        logScrollView3.postDelayed({
                            logScrollView3.fullScroll(ScrollView.FOCUS_DOWN)
                        }, 100)
                        //  hideLoader()
                    }

                    sensorDataBuffer.removeAt(0)
                    FileUtils.appendToLogFile(this@TerminalActivity, "📥 Inside handleSensorData with total lines after removing 1 ${data}")
                }

//            sendDataToApi(sensorDataBuffer.joinToString("\n"))




            }

        }
        else{
            println("Air Sanitised Line: ${data}")

            FileUtils.appendToLogFile(this@TerminalActivity, "📥 Inside handleSensorData Air Sanitised Line ${data}")
        }

    }


}
