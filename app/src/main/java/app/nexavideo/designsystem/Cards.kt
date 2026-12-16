package app.nexavideo.designsystem

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nexavideo.R
import app.nexavideo.domain.Item
import app.nexavideo.domain.Kind
import coil.compose.AsyncImage
import coil.request.ImageRequest
import java.text.NumberFormat
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val localeBR = Locale.forLanguageTag("pt-BR")
private val dateFormat = DateTimeFormatter.ofPattern("dd MMM yyyy", localeBR)

internal fun durationLabel(value: String): String = runCatching {
    val total = Duration.parse(value).seconds
    if (total <= 0) "" else {
        val h = total / 3600
        val m = total / 60 % 60
        val s = total % 60
        if (h > 0) "%d:%02d:%02d".format(localeBR, h, m, s) else "%d:%02d".format(localeBR, m, s)
    }
}.getOrDefault("")

private fun Item.details(): String = buildList {
    if (kind == Kind.CHANNEL) {
        add("Canal")
        subscribers.toLongOrNull()?.let { add("${NumberFormat.getIntegerInstance(localeBR).format(it)} inscritos") }
    } else {
        if (kind == Kind.PLAYLIST) add("Playlist")
        views.toLongOrNull()?.let { add("${NumberFormat.getIntegerInstance(localeBR).format(it)} visualizações") }
        if (published.isNotBlank()) runCatching {
            add(dateFormat.format(Instant.parse(published).atZone(ZoneId.systemDefault())))
        }
    }
}.joinToString("  ·  ")

@Composable
private fun Thumbnail(item: Item, saver: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val motion = LocalMotion.current
    val request = remember(context, item.image, saver, motion) {
        ImageRequest.Builder(context).data(item.image).apply {
            if (saver) size(160, 120)
        }.crossfade((motion * 160).toInt()).error(R.drawable.nexa_icon).build()
    }
    val badge = remember(item.live, item.duration) {
        when {
            item.live -> "●  AO VIVO"
            item.duration.isNotEmpty() -> durationLabel(item.duration)
            else -> ""
        }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
        AsyncImage(request, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        if (badge.isNotEmpty()) {
            Text(
                badge, Modifier.align(Alignment.BottomEnd).padding(7.dp)
                    .background(Color.Black.copy(.84f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                color = if (item.live) Color(0xFF76FAD9) else Color.White,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun Caption(item: Item, modifier: Modifier) {
    val details = remember(item) { item.details() }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            item.title.ifBlank { "YouTube · ${item.id}" },
            style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis
        )
        if (item.channel.isNotBlank() && item.kind != Kind.CHANNEL) {
            Text(
                item.channel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (details.isNotEmpty()) Text(
            details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CardVideo(item: Item, compact: Boolean, saver: Boolean, click: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = click, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = .48f))
    ) {
        if (compact || item.kind == Kind.CHANNEL) {
            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                val image = if (item.kind == Kind.CHANNEL) Modifier.size(66.dp).clip(CircleShape)
                    else Modifier.fillMaxWidth(.37f).aspectRatio(16 / 9f).clip(RoundedCornerShape(12.dp))
                Thumbnail(item, saver, image)
                Caption(item, Modifier.weight(1f).padding(start = 12.dp))
            }
        } else {
            Column {
                Thumbnail(item, saver, Modifier.fillMaxWidth().aspectRatio(16 / 9f))
                Caption(item, Modifier.padding(horizontal = 14.dp, vertical = 12.dp))
            }
        }
    }
}

@Composable
fun LoadingCards() {
    val motion = LocalMotion.current
    val pulse = if (motion > 0) rememberInfiniteTransition(label = "Carregamento").animateFloat(
        initialValue = .46f, targetValue = .46f + .44f * motion,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse), label = "Pulso"
    ) else null
    val color = MaterialTheme.colorScheme.surfaceVariant
    Column(
        Modifier.fillMaxWidth().semantics { contentDescription = "Carregando vídeos" }
            .graphicsLayer { alpha = pulse?.value ?: 1f },
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(2) {
            Spacer(Modifier.fillMaxWidth().aspectRatio(16 / 9f).background(color, RoundedCornerShape(20.dp)))
            Spacer(Modifier.fillMaxWidth(.86f).height(16.dp).background(color, CircleShape))
            Spacer(Modifier.fillMaxWidth(.42f).height(12.dp).background(color, CircleShape))
        }
    }
}
