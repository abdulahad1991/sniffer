package com.vocify.sniffer.ui
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.instacart.library.truetime.TrueTime
import com.vocify.sniffer.util.FileUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.system.exitProcess

class SplashActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Install splash screen
        installSplashScreen()

        super.onCreate(savedInstanceState)


        lifecycleScope.launch(Dispatchers.IO) {
            try {
//                TrueTime.build().initialize()
//                val now = TrueTime.now()

                // Switch to Main thread to continue app launch
                withContext(Dispatchers.Main) {
                    // TODO: Move to next activity

//                    val now = TrueTime.now()
//                    if (isTimeTampered(now.time)) {
//                        AlertDialog.Builder(this@SplashActivity)
//                            .setTitle("Invalid Time Detected")
//                            .setMessage("Please correct your device time to continue using the app.")
//                            .setCancelable(false)
//                            .setPositiveButton("Exit") { _, _ -> exitProcess(0) }
//                            .show()
//                    }else {
                        // Simulate a small delay for splash (optional)

                        FileUtils.incrementAppLaunchCount(this@SplashActivity)
                        val count = FileUtils.getAppLaunchCount(this@SplashActivity)


//                        if(count >100){
//
//                        }else {


                            Thread {
                                Thread.sleep(1000) // 1.5 sec
                                runOnUiThread {
                                    startActivity(
                                        Intent(
                                            this@SplashActivity,
                                            MainActivity::class.java
                                        )
                                    )
                                    finish()
                                }
                            }.start()

                       // }
                    }

              //  }

            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {

                }
            }
        }



    }

    fun isTimeTampered(ntpTimeMillis: Long): Boolean {
        val deviceTimeMillis = System.currentTimeMillis()
        val difference = abs(ntpTimeMillis - deviceTimeMillis)
        return difference > TimeUnit.MINUTES.toMillis(2) // > 2 minutes difference
    }
}