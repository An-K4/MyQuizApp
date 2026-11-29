package android.kma.myquizzapp.core.ui.components

import androidx.compose.ui.unit.Constraints
import org.junit.Assert.assertEquals
import org.junit.Test

class RemoteImagePlaceholderSizingTest {

    @Test
    fun `bounded rectangle scales 90 percent of shorter side`() {
        assertEquals(90, computePlaceholderLogoSizePx(maxWidthPx = 200, maxHeightPx = 100, maxLogoPx = 500))
        assertEquals(90, computePlaceholderLogoSizePx(maxWidthPx = 100, maxHeightPx = 200, maxLogoPx = 500))
    }

    @Test
    fun `large container caps logo at max size`() {
        assertEquals(192, computePlaceholderLogoSizePx(maxWidthPx = 1000, maxHeightPx = 800, maxLogoPx = 192))
    }

    @Test
    fun `unbounded dimensions fall back safely`() {
        assertEquals(180, computePlaceholderLogoSizePx(maxWidthPx = Constraints.Infinity, maxHeightPx = 200, maxLogoPx = 500))
        assertEquals(180, computePlaceholderLogoSizePx(maxWidthPx = 200, maxHeightPx = Constraints.Infinity, maxLogoPx = 500))
        assertEquals(192, computePlaceholderLogoSizePx(maxWidthPx = Constraints.Infinity, maxHeightPx = Constraints.Infinity, maxLogoPx = 192))
    }

    @Test
    fun `zero or negative max logo returns zero`() {
        assertEquals(0, computePlaceholderLogoSizePx(maxWidthPx = 200, maxHeightPx = 200, maxLogoPx = 0))
        assertEquals(0, computePlaceholderLogoSizePx(maxWidthPx = 0, maxHeightPx = 200, maxLogoPx = 192))
    }
}
