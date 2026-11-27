package com.example.shaketorch

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val prefs = getSharedPreferences("cfg", MODE_PRIVATE)
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)

        val sw = Switch(this).apply {
            text = "Shake se torch (sirf screen on ho tab)"
            isChecked = prefs.getBoolean("enabled", false)
            setOnCheckedChangeListener { _, on ->
                prefs.edit().putBoolean("enabled", on).apply()
                val i = Intent(this@MainActivity, ShakeService::class.java)
                if (on) startForegroundService(i) else stopService(i)
            }
        }

        val options = listOf(1, 2, 5, 10, 15)
        val label = TextView(this).apply { text = "Torch auto-off (minutes):" }
        val spin = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item, options.map { "$it min" })
            setSelection(options.indexOf(prefs.getInt("autoOffMin", 5)).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: android.view.View?, pos: Int, id: Long) {
                    prefs.edit().putInt("autoOffMin", options[pos]).apply()
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }

        val tip = TextView(this).apply {
            text = "\nTip: 3 baar jor se jhatka do. Jeb mein ho (proximity) ya battery 10% se kam ho to torch on nahi hogi."
        }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(48, 48, 48, 48)
            addView(sw); addView(label); addView(spin); addView(tip)
        })
    }
}
