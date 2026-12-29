package com.example.ledclock

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var btHelper: BluetoothManagerHelper
    private lateinit var btnConnect: Button
    private lateinit var tvHours: TextView
    private lateinit var tvDots: TextView
    private lateinit var tvMinutes: TextView
    private lateinit var tvTemp: TextView
    private lateinit var alarmsContainer: LinearLayout

    private val alarmTextViews = arrayOfNulls<TextView>(5)
    private val alarmSwitches = arrayOfNulls<Switch>(5)
    private var dotsVisible = true
    private val handler = Handler(Looper.getMainLooper())
    private val alarmLineRegex = Regex("""^Будильник\s+([1-5]):\s*(\d{1,2}):(\d{1,2}).*?(?:,\s*(\d+))?$""")

    private val dotsRunnable = object : Runnable {
        override fun run() {
            dotsVisible = !dotsVisible
            val alpha = (0.35f + 0.65f * (ClockState.brightness / 255f)).coerceIn(0.35f, 1f)
            tvDots.setTextColor(if (dotsVisible) ClockState.dotsColor else Color.parseColor("#1A1F29"))
            tvHours.alpha = alpha
            tvMinutes.alpha = alpha
            tvDots.alpha = alpha
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        btnConnect = findViewById(R.id.btnConnect)
        tvHours = findViewById(R.id.tvHours)
        tvDots = findViewById(R.id.tvDots)
        tvMinutes = findViewById(R.id.tvMinutes)
        tvTemp = findViewById(R.id.tvTemp)
        alarmsContainer = findViewById(R.id.alarmsContainer)

        btHelper = BluetoothManagerHelper(
            context = this,
            onConnectionStatus = { success, msg ->
                btnConnect.text = msg
                btnConnect.setBackgroundColor(Color.parseColor(if (success) "#2E7D32" else "#C62828"))
                if (success && ClockState.requestStatusOnConnect && ClockState.statusQuery.isNotBlank()) {
                    btHelper.sendCommand(ClockState.statusQuery)
                }
            },
            onLineReceived = { line -> parseArduinoLine(line) }
        )

        buildAlarmsList()
        applyColorsToUI()
        setupListeners()
        handler.postDelayed(dotsRunnable, 1000)
    }

    private fun setupListeners() {
        btnConnect.setOnClickListener {
            if (btHelper.isConnected()) {
                AlertDialog.Builder(this)
                    .setTitle("Bluetooth подключён")
                    .setMessage("Отключиться от часов или выбрать другое устройство?")
                    .setPositiveButton("Выбрать другое") { _, _ ->
                        btHelper.disconnect()
                        checkPermissionsAndConnect()
                    }
                    .setNegativeButton("Отключить") { _, _ ->
                        btHelper.disconnect()
                        btnConnect.text = "Подключиться к часам"
                        btnConnect.setBackgroundColor(Color.parseColor("#C62828"))
                    }
                    .setNeutralButton("Отмена", null)
                    .show()
            } else {
                checkPermissionsAndConnect()
            }
        }

        findViewById<LinearLayout>(R.id.layoutClockPreview).setOnClickListener {
            ClockDialogs.showClockEdit(
                context = this,
                btHelper = btHelper,
                onTimeChanged = { h, m ->
                    ClockState.hours = h
                    ClockState.minutes = m
                    tvHours.text = String.format(Locale.US, "%02d", h)
                    tvMinutes.text = String.format(Locale.US, "%02d", m)
                },
                onColorsChanged = { applyColorsToUI() }
            )
        }

        tvTemp.setOnClickListener {
            ClockDialogs.showTempEdit(this, btHelper) {
                tvTemp.setTextColor(ClockState.tempColor)
            }
        }
    }

    private fun buildAlarmsList() {
        alarmsContainer.removeAllViews()
        for (i in 0 until 5) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundColor(Color.parseColor("#161C27"))
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 0, dp(10)) }
            }

            val tvAlarm = TextView(this).apply {
                setTextColor(Color.WHITE)
                textSize = 16f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    ClockDialogs.showAlarmEdit(this@MainActivity, i, btHelper) {
                        updateAlarmRowUI(i)
                    }
                }
            }

            val swAlarm = Switch(this).apply {
                setOnCheckedChangeListener { _, isChecked ->
                    if (tag == "ignore") return@setOnCheckedChangeListener
                    val a = ClockState.alarms[i]
                    a.active = isChecked
                    if (isChecked) {
                        btHelper.sendCommand(ClockState.formatAlarmOn(i, a.hour, a.minute, a.duration))
                    } else {
                        btHelper.sendCommand(ClockState.formatAlarmOff(i))
                    }
                }
            }

            alarmTextViews[i] = tvAlarm
            alarmSwitches[i] = swAlarm
            row.addView(tvAlarm)
            row.addView(swAlarm)
            alarmsContainer.addView(row)
            updateAlarmRowUI(i)
        }
    }

    private fun parseArduinoLine(rawLine: String) {
        val line = rawLine.trim()
        when {
            line.startsWith("Текущее время: ") -> {
                val p = line.removePrefix("Текущее время: ").trim().split(":")
                if (p.size == 2) {
                    val h = p[0].toIntOrNull()?.coerceIn(0, 23) ?: return
                    val m = p[1].toIntOrNull()?.coerceIn(0, 59) ?: return
                    ClockState.hours = h
                    ClockState.minutes = m
                    tvHours.text = String.format(Locale.US, "%02d", h)
                    tvMinutes.text = String.format(Locale.US, "%02d", m)
                }
            }
            line.startsWith("Температура: ") -> {
                tvTemp.text = line.removePrefix("Температура: ").trim()
            }
            line.startsWith("Текущая яркость: ") -> {
                ClockState.brightness = (line.removePrefix("Текущая яркость: ").trim().toIntOrNull() ?: 255).coerceIn(0, 255)
            }
            line.startsWith("Цвет часов: ") -> {
                ClockState.clockColor = ClockState.parseColorName(line.removePrefix("Цвет часов: ").trim())
                applyColorsToUI()
            }
            line.startsWith("Цвет точек: ") -> {
                ClockState.dotsColor = ClockState.parseColorName(line.removePrefix("Цвет точек: ").trim())
                applyColorsToUI()
            }
            line.startsWith("Цвет температуры: ") -> {
                val v = line.removePrefix("Цвет температуры: ").trim()
                ClockState.tempAuto = v.contains("AUTO", ignoreCase = true)
                ClockState.tempColor = if (ClockState.tempAuto) {
                    Color.parseColor("#FFA500")
                } else {
                    ClockState.parseColorName(v)
                }
                tvTemp.setTextColor(ClockState.tempColor)
            }
            line.startsWith("Будильник ") -> {
                val match = alarmLineRegex.find(line) ?: return
                val idx = (match.groupValues[1].toIntOrNull() ?: return) - 1
                if (idx in 0..4) {
                    val hour = (match.groupValues[2].toIntOrNull() ?: 7).coerceIn(0, 23)
                    val minute = (match.groupValues[3].toIntOrNull() ?: 0).coerceIn(0, 59)
                    val duration = (match.groupValues[4].toIntOrNull() ?: 20).coerceIn(1, 300)
                    val a = ClockState.alarms[idx]
                    a.hour = hour
                    a.minute = minute
                    a.duration = duration
                    a.active = line.contains("[ВКЛ]", ignoreCase = true)
                    updateAlarmRowUI(idx)
                }
            }
        }
    }

    private fun applyColorsToUI() {
        tvHours.setTextColor(ClockState.clockColor)
        tvMinutes.setTextColor(ClockState.clockColor)
        tvDots.setTextColor(ClockState.dotsColor)
        tvTemp.setTextColor(ClockState.tempColor)
    }

    private fun updateAlarmRowUI(i: Int) {
        val a = ClockState.alarms[i]
        alarmTextViews[i]?.text = String.format(
            Locale.US,
            "Будильник %d:  %02d:%02d  (%d сек)",
            i + 1,
            a.hour,
            a.minute,
            a.duration
        )
        alarmSwitches[i]?.apply {
            tag = "ignore"
            isChecked = a.active
            tag = null
        }
    }

    private fun checkPermissionsAndConnect() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val needConnect = ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            ) != PackageManager.PERMISSION_GRANTED
            val needScan = ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_SCAN
            ) != PackageManager.PERMISSION_GRANTED
            if (needConnect || needScan) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN),
                    REQUEST_BT_PERMISSIONS
                )
                return
            }
        }
        showDeviceDialog()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_BT_PERMISSIONS) {
            val granted = grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }
            if (granted) {
                showDeviceDialog()
            } else {
                Toast.makeText(this, "Для подключения к часам нужно разрешение Bluetooth", Toast.LENGTH_LONG).show()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun showDeviceDialog() {
        val list = btHelper.getPairedDevices()
        if (list == null) {
            Toast.makeText(this, "Включите Bluetooth на телефоне", Toast.LENGTH_SHORT).show()
            return
        }
        if (list.isEmpty()) {
            Toast.makeText(this, "Нет сопряжённых устройств. Сначала выполните сопряжение с HC-05/HC-06 в настройках телефона.", Toast.LENGTH_LONG).show()
            return
        }
        val names = list.map { "${it.name ?: "Устройство"}\n${it.address}" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Выберите модуль часов")
            .setItems(names) { _, which ->
                btnConnect.text = "Подключение..."
                btnConnect.setBackgroundColor(Color.parseColor("#D97706"))
                btHelper.connect(list[which])
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        btHelper.disconnect()
    }

    companion object {
        private const val REQUEST_BT_PERMISSIONS = 101
    }
}
