// FileUtils.kt
package com.vocify.sniffer.util

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FileUtils {


    private const val PREFS_NAME = "sniffer_prefs"
    private const val LAUNCH_COUNT_KEY = "launch_count"


    fun appendToLogFile(context: Context, message: String, fileName: String = "sniffer_logs.txt") {
        saveLogFile(context, fileName, message)
    }

    fun appendToTraceFile(context: Context) {

        saveLogFile(context, "sniffer_stacktrace.txt", getStackTraceLogs())
    }

    fun getStackTraceLogs(): String {
        return try {
            val process = Runtime.getRuntime().exec("logcat -d")
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val log = StringBuilder()
            var line: String?

            while (reader.readLine().also { line = it } != null) {
                if (line!!.contains(
                        "Bluetooth",
                        ignoreCase = true
                    ) || line!!.contains("com.vocify.sniffer")
                ) {
                    log.appendLine(line)
                }
            }
            Runtime.getRuntime().exec("logcat -c")

            log.toString()
        } catch (e: IOException) {
            "Error reading logcat: ${e.message}"
        }
    }


    fun saveLogFile(context: Context, fileName: String, content: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

            // Find existing file
            val fileUri = resolver.query(
                collection,
                arrayOf(MediaStore.Downloads._ID),
                "${MediaStore.Downloads.DISPLAY_NAME} = ?",
                arrayOf(fileName),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID))
                    ContentUris.withAppendedId(collection, id)
                } else null
            }

            val validUri = fileUri ?: run {
                // Create new file if not found
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                }
                resolver.insert(collection, values)
            }

            // Make sure file exists before writing
            validUri?.let { uri ->
                try {
                    resolver.openOutputStream(uri, "wa")?.use { outputStream ->
                        outputStream.write(content.toByteArray())
                        outputStream.flush()
                    }
                } catch (e: FileNotFoundException) {
                    Log.e("FileUtils", "❌ File not found for URI: $uri. Possibly deleted.")
                    e.printStackTrace()
                }
            }
        } else {
            // Android 9 and below
            val downloadsDir =
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!downloadsDir.exists()) downloadsDir.mkdirs()
            val file = File(downloadsDir, fileName)
            file.appendText(content)
        }
    }


    fun incrementAppLaunchCount(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val count = prefs.getInt(LAUNCH_COUNT_KEY, 0)
        prefs.edit().putInt(LAUNCH_COUNT_KEY, count + 1).apply()
    }

    fun getAppLaunchCount(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(LAUNCH_COUNT_KEY, 0)
    }




    suspend fun uploadSensorData(context: Context, receivedData: String, param: String): String =
        withContext(Dispatchers.IO) {

            var fileContents = receivedData

                val filename =  getTimestampedFileName()


       //     saveLogFile(context, "sniffer_uploaded_data", fileContents)

            val file = File(context.filesDir, filename)
                file.writeText(fileContents)

                if (!file.exists()) {
                    throw IOException("File not found: $file")
                }

                val fileUri = File(file.absolutePath)

                val client = OkHttpClient()

                val requestBody = fileUri.asRequestBody("text/plain".toMediaType())


                val request = Request.Builder()
                    .url("https://vocify-gateway-8k0j2vig.ew.gateway.dev/predict$param")
                    .post(requestBody)
                    .addHeader("Content-Type", "text/plain")
                    .addHeader(
                        "x-api-key",
                        "AIzaSyD5NbT9eemUOdwrTl5HbJV78tgPR49BY_I"
                    ) // Replace with your token
                    .addHeader("X-Device-ID", "Android-app-test-01")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("Unexpected code $response")
                    }
                    return@withContext response.body?.string() ?: ""
                }



                ""

        }



    fun getTimestampedFileName(): String {


        val dateFormat = SimpleDateFormat("dd_MM_yyyy_HH_mm_ss", Locale.getDefault())
        val date = Date()
        return "data_${dateFormat.format(date)}.txt"
    }



}

