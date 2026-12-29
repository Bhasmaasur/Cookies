package app.cookies.browser.game

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/** A small picture of black and white squares: [INK], [PAPER], or nothing. */
class Bits(val wide: Int, val high: Int, val on: ByteArray = ByteArray(wide * high)) {
    operator fun get(x: Int, y: Int): Byte = if (x in 0 until wide && y in 0 until high) on[y * wide + x] else NONE
    operator fun set(x: Int, y: Int, v: Byte) { on[y * wide + x] = v }

    companion object {
        const val NONE: Byte = 0
        const val INK: Byte = 1
        const val PAPER: Byte = 2

        /** From rows of signs: # is ink, o is paper, a dot is nothing. */
        fun of(rows: String): Bits {
            val lines = rows.trimIndent().trim('\n').lines()
            return Bits(lines[0].length, lines.size).also { b -> lines.forEachIndexed { y, r -> r.forEachIndexed { x, s -> b[x, y] = when (s) { '#' -> INK; 'o' -> PAPER; else -> NONE } } } }
        }
    }
}

/**
 * Everything the game shows, drawn by hand in black and white squares: a cookie is [COOKIE] of them wide, and
 * [ONE] of them make a length of 1 in [CookieRoll], so what you see is as large as what you can run into.
 */
object PixelArt {
    const val ONE = 18
    const val COOKIE = 20

    val mug = Bits.of(
        """
        ############.....
        ############.....
        ##o#########.....
        ##o############..
        ##o##########.##.
        ##o#########...##
        ##o#########...##
        ##o#########...##
        ############...##
        ##o##########.##.
        ############o##..
        ############.....
        ############.....
        .##########......
        ..########.......
        """,
    )

    val milk = Bits.of(
        """
        .....###.....
        .....###.....
        ....#####....
        ...#######...
        ..#########..
        .###########.
        #############
        #############
        ooooooooooooo
        #############
        #############
        ######o######
        ######o######
        #####ooo#####
        ####ooooo####
        ####o#ooo####
        ####o#ooo####
        #####ooo#####
        #############
        #############
        #############
        #############
        """,
    )

    val pin = Bits.of(
        """
        ......##########################......
        .....############################.....
        .....##ooooooooooooooo##oo#######.....
        .###.############################.###.
        ######################################
        ######################################
        ######################################
        .###.############################.###.
        .....############################.....
        .....############################.....
        ......##########################......
        """,
    )

    val butter = Bits.of(
        """
        ....#################...
        ...###################..
        ...###################..
        ...###o###o###o###o###..
        ...###o###o###o###o###..
        ...###################..
        ...###################..
        ...###################..
        ...###################..
        oooooooooooooooooooooooo
        ########################
        .######################.
        """,
    )

    val bottle = Bits.of(
        """
        ...######...
        ...######...
        ...######...
        ...oooooo...
        ....####....
        ....####....
        ....####....
        ....####....
        ....####....
        ....####....
        ...######...
        ..########..
        .##########.
        ############
        ##o#########
        ##o#########
        ##o#########
        ############
        oooooooooooo
        #oooo##oooo#
        #ooo####ooo#
        #oo######oo#
        #ooo####ooo#
        #oooo##oooo#
        oooooooooooo
        ############
        ############
        ############
        .##########.
        """,
    )

    /** Hangs from above on a string. */
    val whisk = Bits.of(
        """
        ......##......
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        .....####.....
        ....######....
        ....######....
        ...########...
        ...#.####.#...
        ...#.####.#...
        ...########...
        ..#.#.##.#.#..
        ..#.#.##.#.#..
        ..#.#.##.#.#..
        .##.#.##.#.##.
        .#..#.##.#..#.
        .#..#.##.#..#.
        .#..#.##.#..#.
        .#.##.##.##.#.
        .#.#..##..#.#.
        ##.#..##..#.##
        #..#..##..#..#
        #..#..##..#..#
        #..#..##..#..#
        #..#..##..#..#
        #..#..##..#..#
        #..#..##..#..#
        ##.#..##..#.##
        .#.#..##..#.#.
        .#.##.##.##.#.
        .#..#.##.#..#.
        .#..#.##.#..#.
        .##.#.##.#.##.
        ..#.#.##.#.#..
        ..###.##.###..
        ...########...
        ...########...
        ....######....
        .....####.....
        """,
    )

    /** A chocolate chip. */
    val chip = Bits.of(
        """
        ....#....
        ....#....
        ...###...
        ...###...
        ..#####..
        .##o####.
        .#o#####.
        #########
        #########
        .#######.
        """,
    )

