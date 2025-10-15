package com.vocify.sniffer.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.vocify.sniffer.R

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, ListFragment())
            .commit()
    }
}