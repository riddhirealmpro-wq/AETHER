// WeatherVerse.kt: a weather backdrop behind the Verse lyrics, with buttons to change it.
// Licence: GPL-3.0, the same as AETHER.
package app.aether.ui.lyrics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.aether.core.lyrics.LyricsLine
import kotlin.random.Random

enum class Weather(val label: String, val tint: Color) {
    SUNSHINE("Sunshine", Color(0xFFFFD27A)),
    CLOUDY("Cloudy", Color(0xFFB8C2CC)),
    RAIN("Rain", Color(0xFFB0D4FF)),
    BOLT("Bolt", Color(0xFFBFD8FF)),
}

private class Dot(val x: Float, val y: Float, val speed: Float, val size: Float)

/** Use this instead of Verse(...). It takes the same settings and adds the weather behind the lyrics. */
@Composable
fun VerseWithWeather(
    lines: List<LyricsLine>,
    glosses: List<String?>,
    positionNow: () -> Long,
    playing: Boolean,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onFollowing: (Boolean) -> Unit = {},
    latinFirst: Boolean = false,
) {
    var weather by remember { mutableStateOf(Weather.SUNSHINE) }
    Box(modifier.fillMaxSize()) {
        WeatherBackdrop(weather)
        Verse(
            lines = lines,
            glosses = glosses,
            positionNow = positionNow,
            playing = playing,
            onSeek = onSeek,
            modifier = Modifier.fillMaxSize(),
            onFollowing = onFollowing,
            latinFirst = latinFirst,
        )
        WeatherPicker(weather, { weather = it }, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun WeatherBackdrop(weather: Weather) {
    val frame = remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { frame.longValue = it }
        }
    }
    val dots = remember {
        val random = Random(42)
        List(70) {
            Dot(random.nextFloat(), random.nextFloat(), 0.04f + random.nextFloat() * 0.12f, 1f + random.nextFloat() * 3f)
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val t = frame.longValue / 1_000_000_000f
        when (weather) {
            Weather.SUNSHINE -> {
                drawSunshine(t, dots)
                drawStrings(t, dots, weather.tint)
            }
            Weather.CLOUDY -> {
                drawCloudy(t, dots)
                drawStrings(t, dots, weather.tint)
            }
            Weather.RAIN -> drawRain(t, dots)
            Weather.BOLT -> {
                drawBolt(t)
                drawStrings(t, dots, weather.tint)
            }
        }
    }
}

private fun DrawScope.positionOf(d: Dot, t: Float): Offset {
    val y = ((d.y - t * d.speed) % 1f + 1f) % 1f
    return Offset(d.x * size.width, y * size.height)
}

private fun DrawScope.drawSunshine(t: Float, dots: List<Dot>) {
    drawRect(
        Brush.radialGradient(
            listOf(Color(0x55FFD27A), Color.Transparent),
            center = Offset(size.width * 0.85f, size.height * 0.08f),
            radius = size.width * 0.9f,
        ),
    )
    dots.forEach { d ->
        drawCircle(Color(0xFFFFD27A), radius = d.size, center = positionOf(d, t), alpha = 0.6f)
    }
}

private fun DrawScope.drawCloudy(t: Float, dots: List<Dot>) {
    dots.take(12).forEach { d ->
        val x = ((d.x + t * d.speed * 0.03f) % 1f) * size.width
        drawCircle(
            Color(0xFFB8C2CC),
            radius = size.width * (0.2f + d.size * 0.04f),
            center = Offset(x, d.y * size.height * 0.5f),
            alpha = 0.10f,
        )
    }
}

private fun DrawScope.drawRain(t: Float, dots: List<Dot>) {
    dots.forEach { d ->
        val y = ((d.y + t * (0.8f + d.speed * 4f)) % 1f) * size.height
        val x = d.x * size.width
        drawLine(
            Weather.RAIN.tint,
            start = Offset(x, y),
            end = Offset(x - 6f, y + 22f),
            strokeWidth = 1.5f,
            alpha = 0.45f,
        )
    }
}

/** A lightning bolt every 4 seconds: a short flash, then it fades. */
private fun DrawScope.drawBolt(t: Float) {
    val cycle = (t / 4f).toInt()
    val phase = t - cycle * 4f
    if (phase > 0.3f) return
    val fade = 1f - phase / 0.3f
    val random = Random(cycle)
    val path = Path()
    var x = random.nextFloat() * size.width
    var y = 0f
    path.moveTo(x, y)
    while (y < size.height * 0.6f) {
        y += size.height * 0.05f
        x += (random.nextFloat() - 0.5f) * size.width * 0.12f
        path.lineTo(x, y)
    }
    drawRect(Color.White, alpha = 0.06f * fade)
    drawPath(path, Weather.BOLT.tint, alpha = fade, style = Stroke(width = 3f))
}

/** Curved glowing strings between pairs of particles: a wide soft line under a thin bright one. */
private fun DrawScope.drawStrings(t: Float, dots: List<Dot>, tint: Color) {
    for (i in 0 until 10) {
        val a = positionOf(dots[i * 7], t)
        val b = positionOf(dots[(i * 7 + 3) % dots.size], t)
        val path = Path().apply {
            moveTo(a.x, a.y)
            quadraticBezierTo((a.x + b.x) / 2f, (a.y + b.y) / 2f - size.height * 0.05f, b.x, b.y)
        }
        drawPath(path, tint, alpha = 0.08f, style = Stroke(width = 6f))
        drawPath(path, tint, alpha = 0.35f, style = Stroke(width = 1f))
    }
}

@Composable
private fun WeatherPicker(selected: Weather, onPick: (Weather) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Weather.entries.forEach { weather ->
            val on = weather == selected
            BasicText(
                weather.label,
                style = TextStyle(
                    color = if (on) Color.Black else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                modifier = Modifier
                    .background(if (on) weather.tint else Color(0x33FFFFFF), RoundedCornerShape(50))
                    .clickable { onPick(weather) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
    }
}