    /** Sugar icing: it keeps the cookie whole once. */
    val icing = Bits.of(
        """
        ....#####....
        ..##ooooo##..
        .#ooooooooo#.
        .#oooo#oooo#.
        #ooooo#ooooo#
        #oooo###oooo#
        #oo#######oo#
        #oooo###oooo#
        #ooooo#ooooo#
        .#oooo#oooo#.
        .#ooooooooo#.
        ..##ooooo##..
        ....#####....
        """,
    )

    /** Around the cookie while it has icing. */
    val ring = Bits.of(
        """
        .........####.............
        .......###......###.......
        .....###..........###.....
        ....##..............##....
        ...##................##...
        ..##..................##..
        .......................#..
        .......................##.
        ........................#.
        ##......................#.
        #.........................
        #.........................
        #........................#
        #........................#
        #........................#
        #........................#
        ##......................##
        .#......................#.
        .##....................##.
        ..#....................#..
        ..#...................##..
        .....................##...
        ....................##....
        .....###............#.....
        .......###......#.........
        .........########.........
        """,
    )

    val cloud = Bits.of(
        """
        ..........###.....#..........
        ........##...#####.###.......
        .......#..............#......
        ......#...............#......
        ....#.#................###...
        ..##.#....................#..
        .#.........................#.
        .#..........................#
        #...........................#
        .####....########...#########
        """,
    )

    val moon = Bits.of(
        """
        ..........##..........
        ......#####...........
        .....#####............
        ....######............
        ...######.............
        ..#######.............
        .########.............
        .#######..............
        .#######..............
        .####oo##.............
        #####oo##.............
        #########.............
        .#########............
        .#########............
        .###o######...........
        .############.........
        ..##############..##..
        ...######oo########...
        ....##########o###....
        .....############.....
        ......##########......
        ..........##..........
        """,
    )

    // Capital letters, digits and a few signs, five squares wide and seven high.
    private val letters = HashMap<Char, Bits>().apply {
        fun row(names: String, rows: String) {
            val lines = rows.trimIndent().trim('\n').lines().map { it.split(' ') }
            names.split(' ').forEachIndexed { i, n -> put(n[0], Bits.of(lines.joinToString("\n") { it[i] })) }
        }
        row(
            "A B C D E F G H I J K L M",
            """
            .###. ####. .###. ####. ##### ##### .###. #...# ### ..### #...# #.... #...#
            #...# #...# #...# #...# #.... #.... #...# #...# .#. ...#. #..#. #.... ##.##
            #...# #...# #.... #...# #.... #.... #.... #...# .#. ...#. #.#.. #.... #.#.#
            ##### ####. #.... #...# ####. ####. #.### ##### .#. ...#. ##... #.... #.#.#
            #...# #...# #.... #...# #.... #.... #...# #...# .#. ...#. #.#.. #.... #...#
            #...# #...# #...# #...# #.... #.... #...# #...# .#. #..#. #..#. #.... #...#
            #...# ####. .###. ####. ##### #.... .###. #...# ### .##.. #...# ##### #...#
            """,
        )
        row(
            "N O P Q R S T U V W X Y Z",
            """
            #...# .###. ####. .###. ####. .#### ##### #...# #...# #...# #...# #...# #####
            ##..# #...# #...# #...# #...# #.... ..#.. #...# #...# #...# #...# #...# ....#
            #.#.# #...# #...# #...# #...# #.... ..#.. #...# #...# #...# .#.#. .#.#. ...#.
            #..## #...# ####. #...# ####. .###. ..#.. #...# #...# #.#.# ..#.. ..#.. ..#..
            #...# #...# #.... #.#.# #.#.. ....# ..#.. #...# #...# #.#.# .#.#. ..#.. .#...
            #...# #...# #.... #..#. #..#. ....# ..#.. #...# .#.#. ##.## #...# ..#.. #....
            #...# .###. #.... .##.# #...# ####. ..#.. .###. ..#.. #...# #...# ..#.. #####
            """,
        )
        row(
            "0 1 2 3 4 5 6 7 8 9 , . !",
            """
            .###. ..#.. .###. ##### ...#. ##### ..##. ##### .###. .###. .. . #
            #...# .##.. #...# ...#. ..##. #.... .#... ....# #...# #...# .. . #
            #..## ..#.. ....# ..#.. .#.#. ####. #.... ...#. #...# #...# .. . #
            #.#.# ..#.. ...#. ...#. #..#. ....# ####. ..#.. .###. .#### .. . #
            ##..# ..#.. ..#.. ....# ##### ....# #...# .#... #...# ....# .. . #
            #...# ..#.. .#... #...# ...#. #...# #...# .#... #...# ...#. .# . .
            .###. .###. ##### .###. ...#. .###. .###. .#... .###. .##.. #. # #
            """,
        )
    }

    const val LETTER = 7
    private const val SPACE = 3

