package app.lekto.reader

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The sampled decode's power-of-two rule (issue #418): a cover is brought to the
 * smallest factor that fits the shelf's target, and an image already small enough
 * is left alone.
 */
@Suppress("MagicNumber")
class ImageScalingTest {

    @Test
    fun aSourceIsSampledToTheSmallestPowerOfTwoThatFitsTheTarget() {
        assertEquals(4, sampleSizeFor(width = 1400, targetWidth = 512))
        assertEquals(2, sampleSizeFor(width = 1024, targetWidth = 512))
        assertEquals(2, sampleSizeFor(width = 768, targetWidth = 512))
        assertEquals(1, sampleSizeFor(width = 512, targetWidth = 512))
        assertEquals(1, sampleSizeFor(width = 484, targetWidth = 512))
    }

    @Test
    fun aNonPositiveTargetOrAnUnknownWidthNeedsNoSampling() {
        assertEquals(1, sampleSizeFor(width = 1400, targetWidth = 0))
        assertEquals(1, sampleSizeFor(width = 1400, targetWidth = -1))
        assertEquals(1, sampleSizeFor(width = 0, targetWidth = 512))
    }
}
