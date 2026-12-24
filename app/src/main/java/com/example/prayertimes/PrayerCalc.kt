package com.example.prayertimes

import kotlin.math.*

/** JS-এর PrayerCore.day-এর Kotlin রূপ; ফলাফল দশমিক ঘণ্টা (স্থানীয় সময়) */
object PrayerCalc {
    private val METHODS = mapOf(
        "MWL" to Pair(18.0, 17.0), "Karachi" to Pair(18.0, 18.0), "ISNA" to Pair(15.0, 15.0),
        "Egypt" to Pair(19.5, 17.5), "Makkah" to Pair(18.5, -1.0)
    )

    private fun fix(a: Double, n: Double): Double {
        val v = a - n * floor(a / n)
        return if (v < 0) v + n else v
    }
    private fun rad(d: Double) = d * PI / 180.0
    private fun deg(r: Double) = r * 180.0 / PI

    private fun julian(y0: Int, m0: Int, d: Int): Double {
        var y = y0; var m = m0
        if (m <= 2) { y -= 1; m += 12 }
        val a = y / 100
        val b = 2 - a + a / 4
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + d + b - 1524.5
    }

    private fun sunPos(jd: Double): Pair<Double, Double> {
        val dd = jd - 2451545.0
        val g = fix(357.529 + 0.98560028 * dd, 360.0)
        val q = fix(280.459 + 0.98564736 * dd, 360.0)
        val l = fix(q + 1.915 * sin(rad(g)) + 0.020 * sin(rad(2 * g)), 360.0)
        val e = 23.439 - 0.00000036 * dd
        val ra = fix(deg(atan2(cos(rad(e)) * sin(rad(l)), cos(rad(l)))) / 15.0, 24.0)
        return Pair(deg(asin(sin(rad(e)) * sin(rad(l)))), q / 15.0 - ra)
    }

    fun compute(lat: Double, lng: Double, tz: Double, method: String, y: Int, m: Int, d: Int): Map<String, Double?> {
        val p = METHODS[method] ?: METHODS.getValue("Karachi")
        val (decl, eqt) = sunPos(julian(y, m, d) - lng / 360.0)
        val mid = fix(12 - eqt, 24.0)
        fun at(angle: Double): Double {
            val r = (-sin(rad(angle)) - sin(rad(decl)) * sin(rad(lat))) / (cos(rad(decl)) * cos(rad(lat)))
            return if (r < -1 || r > 1) Double.NaN else deg(acos(r)) / 15.0
        }
        fun asrAngle(f: Double) = -deg(atan(1.0 / (f + tan(rad(abs(lat - decl))))))
        val adj = tz - lng / 15.0
        val ss = mid + at(0.833)
        val t = mapOf(
            "fajr" to mid - at(p.first), "sunrise" to mid - at(0.833), "dhuhr" to mid + 1.0 / 60.0,
            "asr" to mid + at(asrAngle(1.0)), "asrH" to mid + at(asrAngle(2.0)), "maghrib" to ss,
            "isha" to if (p.second < 0) ss + 1.5 else mid + at(p.second)
        )
        return t.mapValues { (_, v) -> if (v.isFinite()) fix(v + adj, 24.0) else null }
    }
}
