package np.edu.mrs.swetsandhya.ui

import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewfinderTest {
    @Test
    fun `window is centred inside the preview and wider than tall, in any shape`() {
        for (screen in listOf(Size(390f, 844f), Size(844f, 390f), Size(800f, 1280f))) {
            val window = viewfinderWindow(screen, inset = 28f)

            assertTrue("$screen", window.left >= 28f && window.right <= screen.width - 28f)
            assertTrue("$screen", window.top > 0f && window.bottom < screen.height)
            assertTrue("$screen", window.width > window.height)
            assertEquals(screen.height / 2, window.center.y, 0.01f)
        }
    }

    @Test
    fun `window spans a portrait phone between the insets`() {
        assertEquals(334f, viewfinderWindow(Size(390f, 844f), inset = 28f).width, 0.01f)
    }
}
