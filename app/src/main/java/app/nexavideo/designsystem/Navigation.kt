package app.nexavideo.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun Header(title: String, back: (() -> Unit)?, profile: () -> Unit, settings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            .padding(start = if (back == null) 16.dp else 4.dp, end = 6.dp)
            .heightIn(min = 60.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (back == null) {
            Mark(Modifier.size(36.dp))
            Spacer(Modifier.width(10.dp))
        } else {
            IconButton(onClick = back) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Voltar")
            }
        }
        Text(
            title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        IconButton(onClick = settings) { Icon(Icons.Rounded.Tune, "Preferências") }
        IconButton(onClick = profile) {
            Icon(Icons.Rounded.AccountCircle, "Conta", Modifier.size(30.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

private val destinations = listOf("Início", "Busca", "Curtos", "NexaAI", "Biblioteca")

// Shared 24-unit coordinate space keeps the stroke weight and diagonal cuts consistent.
@Composable
private fun Glyph(index: Int, ink: Color) {
    Canvas(Modifier.size(24.dp)) {
        scale(size.width / 24f, pivot = Offset.Zero) {
            val stroke = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val path = Path()
            when (index) {
                0 -> {
                    path.moveTo(3f, 9f); path.lineTo(12f, 2.5f); path.lineTo(21f, 9f)
                    path.lineTo(21f, 19f); path.lineTo(19f, 21f); path.lineTo(5f, 21f)
                    path.lineTo(3f, 19f); path.close()
                    drawLine(ink, Offset(9f, 16f), Offset(15f, 16f), 2f, StrokeCap.Round)
                }
                1 -> {
                    drawCircle(ink, 7.5f, Offset(10.5f, 10.5f), style = stroke)
                    drawLine(ink, Offset(16f, 16f), Offset(21f, 21f), 2.4f, StrokeCap.Round)
                }
                2 -> {
                    path.moveTo(6f, 9f); path.lineTo(8f, 3f); path.lineTo(20f, 3f)
                    path.lineTo(18f, 9f); path.moveTo(18f, 15f); path.lineTo(16f, 21f)
                    path.lineTo(4f, 21f); path.lineTo(6f, 15f)
                    drawPath(Path().apply {
                        moveTo(10f, 8f); lineTo(16f, 12f); lineTo(10f, 16f); close()
                    }, ink)
                }
                3 -> {
                    path.moveTo(10f, 3f); path.lineTo(13f, 10f); path.lineTo(20f, 13f)
                    path.lineTo(13f, 16f); path.lineTo(10f, 22f); path.lineTo(7f, 16f)
                    path.lineTo(1f, 13f); path.lineTo(7f, 10f); path.close()
                    drawCircle(ink, 2f, Offset(19f, 4f))
                }
                4 -> {
                    path.moveTo(4f, 5f); path.lineTo(4f, 20f)
                    path.moveTo(9f, 3f); path.lineTo(9f, 20f)
                    path.moveTo(13f, 6f); path.lineTo(17f, 5f); path.lineTo(21f, 19f)
                    path.lineTo(17f, 20f); path.close()
                }
            }
            drawPath(path, ink, style = stroke)
        }
    }
}

@Composable
fun Dock(index: Int, select: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val motion = LocalMotion.current
    val shape = RoundedCornerShape(30.dp)
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier.widthIn(max = 510.dp).fillMaxWidth(),
            color = scheme.surface, shape = shape,
            shadowElevation = if (motion > 0) 10.dp else 0.dp,
            border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(scheme.primary.copy(.48f), scheme.secondary.copy(.5f))))
        ) {
            Row(Modifier.selectableGroup().padding(5.dp), verticalAlignment = Alignment.CenterVertically) {
                destinations.forEachIndexed { i, name ->
                    val selected = index == i
                    val active by animateFloatAsState(
                        if (selected) 1f else 0f, tween((220 * motion).toInt()), label = "Destino"
                    )
                    val tint = lerp(scheme.onSurfaceVariant, scheme.primary, active)
                    Column(
                        Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(24.dp))
                            .background(Brush.linearGradient(listOf(scheme.primary.copy(.12f * active), scheme.secondary.copy(.10f * active))))
                            .selectable(selected, role = Role.Tab) {
                                if (!selected) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                select(i)
                            }.padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                    ) {
                        Glyph(i, tint)
                        Text(
                            name, style = MaterialTheme.typography.labelSmall, color = tint,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
