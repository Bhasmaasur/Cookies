package app.cookies.browser.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import app.cookies.browser.data.BackgroundTone
import app.cookies.browser.data.ColourCode
import app.cookies.browser.ui.theme.accentOf
import app.cookies.browser.ui.theme.browserColors
import app.cookies.browser.ui.theme.contrast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** The Earth on the home page: its land, its sun, and how it's drawn. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GlobeTest {
    private val earth = Earth.of(RuntimeEnvironment.getApplication())
    private fun at(time: String) = Instant.parse(time).toEpochMilli()
    private fun rad(degrees: Float) = degrees * PI / 180
    private fun direction(p: Place) = doubleArrayOf(cos(rad(p.lat)) * sin(rad(p.lon)), sin(rad(p.lat)), cos(rad(p.lat)) * cos(rad(p.lon)))

    /** How high the sun stands at [place], in degrees. At sunrise and sunset that's -0.83: the air bends its light, and it's its upper edge that shows. */
    private fun sunHeight(time: String, place: Place): Double {
        val a = direction(sunAt(at(time))); val b = direction(place)
        return asin(a[0] * b[0] + a[1] * b[1] + a[2] * b[2]) * 180 / PI
    }

    @Test fun theSunIsWhereTheAlmanacHasIt() {
        assertEquals("the March equinox", 0f, sunAt(at("2027-03-20T20:25:00Z")).lat, 0.03f)
        assertEquals("midsummer", 23.44f, sunAt(at("2027-06-21T14:11:00Z")).lat, 0.03f)
        assertEquals("midwinter", -23.44f, sunAt(at("2026-12-21T20:50:00Z")).lat, 0.03f)
        // A sundial is fast in November and slow in February.
        assertEquals(-4.1f, sunAt(at("2026-11-03T12:00:00Z")).lon, 0.1f)
        assertEquals(3.55f, sunAt(at("2027-02-11T12:00:00Z")).lon, 0.1f)
    }

    @Test fun daysBeginAndEndWhenTheyDo() {
        val delhi = Place(28.61f, 77.21f)
        val newYork = Place(40.71f, -74.01f)
        val sydney = Place(-33.87f, 151.21f)
        assertEquals("7:14 in Delhi", -0.83, sunHeight("2027-01-02T01:44:00Z", delhi), 0.4)
        assertEquals("17:36 in Delhi", -0.83, sunHeight("2027-01-02T12:06:00Z", delhi), 0.4)
        assertEquals("7:20 in New York", -0.83, sunHeight("2027-01-02T12:20:00Z", newYork), 0.4)
        assertEquals("16:39 in New York", -0.83, sunHeight("2027-01-02T21:39:00Z", newYork), 0.4)
        assertEquals("7:00 in Sydney, in winter", -0.83, sunHeight("2027-06-20T21:00:00Z", sydney), 0.4)
    }

    private fun isLand(lat: Float, lon: Float): Boolean {
        val p = direction(Place(lat, lon))
        return (0 until earth.size).any { earth.x[it] * p[0] + earth.y[it] * p[1] + earth.z[it] * p[2] > cos(earth.apart * 0.75) }
    }

    @Test fun theLandIsWhereItIs() {
        assertTrue("${earth.size} dots of land", earth.size in 3_900..4_300)
        for ((name, lat, lon) in listOf(
            Triple("Delhi", 28.6f, 77.2f), Triple("Bengaluru", 13f, 77.6f), Triple("London", 51.5f, -0.1f), Triple("Nairobi", -1.3f, 36.8f), Triple("Alice Springs", -23.7f, 133.9f),
            Triple("Brasilia", -15.8f, -47.9f), Triple("Denver", 39.7f, -105f), Triple("the South Pole", -89f, 0f), Triple("Siberia, past 180", 67f, -177f), Triple("Hawaii", 21.3f, -157.9f),
        )) assertTrue(name, isLand(lat, lon))
        for ((name, lat, lon) in listOf(
            Triple("the Pacific", 0f, -140f), Triple("the Atlantic", 30f, -40f), Triple("the Indian Ocean", -30f, 80f), Triple("the Bay of Bengal", 14f, 88f), Triple("the North Pole", 89f, 0f),
            Triple("the Gulf of Mexico", 25f, -90f), Triple("the Southern Ocean", -60f, 100f),
        )) assertTrue(name, !isLand(lat, lon))
        assertTrue("cities are on land, and not everywhere", earth.lights.count { it.toInt() == 2 } in 200..350)
    }

    @Test fun itBeginsWithThePhonesOwnSide() {
        assertEquals(82.5f, homeSide(TimeZone.getTimeZone("Asia/Kolkata")).lon, 0.01f)
        assertEquals(-75f, homeSide(TimeZone.getTimeZone("America/New_York")).lon, 0.01f)
        assertEquals(-150f, homeSide(TimeZone.getTimeZone("Pacific/Kiritimati")).lon, 0.01f)
        for (id in TimeZone.getAvailableIDs()) assertTrue(id, homeSide(TimeZone.getTimeZone(id)).lon in -180f..180f)
    }

    @Test fun whatIsUnderTheFingerGoesAlong() {
        val turn = Turn(Place(0f, 10f))
        turn.move(Offset(100f, 0f), 100f) // one radius to the right, at the middle: 57 degrees
        assertEquals(10f - 57.3f, turn.lon, 0.1f)
        turn.move(Offset(0f, 50f), 100f)
        assertEquals("down brings the north into view", 28.6f, turn.lat, 0.1f)
        repeat(20) { turn.move(Offset(90f, 90f), 100f) }
        assertEquals("never over the pole", 85f, turn.lat, 0.001f)
        assertTrue("and round and round", turn.lon in -180f..180f)
        repeat(40) { turn.move(Offset(0f, -90f), 100f) }
        assertEquals(-85f, turn.lat, 0.001f)
    }

    private val side = 400
    private fun draw(mark: Color, dark: Boolean, front: Place, time: String): Bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888).also {
        GlobePainter(earth, mark, dark).paint(Canvas(it), side / 2f, side / 2f, side / 2f, front.lat, front.lon, sunAt(at(time)))
    }

    /** The colour at [place] on a picture with [front] in the middle; null on the far side. */
    private fun Bitmap.at(place: Place, front: Place): Color? {
        val turn = rad(place.lon - front.lon)
        val x = cos(rad(place.lat)) * sin(turn)
        val y = cos(rad(front.lat)) * sin(rad(place.lat)) - sin(rad(front.lat)) * cos(rad(place.lat)) * cos(turn)
        val z = sin(rad(front.lat)) * sin(rad(place.lat)) + cos(rad(front.lat)) * cos(rad(place.lat)) * cos(turn)
        return if (z < 0.1) null else Color(getPixel(((1 + x) * side / 2).toInt(), ((1 - y) * side / 2).toInt()))
    }

    /** Looked at all round and all day: the sea is light where the sun is up, and dark where it isn't. */
    @Test fun dayAndNightAreWhereTheyAre() {
        val seas = listOf(Place(14f, 88f), Place(-30f, 80f), Place(0f, -140f), Place(30f, -40f), Place(-20f, -10f), Place(30f, 160f), Place(-55f, -120f))
        var days = 0; var nights = 0
        for (time in listOf("2027-01-02T06:30:00Z", "2027-01-02T12:06:00Z", "2027-01-01T20:00:00Z", "2027-06-21T00:00:00Z", "2027-09-10T17:45:00Z"))
            for (front in listOf(Place(20f, 82.5f), Place(-10f, -120f), Place(50f, -20f), Place(-60f, 150f))) {
                val picture = draw(Color(0xFF2A82D8), false, front, time)
                for (sea in seas) {
                    val light = picture.at(sea, front)?.luminance() ?: continue
                    val height = sunHeight(time, sea)
                    if (height > 10) { days++; assertTrue("$time $sea from $front: day, $light", light > 0.17f) }
                    if (height < -10) { nights++; assertTrue("$time $sea from $front: night, $light", light < 0.08f) }
                }
            }
        assertTrue("$days by day, $nights at night", days > 15 && nights > 15)
    }

    @Test fun citiesAreLitAtNight() {
        val delhi = Place(28.6f, 77.2f)
        fun brightest(time: String, mark: Color): Float {
            val picture = draw(mark, false, delhi, time)
            return (190..210).maxOf { x -> (190..210).maxOf { y -> Color(picture.getPixel(x, y)).luminance() } }
        }
        assertTrue(brightest("2027-01-01T20:00:00Z", Color(0xFF2A82D8)) > 0.6f)
        // The middle of the Sahara has none.
        val sahara = Place(23f, 12f)
        val dark = draw(Color(0xFF2A82D8), false, sahara, "2027-01-02T00:00:00Z")
        assertTrue((190..210).all { x -> (190..210).all { y -> Color(dark.getPixel(x, y)).luminance() < 0.2f } })
    }

    /** One colour and its shades, the one of the look, in every look and every theme, and always easy to tell from the page. */
    @Test fun itHasTheColourOfTheLook() {
        val front = Place(20f, 82.5f)
        for (icon in CookieIcon.entries) for ((dark, night) in listOf(false to false, true to false, true to true)) {
            val c = browserColors(dark, night, accentOf(ColourCode.DEFAULT_ACCENT, icon.look, dark), BackgroundTone.DEFAULT, look = icon.look)
            val name = "${icon.name}, dark $dark, night $night"
            val (_, a, b) = c.mark.convert(ColorSpaces.Oklab)
            val grey = hypot(a, b) < 0.02f
            val picture = draw(c.mark, dark, front, "2027-01-02T12:06:00Z")
            for (x in 20 until side step 9) for (y in 20 until side step 9) {
                if (hypot(x - side / 2f, y - side / 2f) > side * 0.47f) continue
                val (_, a2, b2) = Color(picture.getPixel(x, y)).convert(ColorSpaces.Oklab)
                if (grey) assertTrue("$name: grey stays grey", hypot(a2, b2) < 0.03f)
                else if (hypot(a2, b2) > 0.03f) {
                    val off = abs(atan2(b2, a2) - atan2(b, a)).let { if (it > PI) 2 * PI - it else it.toDouble() }
                    assertTrue("$name: another colour at $x, $y, $off", off < 0.45)
                }
            }
            val sea = requireNotNull(picture.at(Place(-10f, 65f), front))
            assertTrue("$name: shows on the page, ${contrast(sea, c.background)}", contrast(sea, c.background) > 1.8f)
        }
    }

    /** It's drawn at every step of a turn: that has to stay far below the time a fast screen has for one picture. */
    @Test fun itIsLightToDraw() {
        val picture = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture)
        val painter = GlobePainter(earth, Color(0xFF2A82D8), false)
        val sun = sunAt(at("2027-01-02T12:06:00Z"))
        val times = (0 until 120).map { i -> val t = System.nanoTime(); painter.paint(canvas, 200f, 200f, 200f, 20f, i * 3f, sun); (System.nanoTime() - t) / 1e6 }.sorted()
        println("the Earth takes ${times[60]} ms to draw here, without a graphics chip; at most ${times.last()}")
        assertTrue("${times[60]} ms", times[60] < 40)
    }
}
