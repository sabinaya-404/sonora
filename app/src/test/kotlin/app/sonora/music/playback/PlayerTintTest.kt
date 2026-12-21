package app.sonora.music.playback

import androidx.compose.ui.graphics.Color
import app.sonora.music.averageTintColor
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerTintTest {
    @Test
    fun `average of red and blue is darkened purple`() {
        val tint = averageTintColor(intArrayOf(0xFFFF0000.toInt(), 0xFF0000FF.toInt()))
        assertEquals(0.175f, tint.red, 0.01f)
        assertEquals(0f, tint.green, 0.01f)
        assertEquals(0.175f, tint.blue, 0.01f)
    }

    @Test
    fun `empty pixels fall back`() {
        assertEquals(Color(0xFF1C1C1E), averageTintColor(intArrayOf()))
    }
}
