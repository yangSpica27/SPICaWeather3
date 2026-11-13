package me.spica.spicaweather3.ui.widget.rain

import java.nio.FloatBuffer
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundRainStreaksTest {
    @Test
    fun rainStopsAtTheFloorAndContinuesProducingImpactsAfterRespawn() {
        var impacts = 0
        val floor = 408f
        val rain = BackgroundRainStreaks(
            600, 420, floorY = floor,
            onFloorImpact = { x, speed ->
                assertTrue(x in 0f..600f)
                assertTrue(speed in 400f..1600f)
                impacts++
            },
            random = Random(17),
        )
        val vertices = FloatBuffer.allocate(BackgroundRainStreaks.TOTAL_FLOATS)
        repeat(600) {
            rain.update(RainFrameClock.STEP_SECONDS)
            vertices.clear()
            rain.fillVertices(vertices)
            vertices.flip()
            while (vertices.remaining() >= 3) {
                vertices.get()
                val y = vertices.get()
                assertTrue("Rain geometry crossed the floor: $y", y.isFinite() && y <= floor)
                vertices.get()
            }
        }
        assertTrue("Rain must keep hitting the floor after recycling", impacts > 100)
    }
}
