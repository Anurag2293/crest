package com.anurag.crest.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.anurag.crest.Looks
import com.anurag.crest.R
import com.anurag.crest.Sport

val Night = Color(0xFF0F1012)
val Ink = Color(0xFF111214)

val Sport.color get() = when (this) {
    Sport.Cricket -> Color(0xFF0E6A47)
    Sport.Football -> Color(0xFF2440D6)
    Sport.Chess -> Color(0xFFEAD7AE)
    Sport.F1 -> Color(0xFFC9261A)
}

private val barlow = FontFamily(
    Font(R.font.barlow_medium, FontWeight.Medium), Font(R.font.barlow_semibold, FontWeight.SemiBold), Font(R.font.barlow_bold, FontWeight.Bold),
)
val Condensed = TextStyle(fontFamily = FontFamily(Font(R.font.barlow_condensed_bold, FontWeight.Bold)), fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
private val body = TextStyle(fontFamily = barlow, fontWeight = FontWeight.Medium, fontSize = 17.sp, lineHeight = 22.sp)

val LocalLooks = staticCompositionLocalOf<Looks> { error("no looks") }
val LocalGround = compositionLocalOf { Night }

/** White on a dark color, near-black on a light one, whichever has more contrast. */
fun inkOn(ground: Color) = if (ground.luminance() > .2f) Ink else Color.White

@Composable
fun CrestTheme(looks: Looks, content: @Composable () -> Unit) = MaterialTheme(
    lightColorScheme(primary = Ink, onPrimary = Color.White, surface = Color.White, background = Color.White, onSurface = Ink, onSurfaceVariant = Color(0xFF55585F), outline = Color(0xFF7A7D85)),
    typography = Typography().run {
        copy(bodyLarge = bodyLarge.copy(fontFamily = barlow), bodySmall = bodySmall.copy(fontFamily = barlow), labelLarge = labelLarge.copy(fontFamily = barlow))
    },
) {
    CompositionLocalProvider(LocalLooks provides looks, LocalTextStyle provides body, content = content)
}

/** A whole screen in one color, with text and status bar icons that read on it. */
@Composable
fun Page(ground: Color, content: @Composable BoxScope.() -> Unit) {
    val view = LocalView.current
    val ink = inkOn(ground)
    SideEffect {
        val window = (view.context as? ComponentActivity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).run { isAppearanceLightStatusBars = ink == Ink; isAppearanceLightNavigationBars = ink == Ink }
    }
    CompositionLocalProvider(LocalGround provides ground, LocalContentColor provides ink) {
        Box(Modifier.fillMaxSize().background(ground).statusBarsPadding().clipToBounds(), content = content)
    }
}
