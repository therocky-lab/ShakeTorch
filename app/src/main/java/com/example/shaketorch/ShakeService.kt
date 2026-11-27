package com.example.shaketorch

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.hardware.*
import android.hardware.camera2.CameraManager
import android.os.*
import androidx.core.app.NotificationCompat
import kotlin.math.sqrt

class ShakeService : Service(), SensorEventListener {

    private lateinit var sm: SensorManager
    private lateinit var cam: CameraManager
    private var camId: String? = null
    private var proximity: Sensor? = null
    private var accel: Sensor? = null

    private var torchOn = false
    private var listening = false
    private var inPocket = false
    private val handler = Handler(Looper.getMainLooper())
    private val autoOff = Runnable { setTorch(false) }

    // shake state
    private var peakCount = 0
    private var firstPeak = 0L
    private var lastPeak = 0L
    private var lastToggle = 0L

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_SCREEN_ON -> startListening()
                Intent.ACTION_SCREEN_OFF -> {
                    stopListening()               // sensor band = battery bachat
                    setTorch(false)               // screen off => torch bhi off
                }
            }
        }
    }

    private val torchCb = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(id: String, enabled: Boolean) {
            if (id == camId) {
                torchOn = enabled
                if (!enabled) handler.removeCallbacks(autoOff)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        sm = getSystemService(SENSOR_SERVICE) as SensorManager
        cam = getSystemService(CAMERA_SERVICE) as CameraManager
        accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        proximity = sm.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        camId = cam.cameraIdList.firstOrNull {
            cam.getCameraCharacteristics(it)
                .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
        cam.registerTorchCallback(torchCb, handler)
        registerReceiver(screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_SCREEN_OFF)
        })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val ch = "shake_torch"
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(ch, "Shake Torch", NotificationManager.IMPORTANCE_MIN))
        val n = NotificationCompat.Builder(this, ch)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("Shake Torch active")
            .setContentText("Screen on hone par shake se torch chalegi")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)

        if (getSystemService(PowerManager::class.java).isInteractive) startListening()
        return START_STICKY
    }

    private fun startListening() {
        if (listening) return
        listening = true
        accel?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
        proximity?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    private fun stopListening() {
        if (!listening) return
        listening = false
        sm.unregisterListener(this)
        peakCount = 0
    }

    override fun onSensorChanged(e: SensorEvent) {
        if (e.sensor.type == Sensor.TYPE_PROXIMITY) {
            inPocket = e.values[0] < (proximity?.maximumRange ?: 5f).coerceAtMost(5f)
            return
        }
        if (inPocket) return                         // jeb/bag mein ho to ignore

        val g = sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] +
                e.values[2] * e.values[2]) / SensorManager.GRAVITY_EARTH
        if (g < SHAKE_G) return

        val now = SystemClock.elapsedRealtime()
        if (now - lastPeak < 150) return             // same jhatke ko dobara na ginna
        lastPeak = now
        if (peakCount == 0 || now - firstPeak > 1000) { peakCount = 1; firstPeak = now }
        else peakCount++

        if (peakCount >= 3 && now - lastToggle > 1500) {   // 3 jhatke + cooldown
            peakCount = 0
            lastToggle = now
            setTorch(!torchOn)
        }
    }

    private fun setTorch(on: Boolean) {
        val id = camId ?: return
        if (on && batteryPercent() < MIN_BATTERY) return   // low battery mein on nahi
        try {
            cam.setTorchMode(id, on)
            handler.removeCallbacks(autoOff)
            if (on) {
                val mins = getSharedPreferences("cfg", MODE_PRIVATE).getInt("autoOffMin", 5)
                handler.postDelayed(autoOff, mins * 60_000L)  // auto-off timer
            }
        } catch (_: Exception) { }
    }

    private fun batteryPercent(): Int =
        getSystemService(BatteryManager::class.java)
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

    override fun onAccuracyChanged(s: Sensor?, a: Int) {}
    override fun onBind(i: Intent?): IBinder? = null

    override fun onDestroy() {
        stopListening()
        setTorch(false)
        cam.unregisterTorchCallback(torchCb)
        unregisterReceiver(screenReceiver)
        super.onDestroy()
    }

    companion object {
        const val SHAKE_G = 2.5f      // kam = zyada sensitive
        const val MIN_BATTERY = 10    // % se neeche torch on nahi hogi
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (c.getSharedPreferences("cfg", Context.MODE_PRIVATE).getBoolean("enabled", false))
            c.startForegroundService(Intent(c, ShakeService::class.java))
    }
}
