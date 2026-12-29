package com.example.ledclock

import android.graphics.Color
import java.util.Locale

data class AlarmItem(
    var hour: Int = 7,
    var minute: Int = 0,
    var duration: Int = 20,
    var active: Boolean = false
)

data class ColorOption(
    val title: String,
    val token: String,
    val color: Int
)

object ClockState {
    var hours: Int = 12
    var minutes: Int = 0
    var brightness: Int = 255
    var clockColor: Int = Color.parseColor("#FF3B30")
    var dotsColor: Int = Color.parseColor("#FF3B30")
    var tempColor: Int = Color.parseColor("#FFA500")
    var tempAuto: Boolean = true

    val requestStatusOnConnect: Boolean = true
    val statusQuery: String = "STATUS"

    val alarms: MutableList<AlarmItem> = MutableList(5) { index ->
        when (index) {
            0 -> AlarmItem(7, 0, 20, false)
            1 -> AlarmItem(7, 30, 30, false)
            2 -> AlarmItem(8, 15, 20, false)
            3 -> AlarmItem(12, 0, 15, false)
            else -> AlarmItem(22, 30, 25, false)
        }
    }

    val colorOptions: List<ColorOption> = listOf(
        ColorOption("Красный", "RED", Color.parseColor("#FF3B30")),
        ColorOption("Оранжевый", "ORANGE", Color.parseColor("#FFA500")),
        ColorOption("Жёлтый", "YELLOW", Color.parseColor("#FFD60A")),
        ColorOption("Зелёный", "GREEN", Color.parseColor("#30D158")),
        ColorOption("Голубой", "CYAN", Color.parseColor("#32D7EE")),
        ColorOption("Синий", "BLUE", Color.parseColor("#0A84FF")),
        ColorOption("Фиолетовый", "MAGENTA", Color.parseColor("#BF5AF2")),
        ColorOption("Белый", "WHITE", Color.parseColor("#F8FAFC"))
    )

    fun parseColorName(raw: String): Int {
        val value = raw.trim().uppercase(Locale.getDefault())
        if (Regex("^#[0-9A-F]{6}$").matches(value)) {
            return try {
                Color.parseColor(value)
            } catch (_: IllegalArgumentException) {
                Color.WHITE
            }
        }
        return when {
            value.contains("RED") || value.contains("КРАСН") -> Color.parseColor("#FF3B30")
            value.contains("ORANGE") || value.contains("ОРАНЖ") -> Color.parseColor("#FFA500")
            value.contains("YELLOW") || value.contains("ЖЕЛТ") || value.contains("ЖЁЛТ") -> Color.parseColor("#FFD60A")
            value.contains("GREEN") || value.contains("ЗЕЛЕН") || value.contains("ЗЕЛЁН") -> Color.parseColor("#30D158")
            value.contains("CYAN") || value.contains("ГОЛУБ") -> Color.parseColor("#32D7EE")
            value.contains("BLUE") || value.contains("СИН") -> Color.parseColor("#0A84FF")
            value.contains("MAGENTA") || value.contains("PURPLE") || value.contains("ФИОЛЕТ") || value.contains("ПУРПУР") -> Color.parseColor("#BF5AF2")
            else -> Color.parseColor("#F8FAFC")
        }
    }

    fun colorToToken(color: Int): String {
        return colorOptions.firstOrNull { it.color == color }?.token
            ?: String.format(Locale.US, "#%06X", 0xFFFFFF and color)
    }

    fun formatTime(hour: Int, minute: Int): String = "TIME=${String.format("%02d", hour)}:${String.format("%02d", minute)}"
    fun formatBrightness(brightness: Int): String = "BRIGHT=$brightness"
    fun formatClockColor(color: Int): String {
        val token = colorToToken(color)
        return "COLOR_CLOCK=$token"
    }
    fun formatDotsColor(color: Int): String {
        val token = colorToToken(color)
        return "COLOR_DOTS=$token"
    }
    fun formatTempColor(color: Int): String {
        val token = colorToToken(color)
        return "COLOR_TEMP=$token"
    }
    fun formatTempAuto(): String = "COLOR_TEMP=AUTO"
    fun formatAlarmOn(index: Int, hour: Int, minute: Int, duration: Int): String = "ALM${index + 1}=${String.format("%02d", hour)}:${String.format("%02d", minute)},$duration"
    fun formatAlarmOff(index: Int): String = "ALM${index + 1}=OFF"
}
