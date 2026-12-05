package it.mygym.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import it.mygym.shared.ExerciseMedia
import it.mygym.shared.Fmt
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.round

@Composable
fun rememberNow(intervalMs: Long = 1_000): State<Long> = produceState(System.currentTimeMillis()) {
    while (true) {
        value = System.currentTimeMillis()
        delay(intervalMs)
    }
}

private val dateFmt = SimpleDateFormat("EEE d MMM yyyy · HH:mm", Locale.ITALIAN)
fun dateLabel(ms: Long): String = dateFmt.format(Date(ms)).replaceFirstChar { it.uppercase() }

val CardShape = RoundedCornerShape(22.dp)

/** Titolo grande di schermata, con riga sopra opzionale. */
@Composable
fun ScreenTitle(text: String, subtitle: String? = null, overline: String? = null) {
    Column(Modifier.padding(bottom = 2.dp)) {
        overline?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.colors.muted, fontWeight = FontWeight.Medium) }
        Text(text, style = MaterialTheme.typography.headlineMedium, fontSize = 30.sp)
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Brand.colors.muted) }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: (@Composable RowScope.() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, fontSize = 19.sp, modifier = Modifier.weight(1f))
        action?.invoke(this)
    }
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    color: Color = Brand.colors.card,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shapeMod = modifier.fillMaxWidth().clip(CardShape).background(color)
    Column((if (onClick != null) shapeMod.clickable(onClick = onClick) else shapeMod).padding(padding), content = content)
}

/** Pulsante principale lime. */
@Composable
fun AccentButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    container: Color = Brand.colors.accent,
    content: Color = Brand.colors.onAccent,
    height: Dp = 52.dp,
) {
    Surface(
        onClick = onClick, enabled = enabled, shape = RoundedCornerShape(16.dp),
        color = if (enabled) container else Brand.colors.cardHigh, contentColor = if (enabled) content else Brand.colors.muted,
        modifier = modifier.heightIn(min = height),
    ) {
        Row(Modifier.padding(horizontal = 18.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            icon?.let { Icon(it, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
            Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
        }
    }
}

/** Pulsante secondario su fondo tenue. */
@Composable
fun SoftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    container: Color = Brand.colors.cardHigh,
) = AccentButton(text, onClick, modifier, icon, container = container, content = contentColor, height = 48.dp)

/** Pulsante quadrato con sola icona (≥44dp). */
@Composable
fun IconSquare(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = Brand.colors.cardHigh,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    size: Dp = 44.dp,
) {
    Surface(onClick = onClick, shape = RoundedCornerShape(14.dp), color = container, contentColor = tint, modifier = modifier.size(size)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, description, Modifier.size(20.dp)) }
    }
}

@Composable
fun Pill(text: String, modifier: Modifier = Modifier, container: Color = Brand.colors.accentSoft, content: Color = Brand.colors.accentText) {
    Text(
        text, modifier.clip(RoundedCornerShape(50)).background(container).padding(horizontal = 10.dp, vertical = 4.dp),
        color = content, style = MaterialTheme.typography.labelMedium, maxLines = 1,
    )
}

/** Selettore a pillole (sostituisce i SegmentedButton Material). */
@Composable
fun <T> Segmented(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    container: Color = Brand.colors.card,
) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(container).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { o ->
            val on = o == selected
            Box(
                Modifier.weight(1f).heightIn(min = 40.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (on) Brand.colors.accent else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(o) }
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(o), color = if (on) Brand.colors.onAccent else Brand.colors.muted,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1,
                )
            }
        }
    }
}

/** Valore con pulsanti − / +. */
@Composable
fun Stepper(value: String, onMinus: () -> Unit, onPlus: () -> Unit, modifier: Modifier = Modifier, label: String? = null, big: Boolean = false) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        label?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = Brand.colors.muted) ; Spacer(Modifier.height(4.dp)) }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Brand.colors.field).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconSquare(MinusIcon, "Diminuisci", onMinus, size = if (big) 44.dp else 36.dp)
            Text(
                value, Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold,
                fontFamily = if (big) Grotesk else Inter, fontSize = if (big) 24.sp else 16.sp, maxLines = 1,
            )
            IconSquare(PlusIcon, "Aumenta", onPlus, size = if (big) 44.dp else 36.dp)
        }
    }
}

@Composable
fun StatCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.Start) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontSize = 20.sp)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Brand.colors.muted)
    }
}

/** Riquadro statistica nella home. */
@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Brand.colors.card).padding(12.dp)) {
        Text(value, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 1)
        Text(label, fontSize = 11.sp, color = Brand.colors.muted, maxLines = 2)
    }
}

