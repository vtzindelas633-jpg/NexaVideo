package app.nexavideo.designsystem

import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.nexavideo.R
import app.nexavideo.settings.Prefs
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween

internal val LocalMotion = staticCompositionLocalOf { 1f }

private fun accent(value: Long, light: Boolean): Color {
    val raw = Color(value)
    // Text accents must stay readable against both the page and elevated cards.
    val end = if (light) Color.Black else Color.White
    return (0..20).asSequence().map { lerp(raw, end, it / 20f) }.first {
        if (light) it.luminance() < .125f else it.luminance() > .29f
    }
}

private fun palette(prefs: Prefs): ColorScheme {
    val light = prefs.theme == "Claro"
    val base = when (prefs.theme) {
        "Claro" -> Color(0xFFF6F7FE)
        "Escuro" -> Color(0xFF10111D)
        else -> Color.Black
    }
    val ink = if (light) Color(0xFF121627) else Color(0xFFF5F6FF)
    val panel = if (light) Color.White else Color(0xFF151725)
    val primary = accent(prefs.primary, light)
    val secondary = accent(prefs.secondary, light)
    val primaryContainer = lerp(panel, primary, .17f)
    val secondaryContainer = lerp(panel, secondary, .17f)
    val scheme = if (light) lightColorScheme() else darkColorScheme()
    return scheme.copy(
        background = base, onBackground = ink, surface = panel, onSurface = ink,
        primary = primary, onPrimary = if (light) Color.White else Color.Black,
        secondary = secondary, onSecondary = if (light) Color.White else Color.Black,
        primaryContainer = primaryContainer, onPrimaryContainer = ink,
        secondaryContainer = secondaryContainer, onSecondaryContainer = ink,
        surfaceTint = primary, surfaceVariant = lerp(panel, primary, .08f),
        onSurfaceVariant = lerp(ink, panel, .24f),
        outlineVariant = lerp(panel, ink, .17f),
        surfaceContainer = panel, surfaceContainerHigh = lerp(panel, primary, .06f),
        surfaceContainerHighest = lerp(panel, primary, .1f)
    )
}

private val type = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-1).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 27.sp, letterSpacing = (-.55).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 21.sp, letterSpacing = (-.2).sp)
)

@Composable
fun NexaTheme(prefs: Prefs, content: @Composable () -> Unit) {
    val colors = remember(prefs.theme, prefs.primary, prefs.secondary) { palette(prefs) }
    val motion = if (prefs.reduced || prefs.saver || prefs.battery) 0f else prefs.motion.coerceIn(0f, 1f)
    val view = LocalView.current
    val window = (view.context as? Activity)?.window
    if (!view.isInEditMode && window != null) SideEffect {
        val bars = WindowCompat.getInsetsController(window, view)
        bars.isAppearanceLightStatusBars = prefs.theme == "Claro"
        bars.isAppearanceLightNavigationBars = prefs.theme == "Claro"
    }
    CompositionLocalProvider(LocalMotion provides motion) {
        MaterialTheme(colorScheme = colors, typography = type, content = content)
    }
}

@Composable
internal fun Mark(modifier: Modifier) {
    Image(
        painterResource(R.drawable.nexa_icon), null,
        modifier.clip(RoundedCornerShape(28))
    )
}

@Composable
fun Intro() {
    val motion = LocalMotion.current
    val arrival = remember { Animatable(if (motion == 0f) 1f else 0f) }
    LaunchedEffect(motion) { arrival.animateTo(1f, tween((460 * motion).toInt())) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.graphicsLayer {
                val t = arrival.value
                alpha = t
                scaleX = .82f + .18f * t
                scaleY = scaleX
                translationY = 18.dp.toPx() * (1 - t)
            },
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Mark(Modifier.size(92.dp))
            Text("NexaVideo", style = MaterialTheme.typography.headlineMedium)
        }
    }
}
