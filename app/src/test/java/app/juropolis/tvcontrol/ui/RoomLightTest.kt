package app.juropolis.tvcontrol.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomLightTest {
    @Test
    fun aDarkerRoomNeverMakesTheRemoteBrighter() {
        val shades = listOf(0f, 1f, 5f, 20f, 100f, 400f, 1_000f, 50_000f).map { shadeForLight(it) }
        assertEquals(shades.sortedDescending(), shades)
        assertEquals(0.88f, shades.first(), 0.001f)
        assertEquals(0.15f, shades.last(), 0.001f)
    }

    @Test
    fun aPhoneWithoutALightSensorKeepsTheUsualShade() {
        assertEquals(DEFAULT_SHADE, shadeForLight(null), 0f)
    }

    @Test
    fun switchingTheCeilingLightIsClearlyVisible() {
        // The light left through the shade: at least three times as much with the light on.
        val dark = 1f - shadeForLight(1f)
        val lit = 1f - shadeForLight(50f)
        assertTrue("dark $dark lit $lit", lit >= dark * 3)
        assertEquals(shadeForLight(50f), nextShade(shadeForLight(1f), shadeForLight(50f), shadeForLight(50f))!!, 0f)
    }

    @Test
    fun aBrightRoomIsClearlyBrighterThanAnOrdinaryOne() {
        assertEquals(0.30f, shadeForLight(90f), 0.001f)
        assertEquals(shadeForLight(90f), nextShade(shadeForLight(50f), shadeForLight(90f), shadeForLight(90f))!!, 0f)
    }

    @Test
    fun theGlowOfAChangingTvPictureIsIgnored() {
        assertNull(nextShade(shadeForLight(4f), shadeForLight(9f), shadeForLight(9f)))
    }

    @Test
    fun aPassingShadowOrFlashChangesNothing() {
        assertNull(nextShade(current = 0.6f, earlier = 0.6f, latest = 0.88f))
        assertNull(nextShade(current = 0.6f, earlier = 0.88f, latest = 0.6f))
        assertNull(nextShade(current = 0.6f, earlier = 0.5f, latest = 0.88f))
    }

    @Test
    fun aLastingChangeIsFollowedAndATinyOneIsNot() {
        assertEquals(0.8f, nextShade(current = 0.6f, earlier = 0.8f, latest = 0.88f)!!, 0f)
        assertEquals(0.55f, nextShade(current = 0.78f, earlier = 0.5f, latest = 0.55f)!!, 0f)
        assertNull(nextShade(current = 0.78f, earlier = 0.80f, latest = 0.81f))
        assertTrue(nextShade(0.88f, 0.5f, 0.5f) == 0.5f)
    }
}
