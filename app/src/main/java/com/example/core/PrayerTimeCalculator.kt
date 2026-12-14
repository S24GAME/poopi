package com.example.core

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.*

data class PrayerTimesDay(
    val locationLabel: String,
    val fajr: String,
    val sunrise: String,
    val dhuhr: String,
    val asr: String,
    val maghrib: String,
    val isha: String
)

object PrayerTimeCalculator {
    data class CityPreset(val name: String, val lat: Double, val lng: Double)

    val presets = listOf(
        CityPreset("Dhaka", 23.8103, 90.4125),
        CityPreset("Karachi", 24.8607, 67.0011),
        CityPreset("Makkah", 21.3891, 39.8579),
        CityPreset("London", 51.5072, -0.1276),
        CityPreset("New York", 40.7128, -74.0060)
    )

    fun calculate(lat: Double, lng: Double, locationLabel: String): PrayerTimesDay {
        val cal = Calendar.getInstance()
        val tzHours = TimeZone.getDefault().getOffset(cal.timeInMillis) / 3600000.0
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)

        val jd = julianDate(year, month, day) - lng / (15.0 * 24.0)
        val d = jd - 2451545.0

        val g = Math.toRadians((357.529 + 0.98560028 * d) % 360.0)
        val q = (280.459 + 0.98564736 * d) % 360.0
        val l = Math.toRadians((q + 1.915 * sin(g) + 0.020 * sin(2 * g)) % 360.0)
        val e = Math.toRadians(23.439 - 0.00000036 * d)

        val decl = asin(sin(e) * sin(l))
        val ra = Math.toDegrees(atan2(cos(e) * sin(l), cos(l))) / 15.0
        val eqTime = q / 15.0 - fixHour(ra)

        val solarNoon = 12.0 + tzHours - lng / 15.0 - eqTime
        val sunrise = solarNoon - sunAngleTime(0.833, lat, decl)
        val sunset = solarNoon + sunAngleTime(0.833, lat, decl)
        val fajr = solarNoon - sunAngleTime(18.0, lat, decl)
        val isha = solarNoon + sunAngleTime(18.0, lat, decl)
        val asr = solarNoon + asrTime(1.0, lat, decl)

        return PrayerTimesDay(
            locationLabel = locationLabel,
            fajr = formatTime(fajr),
            sunrise = formatTime(sunrise),
            dhuhr = formatTime(solarNoon + 0.03),
            asr = formatTime(asr),
            maghrib = formatTime(sunset + 0.02),
            isha = formatTime(isha)
        )
    }

    private fun sunAngleTime(angle: Double, lat: Double, decl: Double): Double {
        val latRad = Math.toRadians(lat)
        val top = -sin(Math.toRadians(angle)) - sin(latRad) * sin(decl)
        val bot = cos(latRad) * cos(decl)
        val cosVal = (top / bot).coerceIn(-0.999, 0.999)
        return Math.toDegrees(acos(cosVal)) / 15.0
    }

    private fun asrTime(factor: Double, lat: Double, decl: Double): Double {
        val latRad = Math.toRadians(lat)
        val angle = -atan(1.0 / (factor + tan(abs(latRad - decl))))
        val top = sin(angle) - sin(latRad) * sin(decl)
        val bot = cos(latRad) * cos(decl)
        val cosVal = (top / bot).coerceIn(-0.999, 0.999)
        return Math.toDegrees(acos(cosVal)) / 15.0
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun fixHour(a: Double): Double {
        var res = a - 24.0 * floor(a / 24.0)
        if (res < 0) res += 24.0
        return res
    }

    private fun formatTime(hoursInput: Double): String {
        val hNorm = fixHour(hoursInput + 0.5 / 60.0)
        val hours = floor(hNorm).toInt()
        val minutes = floor((hNorm - hours) * 60.0).toInt()
        val amPm = if (hours >= 12) "PM" else "AM"
        val h12 = when {
            hours == 0 -> 12
            hours > 12 -> hours - 12
            else -> hours
        }
        return String.format(Locale.US, "%02d:%02d %s", h12, minutes, amPm)
    }
}
