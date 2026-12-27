package io.github.yuroyami.libmpv.sample.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import io.github.yuroyami.libmpv.Mpv
import io.github.yuroyami.libmpv.MpvCommands
import io.github.yuroyami.libmpv.canvas.MpvCanvas
import io.github.yuroyami.libmpv.canvas.rememberMpvRenderer
import io.github.yuroyami.libmpv.compose.MpvSurface
import io.github.yuroyami.libmpv.compose.rememberMpv
import io.github.yuroyami.libmpv.getOrThrow
import kotlinx.coroutines.delay

/** The two ways to show video in Compose. */
private enum class Screen { MpvSurface, MpvCanvas }

/** Plays [url] on one of two screens, and names the hardware decoder that mpv uses. */
@Composable
public fun SampleApp(url: String) {
    var screen by remember { mutableStateOf(Screen.MpvSurface) }
    Column(Modifier.fillMaxSize().background(Color(0xFF202020)).safeDrawingPadding()) {
        Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (choice in Screen.entries) Label(choice.name, selected = choice == screen) { screen = choice }
        }
        // Each screen has a core of its own.
        key(screen) {
            val mpv = rememberMpv { core ->
                core.setOption("hwdec", "auto-copy").getOrThrow()
                core.setOption("keep-open", "yes").getOrThrow()
            }
            LaunchedEffect(mpv) { mpv.command(MpvCommands.loadFile(url)) }
            when (screen) {
                Screen.MpvSurface -> MpvSurface(mpv, Modifier.fillMaxSize()) { Controls(mpv) }
                Screen.MpvCanvas -> {
                    MpvCanvas(rememberMpvRenderer(mpv), Modifier.fillMaxWidth().weight(1f))
                    Controls(mpv)
                }
            }
        }
    }
}

/** A pause button, and the decoder that is active. */
@Composable
private fun Controls(mpv: Mpv) {
    var decoder by remember { mutableStateOf("") }
    var paused by remember { mutableStateOf(false) }
    LaunchedEffect(mpv) {
        while (!mpv.isClosed) {
            val name = mpv.getString("hwdec-current")
            decoder = if (name == null || name == "no") "software" else name
            delay(500)
        }
    }
    Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Label(if (paused) "Play" else "Pause", selected = false) {
            paused = !paused
            mpv.setString("pause", if (paused) "yes" else "no")
        }
        Label("Decoder: $decoder", selected = false, onClick = null)
    }
}

@Composable
private fun Label(text: String, selected: Boolean, onClick: (() -> Unit)?) {
    val background = Modifier.background(if (selected) Color(0xFF3D6DCC) else Color(0xCC404040))
    BasicText(
        text,
        (if (onClick == null) background else background.clickable(onClick = onClick)).padding(horizontal = 16.dp, vertical = 12.dp),
        style = TextStyle(color = Color.White),
    )
}
