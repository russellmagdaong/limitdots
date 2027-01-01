package app.agenttracker.render

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DotRenderTest {

    /** Counts 4-connected blobs of pixels exactly equal to [color], optionally within x range. */
    private fun blobs(b: Bitmap, color: Int, xFrom: Int = 0, xTo: Int = b.width): Int {
        val w = b.width
        val h = b.height
        val px = IntArray(w * h).also { b.getPixels(it, 0, w, 0, 0, w, h) }
        val seen = BooleanArray(w * h)
        var count = 0
        for (y in 0 until h) for (x in xFrom until xTo) {
            val i = y * w + x
            if (seen[i] || px[i] != color) continue
            count++
            val stack = ArrayDeque<Int>().apply { add(i) }
            seen[i] = true
            while (stack.isNotEmpty()) {
                val j = stack.removeLast()
                val jx = j % w
                val jy = j / w
                for ((nx, ny) in listOf(jx - 1 to jy, jx + 1 to jy, jx to jy - 1, jx to jy + 1)) {
                    if (nx < xFrom || nx >= xTo || ny < 0 || ny >= h) continue
                    val k = ny * w + nx
                    if (!seen[k] && px[k] == color) { seen[k] = true; stack.add(k) }
                }
            }
        }
        return count
    }

    @Test
    fun ringLightsHalf() {
        assertEquals(22, blobs(renderRing(50.0, 44, 400, red = false, dotRadiusPx = 4f), DotColors.ON))
    }

    @Test
    fun ringEmptyAtZero() {
        assertEquals(0, blobs(renderRing(0.0, 44, 400, red = false, dotRadiusPx = 4f), DotColors.ON))
    }

    @Test
    fun ringRedWhenAsked() {
        val b = renderRing(50.0, 44, 400, red = true, dotRadiusPx = 4f)
        assertEquals(22, blobs(b, DotColors.RED))
        assertEquals(0, blobs(b, DotColors.ON))
    }

    @Test
    fun ringStartsAtTwelve() {
        // One lit dot of 44 sits at the top centre.
        val b = renderRing(100.0 / 44, 44, 400, red = false, dotRadiusPx = 4f)
        assertEquals(1, blobs(b, DotColors.ON))
        assertEquals(1, blobs(b.let { Bitmap.createBitmap(it, 180, 0, 40, 40) }, DotColors.ON))
    }

    @Test
    fun barLights62Percent() {
        assertEquals(14, blobs(renderDotBar(62.0, 22, 440, 12, red = false), DotColors.ON))
    }

    @Test
    fun matrixFillsColumns() {
        val cell = 12
        val gap = 4
        val b = renderMatrix(listOf(62.0, null), rows = 10, cellPx = cell, gapPx = gap) { false }
        assertEquals(6, blobs(b, DotColors.ON, 0, cell))
        assertEquals(0, blobs(b, DotColors.ON, cell + gap, 2 * cell + gap))
    }

    @Test
    fun matrixFillsFromBottom() {
        val b = renderMatrix(listOf(10.0), rows = 10, cellPx = 12, gapPx = 4) { false }
        assertEquals(DotColors.ON, b.getPixel(6, b.height - 7))
        assertTrue(b.getPixel(6, 6) != DotColors.ON)
    }

    @Test
    fun statusNumberIsMonochrome() {
        val b = renderStatusNumber(62, 24)
        val px = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
        assertTrue(px.any { Color.alpha(it) == 255 })
        assertTrue(px.all { Color.alpha(it) == 0 || (Color.red(it) == 255 && Color.green(it) == 255 && Color.blue(it) == 255) })
    }

    @Test
    fun statusRingIsMonochrome() {
        val b = renderStatusRing(50.0, 24)
        val px = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
        assertTrue(px.any { Color.alpha(it) == 255 })
        assertTrue(px.all { Color.alpha(it) == 0 || (Color.red(it) == 255 && Color.green(it) == 255 && Color.blue(it) == 255) })
    }

    @Test
    fun textHasInk() {
        val b = renderText("62%", Typeface.DEFAULT, 40f, DotColors.ON)
        assertTrue(b.width > 0 && b.height > 0)
        val px = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
        assertTrue(px.any { Color.alpha(it) > 0 })
    }
}
