package com.example.ledclock

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

object ClockDialogs {

    fun showClockEdit(
        context: Context,
        btHelper: BluetoothManagerHelper,
        onTimeChanged: (Int, Int) -> Unit,
        onColorsChanged: () -> Unit
    ) {
        val scroll = ScrollView(context)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 20), dp(context, 16), dp(context, 20), dp(context, 8))
        }
        scroll.addView(root)

        val timeRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val npHour = NumberPicker(context).apply {
            minValue = 0
            maxValue = 23
            value = ClockState.hours
            setFormatter { String.format("%02d", it) }
        }
        val colon = TextView(context).apply {
            text = " : "
            textSize = 24f
            setPadding(dp(context, 8), 0, dp(context, 8), 0)
        }
        val npMinute = NumberPicker(context).apply {
            minValue = 0
            maxValue = 59
            value = ClockState.minutes
            setFormatter { String.format("%02d", it) }
        }
        timeRow.addView(npHour)
        timeRow.addView(colon)
        timeRow.addView(npMinute)
        root.addView(label(context, "Время часов"))
        root.addView(timeRow)

        val tvBright = label(context, "Яркость: ${ClockState.brightness}")
        val sbBright = SeekBar(context).apply {
            max = 255
            progress = ClockState.brightness
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    tvBright.text = "Яркость: $progress"
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        root.addView(tvBright)
        root.addView(sbBright)

        var selectedClockColor = ClockState.clockColor
        var selectedDotsColor = ClockState.dotsColor

        root.addView(label(context, "Цвет цифр"))
        root.addView(colorPaletteRow(context, selectedClockColor) { selectedClockColor = it })

        root.addView(label(context, "Цвет точек"))
        root.addView(colorPaletteRow(context, selectedDotsColor) { selectedDotsColor = it })

        AlertDialog.Builder(context)
            .setTitle("Настройка часов")
            .setView(scroll)
            .setPositiveButton("Сохранить") { _, _ ->
                val h = npHour.value
                val m = npMinute.value
                val b = sbBright.progress

                ClockState.hours = h
                ClockState.minutes = m
                ClockState.brightness = b
                ClockState.clockColor = selectedClockColor
                ClockState.dotsColor = selectedDotsColor

                btHelper.sendCommand(ClockState.formatTime(h, m))
                btHelper.sendCommand(ClockState.formatBrightness(b))
                btHelper.sendCommand(ClockState.formatClockColor(selectedClockColor))
                btHelper.sendCommand(ClockState.formatDotsColor(selectedDotsColor))

                onTimeChanged(h, m)
                onColorsChanged()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    fun showTempEdit(
        context: Context,
        btHelper: BluetoothManagerHelper,
        onSaved: () -> Unit
    ) {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 20), dp(context, 16), dp(context, 20), dp(context, 8))
        }

        val swAuto = Switch(context).apply {
            text = "Автоматический цвет (AUTO)"
            isChecked = ClockState.tempAuto
            setPadding(0, 0, 0, dp(context, 12))
        }
        root.addView(swAuto)

        var selectedColor = ClockState.tempColor
        root.addView(label(context, "Ручной цвет температуры"))
        root.addView(colorPaletteRow(context, selectedColor) {
            selectedColor = it
            swAuto.isChecked = false
        })

        AlertDialog.Builder(context)
            .setTitle("Цвет температуры")
            .setView(root)
            .setPositiveButton("Сохранить") { _, _ ->
                ClockState.tempAuto = swAuto.isChecked
                if (swAuto.isChecked) {
                    ClockState.tempColor = Color.parseColor("#FFA500")
                    btHelper.sendCommand(ClockState.formatTempAuto())
                } else {
                    ClockState.tempColor = selectedColor
                    btHelper.sendCommand(ClockState.formatTempColor(selectedColor))
                }
                onSaved()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    fun showAlarmEdit(
        context: Context,
        index: Int,
        btHelper: BluetoothManagerHelper,
        onSaved: () -> Unit
    ) {
        val alarm = ClockState.alarms[index]
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 20), dp(context, 16), dp(context, 20), dp(context, 8))
        }

        val timeRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val npHour = NumberPicker(context).apply {
            minValue = 0
            maxValue = 23
            value = alarm.hour
            setFormatter { String.format("%02d", it) }
        }
        val colon = TextView(context).apply {
            text = " : "
            textSize = 24f
            setPadding(dp(context, 8), 0, dp(context, 8), 0)
        }
        val npMinute = NumberPicker(context).apply {
            minValue = 0
            maxValue = 59
            value = alarm.minute
            setFormatter { String.format("%02d", it) }
        }
        timeRow.addView(npHour)
        timeRow.addView(colon)
        timeRow.addView(npMinute)
        root.addView(label(context, "Время срабатывания"))
        root.addView(timeRow)

        val tvDur = label(context, "Длительность сигнала: ${alarm.duration} сек")
        val sbDur = SeekBar(context).apply {
            max = 115
            progress = (alarm.duration - 5).coerceIn(0, 115)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    tvDur.text = "Длительность сигнала: ${progress + 5} сек"
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        root.addView(tvDur)
        root.addView(sbDur)

        AlertDialog.Builder(context)
            .setTitle("Будильник ${index + 1}")
            .setView(root)
            .setPositiveButton("Сохранить") { _, _ ->
                alarm.hour = npHour.value
                alarm.minute = npMinute.value
                alarm.duration = sbDur.progress + 5
                alarm.active = true
                btHelper.sendCommand(ClockState.formatAlarmOn(index, alarm.hour, alarm.minute, alarm.duration))
                onSaved()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun label(context: Context, text: String): TextView {
        return TextView(context).apply {
            this.text = text
            textSize = 14f
            setPadding(0, dp(context, 12), 0, dp(context, 6))
        }
    }

    private fun colorPaletteRow(
        context: Context,
        initialColor: Int,
        onPick: (Int) -> Unit
    ): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(context, 4), 0, dp(context, 8))
        }
        val swatches = mutableListOf<Pair<Int, TextView>>()

        fun refresh(selected: Int) {
            swatches.forEach { (color, view) ->
                view.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                    setStroke(if (color == selected) dp(context, 3) else dp(context, 1), if (color == selected) Color.WHITE else Color.DKGRAY)
                }
            }
        }

        ClockState.colorOptions.forEach { option ->
            val dot = TextView(context).apply {
                val size = dp(context, 30)
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    setMargins(0, 0, dp(context, 8), 0)
                }
                contentDescription = option.title
                setOnClickListener {
                    onPick(option.color)
                    refresh(option.color)
                }
            }
            swatches.add(option.color to dot)
            row.addView(dot)
        }
        refresh(initialColor)
        return row
    }

    private fun dp(context: Context, value: Int): Int {
        return (value * context.resources.displayMetrics.density).toInt()
    }
}
