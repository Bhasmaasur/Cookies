package app.cookies.browser.ui

import android.content.Context
import app.cookies.browser.R
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** A place on the Earth, in degrees: north and east are above 0, south and west below. */
internal data class Place(val lat: Float, val lon: Float)

/**
 * The Earth's land as dots, all about as far apart, in rows from pole to pole. Which ones are land, and where the cities
 * are, comes from res/raw/earth (tools/globe/earth.py writes it). Each is kept as a direction from the Earth's middle:
 * [x] to 90° east, [y] to the North Pole, and [z] to where the equator meets the line through Greenwich.
 */
internal class Earth(file: ByteArray) {
    val x: FloatArray
    val y: FloatArray
    val z: FloatArray
    /** What shines there at night: 2 a city, 1 the edge of a very large one, 0 nothing. */
    val lights: ByteArray
    /** From one dot to the next, for an Earth of radius 1. */
    val apart: Float
    val size get() = x.size

    init {
        val rows = file[0].toInt() and 0xFF
        val counts = IntArray(rows) { (file[1 + it * 2].toInt() and 0xFF shl 8) or (file[2 + it * 2].toInt() and 0xFF) }
        val first = 1 + rows * 2
        fun kind(i: Int) = file[first + i / 4].toInt() shr (i % 4 * 2) and 3
        val land = (0 until counts.sum()).count { kind(it) != 0 }
        x = FloatArray(land); y = FloatArray(land); z = FloatArray(land); lights = ByteArray(land)
        var dot = 0
        var n = 0
        for (row in 0 until rows) {
            val lat = PI / 2 - (row + 0.5) * PI / rows
            for (j in 0 until counts[row]) {
                val kind = kind(dot++)
                if (kind == 0) continue
                // Every other row is moved on by half a step.
                val lon = 2 * PI * (j + row % 2 * 0.5) / counts[row] - PI
                x[n] = (cos(lat) * sin(lon)).toFloat(); y[n] = sin(lat).toFloat(); z[n] = (cos(lat) * cos(lon)).toFloat()
                lights[n++] = (kind - 1).toByte()
            }
        }
        apart = (PI / rows).toFloat()
    }

    companion object {
        @Volatile private var read: Earth? = null
        fun of(context: Context): Earth = read ?: Earth(context.resources.openRawResource(R.raw.earth).use { it.readBytes() }).also { read = it }
    }
}

/**
 * Where the sun stands straight overhead at [ms] (the phone's clock, in milliseconds since 1970). Everything within 90° of it
 * has day. After the Astronomical Almanac's formula for the sun's place, which is right to about a hundredth of a degree.
 */
internal fun sunAt(ms: Long): Place {
    val days = ms / 86_400_000.0 - 10_957.5 // since noon on January 1, 2000
    fun rad(degrees: Double) = degrees % 360.0 * PI / 180
    val way = rad(357.529 + 0.98560028 * days)
    val along = rad(280.459 + 0.98564736 * days + 1.915 * sin(way) + 0.020 * sin(2 * way))
    val tilt = rad(23.439 - 0.00000036 * days)
    val east = atan2(cos(tilt) * sin(along), cos(along))
    val north = asin(sin(tilt) * sin(along))
    // How far the Earth has turned under the stars.
    val turned = rad(280.46061837 + 360.98564736629 * days)
    return Place((north * 180 / PI).toFloat(), wrapped(((east - turned) * 180 / PI).toFloat()))
}

/** A longitude between -180 and 180, however often it has gone round. */
internal fun wrapped(lon: Float): Float = ((lon + 180f) % 360f + 360f) % 360f - 180f

/** The side of the Earth to begin with: the phone's own. Its time zone says how far east that is, so nobody is asked where they are. */
internal fun homeSide(zone: TimeZone = TimeZone.getDefault()) = Place(20f, wrapped(zone.rawOffset / 3_600_000f * 15f))
