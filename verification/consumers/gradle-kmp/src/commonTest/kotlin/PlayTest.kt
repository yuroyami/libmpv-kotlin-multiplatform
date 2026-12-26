import kotlin.test.Test
import kotlin.test.assertContains

class PlayTest {
    @Test
    fun aClipPlays() = assertContains(playSilence(), "mpv")
}
