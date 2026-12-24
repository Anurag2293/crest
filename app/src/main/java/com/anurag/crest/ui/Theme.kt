@file:OptIn(ExperimentalTextApi::class)

package com.anurag.crest.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.anurag.crest.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DayStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

val Navy = Color(0xFF131A3A)
val Lamp = Color(0xFFFFD45C)

class Palette(
    val surface: Color, val ink: Color, val dim: Color, val line: Color, val raised: Color,
    val first: Color, val second: Color, val third: Color, val fourth: Color, val boardLight: Color, val boardDark: Color,
)

private val light = Palette(
    Color(0xFFE6EFF6), Navy, Color(0xFF4A5478), Color(0x1F131A3A), Color.White,
    Color(0xFF2B55E0), Color(0xFFB8640F), Color(0xFF1F7F63), Color(0xFF9A3C8E), Color(0xFFF6FAFD), Color(0xFFA9BEDB),
)
private val dark = Palette(
    Color(0xFF0D1330), Color(0xFFE9EFF8), Color(0xFFA7B1D6), Color(0x29E9EFF8), Color(0xFF1C2450),
    Color(0xFF8FA9FF), Color(0xFFF2A552), Color(0xFF6CCFB0), Color(0xFFE59AD9), Color(0xFFD5DFEE), Color(0xFF7189B5),
)

val LocalPalette = staticCompositionLocalOf { light }

private val grotesk = FontFamily(listOf(400, 500, 600, 700, 800).map {
    Font(R.font.schibsted_grotesk, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
})
val Figures = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun CrestTheme(content: @Composable () -> Unit) {
    val isDark = isSystemInDarkTheme()
    val p = if (isDark) dark else light
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    MaterialTheme(
        base.copy(
            primary = p.ink, onPrimary = p.surface, surface = p.surface, background = p.surface,
            onSurface = p.ink, onBackground = p.ink, onSurfaceVariant = p.dim, outline = p.dim,
        ),
        typography = Typography().run {
            copy(
                bodyLarge = bodyLarge.copy(fontFamily = grotesk), bodySmall = bodySmall.copy(fontFamily = grotesk),
                labelLarge = labelLarge.copy(fontFamily = grotesk),
            )
        },
    ) {
        CompositionLocalProvider(
            LocalPalette provides p,
            LocalTextStyle provides TextStyle(fontFamily = grotesk, fontSize = 16.sp, lineHeight = 21.sp),
            content = content,
        )
    }
}

/** The color of the sky at a given hour. */
object Sky {
    private val night = Color(0xFF10173A)
    private val violet = Color(0xFF6F5A90)
    private val sand = Color(0xFFF3CFA4)
    private val day = Color(0xFFDCEAF5)
    private val stops = listOf(
        0f to night, 4.3f to night, 5.5f to violet, 6.6f to sand, 8f to day,
        15.8f to day, 17f to sand, 18.6f to violet, 20f to Color(0xFF2A3163), 22f to night, 24f to night,
    )

    fun at(time: Instant, zone: ZoneId = ZoneId.systemDefault()): Color {
        val h = time.atZone(zone).toLocalTime().toSecondOfDay() / 3600f
        val i = stops.indexOfLast { it.first <= h }.coerceAtMost(stops.size - 2)
        val (a, from) = stops[i]
        val (b, to) = stops[i + 1]
        return lerp(from, to, (h - a) / (b - a))
    }

    fun ink(sky: Color) = if (sky.luminance() > 0.24f) Navy else Color.White
}

private val clock = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
fun Instant.clock(): String = clock.format(atZone(ZoneId.systemDefault()))
fun Instant.day(): LocalDate = atZone(ZoneId.systemDefault()).toLocalDate()
fun LocalDate.weekday(): String = dayOfWeek.getDisplayName(DayStyle.FULL, Locale.US)
fun LocalDate.shortWeekday(): String = dayOfWeek.getDisplayName(DayStyle.SHORT, Locale.US)

fun LocalDate.relative(today: LocalDate = LocalDate.now()): String = when (val n = ChronoUnit.DAYS.between(today, this)) {
    0L -> "Today"
    1L -> "Tomorrow"
    -1L -> "Yesterday"
    in 2L..6L -> weekday()
    in -6L..-2L -> "Last ${weekday()}"
    else -> if (n > 0) "In $n days" else toString()
}
