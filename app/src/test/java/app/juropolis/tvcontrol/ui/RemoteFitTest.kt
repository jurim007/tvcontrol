package app.juropolis.tvcontrol.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteFitTest {
    private val width = 372f

    @Test
    fun fillsTheScreenExactlyWithoutScrolling() {
        for (height in listOf(640f, 700f, 760f, 820f, 900f)) {
            for (banner in listOf(0f, SupportBannerHeight + SupportBannerGap)) {
                val fit = fitRemote(height, width, shortcutRows = 2, showSelector = true, reservedBottom = banner)
                assertEquals("height $height banner $banner", height - banner, fit.totalHeight(2), 0.5f)
            }
        }
    }

    @Test
    fun theBannerShrinksGapsAndPadHeightButNeverTheWidthBasedSizes() {
        val without = fitRemote(780f, width, shortcutRows = 2, showSelector = true)
        val with = fitRemote(780f, width, shortcutRows = 2, showSelector = true, reservedBottom = 74f)
        assertTrue(with.padHeight <= without.padHeight)
        assertTrue(with.padGap <= without.padGap)
        assertTrue(with.headerHeight >= 54f)
    }

    @Test
    fun smallScreensKeepControlsAtAComfortableMinimum() {
        val fit = fitRemote(560f, width, shortcutRows = 2, showSelector = true, reservedBottom = 74f)
        assertTrue(fit.padHeight >= 150f - 0.01f)
        assertTrue(fit.bottomButtonSize >= 54f - 0.01f)
        assertTrue(fit.utilityHeight >= 54f - 0.01f)
        assertTrue(fit.shortcutTileHeight >= 44f - 0.01f)
    }

    @Test
    fun tallScreensGrowThePadOnlyUpToItsLimit() {
        val fit = fitRemote(1100f, width, shortcutRows = 1, showSelector = false)
        assertTrue(fit.padHeight <= width * 0.92f + 0.01f)
        assertEquals(1100f, fit.totalHeight(1), 0.5f)
    }

    @Test
    fun normalPhonesKeepTheirFullSize() {
        for (height in listOf(640f, 700f, 760f, 820f, 900f)) {
            val scale = remoteScale(height, width, shortcutRows = 2, showSelector = true, reservedBottom = 74f)
            assertEquals("height $height", 1f, scale, 0f)
        }
    }

    @Test
    fun shortScreensShrinkEvenlyUntilEverythingFits() {
        // Small phones, large display size, split screen and landscape phones.
        val screens = listOf(560f to 320f, 520f to 340f, 480f to 372f, 410f to 760f, 370f to 700f)
        for ((height, w) in screens) {
            for (rows in 0..2) {
                for (banner in listOf(0f, 74f)) {
                    val scale = remoteScale(height, w, rows, showSelector = true, reservedBottom = banner)
                    assertTrue("${height}x$w scale $scale", scale in MinRemoteScale..1f)
                    val scaledHeight = height / scale
                    val fit = fitRemote(scaledHeight, w / scale, rows, showSelector = true, reservedBottom = banner)
                    assertTrue(
                        "${height}x$w rows $rows banner $banner",
                        fit.totalHeight(rows) <= scaledHeight - banner + 0.5f,
                    )
                }
            }
        }
    }

    @Test
    fun scaleStopsAtItsMinimum() {
        val scale = remoteScale(200f, width, shortcutRows = 2, showSelector = true, reservedBottom = 74f)
        assertEquals(MinRemoteScale, scale, 0f)
    }

    @Test
    fun hidingTheBottomBarGivesItsSpaceToTheRest() {
        for (height in listOf(640f, 760f, 900f)) {
            val with = fitRemote(height, width, shortcutRows = 2, showSelector = true)
            val without = fitRemote(height, width, shortcutRows = 2, showSelector = true, showUtility = false)
            assertEquals("no bar at $height", 0f, without.utilityHeight + without.utilityGap, 0.01f)
            assertEquals("still fills $height", height, without.totalHeight(2), 0.5f)
            assertTrue("pad grows at $height", without.padHeight >= with.padHeight)
        }
    }

    @Test
    fun withoutTheBottomBarSmallScreensShrinkLess() {
        val with = remoteScale(480f, width, shortcutRows = 2, showSelector = true)
        val without = remoteScale(480f, width, shortcutRows = 2, showSelector = true, showUtility = false)
        assertTrue(without >= with)
        val h = 480f / without
        val fit = fitRemote(h, width / without, shortcutRows = 2, showSelector = true, showUtility = false)
        assertTrue(fit.totalHeight(2) <= h + 0.5f)
    }
}