@Composable
fun Bullet(text: String, modifier: Modifier = Modifier) {
    Row(modifier.padding(vertical = 3.dp)) {
        Box(Modifier.padding(top = 7.dp, end = 10.dp).size(6.dp).clip(CircleShape).background(Brand.colors.accentText))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun EmptyState(title: String, text: String) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = Brand.colors.muted)
    }
}

/** GIF dell'esercizio (ExerciseDB) su fondo chiaro; senza GIF mostra un'icona. */
@Composable
fun ExerciseThumb(gifId: String?, name: String, size: Dp = 48.dp, modifier: Modifier = Modifier, corner: Dp = 12.dp) {
    val shape = RoundedCornerShape(corner)
    val url = ExerciseMedia.gifUrl(gifId)
    val placeholder: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize().background(Brand.colors.cardHigh), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.FitnessCenter, null, tint = Brand.colors.muted, modifier = Modifier.size(size * 0.45f))
        }
    }
    Box(modifier.size(size).clip(shape).background(Color.White)) {
        if (url == null) placeholder()
        else SubcomposeAsyncImage(
            model = ImageRequest.Builder(LocalContext.current).data(url).crossfade(true).build(),
            contentDescription = "Dimostrazione: $name",
            contentScale = ContentScale.Crop,
            loading = { placeholder() },
            error = { placeholder() },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** Riga di intestazione tabella (SET, KG…). */
@Composable
fun HeaderText(text: String, modifier: Modifier, align: TextAlign = TextAlign.Start) {
    Text(text.uppercase(), modifier, textAlign = align, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp, color = Brand.colors.muted, maxLines = 1, overflow = TextOverflow.Clip)
}

/** Grafico a linee minimale disegnato con Canvas. */
@Composable
fun LineChart(points: List<Pair<Long, Double>>, modifier: Modifier = Modifier) {
    val color = Brand.colors.accentText
    val fill = Brand.colors.accentSoft
    val dot = Brand.colors.card
    val grid = Brand.colors.outline
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = Brand.colors.muted)
    val measurer = rememberTextMeasurer()
    if (points.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) { Text("Nessun dato", color = Brand.colors.muted) }
        return
    }
    val dayFmt = SimpleDateFormat("d MMM", Locale.ITALIAN)
    Canvas(modifier.fillMaxWidth()) {
        val left = 40.dp.toPx()
        val right = 8.dp.toPx()
        val top = 10.dp.toPx()
        val bottom = 22.dp.toPx()
        val w = size.width - left - right
        val h = size.height - top - bottom
        val minV = points.minOf { it.second }
        val maxV = points.maxOf { it.second }
        val pad = if (maxV > minV) (maxV - minV) * 0.15 else maxOf(maxV * 0.1, 1.0)
        val lo = (minV - pad).coerceAtLeast(0.0)
        val hi = maxV + pad
        val n = points.size
        fun x(i: Int): Float = left + if (n == 1) w / 2f else w * i / (n - 1).toFloat()
        fun y(v: Double): Float = top + h - ((v - lo) / (hi - lo) * h).toFloat()

        for (k in 0..3) {
            val v = lo + (hi - lo) * k / 3.0
            val yy = y(v)
            drawLine(grid, Offset(left, yy), Offset(size.width - right, yy), strokeWidth = 1f)
            drawText(measurer, Fmt.kg(round(v)), topLeft = Offset(0f, yy - 8.dp.toPx()), style = labelStyle)
        }
        val path = Path().apply {
            points.forEachIndexed { i, p -> if (i == 0) moveTo(x(i), y(p.second)) else lineTo(x(i), y(p.second)) }
        }
        if (n > 1) {
            val area = Path().apply {
                addPath(path)
                lineTo(x(n - 1), top + h)
                lineTo(x(0), top + h)
                close()
            }
            drawPath(area, fill)
        }
        drawPath(path, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        points.forEachIndexed { i, p ->
            val c = Offset(x(i), y(p.second))
            if (i == n - 1) drawCircle(color, radius = 6.dp.toPx(), center = c)
            else {
                drawCircle(dot, radius = 4.dp.toPx(), center = c)
                drawCircle(color, radius = 4.dp.toPx(), center = c, style = Stroke(width = 2.5.dp.toPx()))
            }
        }

        val labelY = size.height - bottom + 6.dp.toPx()
        drawText(measurer, dayFmt.format(Date(points.first().first)), topLeft = Offset(left, labelY), style = labelStyle)
        if (n > 1) {
            val m = measurer.measure(dayFmt.format(Date(points.last().first)), labelStyle)
            drawText(m, topLeft = Offset(size.width - right - m.size.width, labelY))
        }
    }
}

/** Bordo accento per l'elemento attivo. */
fun Modifier.accentBorder(on: Boolean, color: Color, shape: RoundedCornerShape = RoundedCornerShape(14.dp)) =
    if (on) this.border(1.5.dp, color, shape) else this