    /** Each letter of [words] with how far from the start it stands. */
    fun set(words: String): List<Pair<Int, Bits>> {
        var x = 0
        return words.uppercase().mapNotNull { s -> val b = letters[s]; val at = x; x += (b?.wide ?: SPACE) + 1; b?.let { at to it } }
    }

    fun wide(words: String): Int = words.uppercase().sumOf { (letters[it]?.wide ?: SPACE) + 1 } - 1

    /**
     * Any cookie in black and white, [n] squares wide, from its picture ([argb], [n] times [fine] points wide). Its rim is
     * a line; inside, what's dark beside what's around it becomes ink (chocolate, a face, a pattern), what's between
     * the two a chequer, and most of it stays paper, so that it's a cookie and not a hole.
     */
    fun cookie(argb: IntArray, n: Int, fine: Int): Bits {
        val size = n * n
        val there = FloatArray(size)
        var light = FloatArray(size)
        val row = n * fine
        for (y in 0 until n) for (x in 0 until n) {
            var a = 0f
            var l = 0f
            for (v in 0 until fine) for (u in 0 until fine) {
                val p = argb[(y * fine + v) * row + x * fine + u]
                val pa = (p ushr 24) / 255f
                a += pa
                l += pa * (0.299f * (p shr 16 and 255) + 0.587f * (p shr 8 and 255) + 0.114f * (p and 255)) / 255f
            }
            there[y * n + x] = a / (fine * fine)
            light[y * n + x] = if (a > 0.01f) l / a else 0f
        }
        val out = Bits(n, n)
        val inside = (0 until size).filter { there[it] > 0.5f }
        if (inside.isEmpty()) return out
        fun spread(of: FloatArray): FloatArray {
            val s = inside.map { of[it] }.sorted()
            val lo = s[(s.size * 0.06f).toInt()]
            val hi = s[(s.size * 0.94f).toInt().coerceAtMost(s.lastIndex)]
            return FloatArray(size) { ((of[it] - lo) / max(hi - lo, 0.12f)).coerceIn(0f, 1f) }
        }
        light = spread(light)
        // The light on it (bright above, dark below) goes; what's drawn on it stays.
        val around = blur(there, n)
        val lit = blur(FloatArray(size) { light[it] * there[it] }, n)
        val middle = inside.map { light[it] }.sorted()[inside.size / 2]
        light = spread(FloatArray(size) { (light[it] - (lit[it] / max(around[it], 0.05f) - middle) * 0.6f).coerceIn(0f, 1f) })
        val body = Bits(n, n).also { b -> inside.forEach { b.on[it] = Bits.PAPER } }
        val rim = rim(body)
        val s = inside.filter { !rim[it] }.map { light[it] }.sorted()
        if (s.isEmpty()) return body
        val dark = min(0.36f, s[(s.size * 0.26f).toInt()])
        val half = max(dark, min(0.62f, s[(s.size * 0.46f).toInt()]))
        for (i in inside) out.on[i] = if (rim[i] || light[i] <= dark || (light[i] <= half && (i / n + i % n) % 2 == 0)) Bits.INK else Bits.PAPER
        return out
    }

    /** Broken in two along a zigzag: the left part and the right one, each with a rim of its own. */
    fun broken(whole: Bits): Pair<Bits, Bits> {
        fun part(left: Boolean): Bits {
            val b = Bits(whole.wide, whole.high)
            for (y in 0 until whole.high) {
                val cut = whole.wide / 2 + ZIGZAG[y % ZIGZAG.size]
                for (x in 0 until whole.wide) if ((x < cut) == left) b[x, y] = whole[x, y]
            }
            val rim = rim(b)
            for (i in b.on.indices) if (rim[i]) b.on[i] = Bits.INK
            return b
        }
        return part(true) to part(false)
    }

    private val ZIGZAG = intArrayOf(0, 1, 2, 1, 0, -1)

    private fun rim(b: Bits) = BooleanArray(b.on.size) { i ->
        val x = i % b.wide
        val y = i / b.wide
        b.on[i] != Bits.NONE && (b[x - 1, y] == Bits.NONE || b[x + 1, y] == Bits.NONE || b[x, y - 1] == Bits.NONE || b[x, y + 1] == Bits.NONE)
    }

    private fun blur(of: FloatArray, n: Int): FloatArray {
        val far = n / 2
        val soft = n / 5f
        val weight = FloatArray(far + 1) { exp(-(it * it) / (2f * soft * soft)) }
        val all = weight[0] + 2f * weight.drop(1).sum()
        fun pass(from: FloatArray, step: Int, across: Int) = FloatArray(n * n) { i ->
            val at = i / across % n
            var sum = 0f
            for (d in -far..far) if (at + d in 0 until n) sum += from[i + d * step] * weight[if (d < 0) -d else d]
            sum / all
        }
        return pass(pass(of, 1, 1), n, n)
    }
}
