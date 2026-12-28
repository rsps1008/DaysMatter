package com.rsps1008.daysmatter.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.Color as AndroidColor
import android.util.Size
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.rsps1008.daysmatter.data.EventItem
import com.rsps1008.daysmatter.widget.DayMatterWidgetProvider
import com.rsps1008.daysmatter.widget.WidgetAppearance
import com.rsps1008.daysmatter.widget.PhotoStyle
import com.rsps1008.daysmatter.widget.drawWidgetBackground
import com.rsps1008.daysmatter.widget.loadWidgetPhoto
import com.rsps1008.daysmatter.widget.widgetSize
import com.rsps1008.daysmatter.widget.createWidgetViews
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun rememberWidgetPreviewSize(): Size? {
    val context = LocalContext.current
    val orientation = LocalConfiguration.current.orientation
    return remember(context, orientation) {
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, DayMatterWidgetProvider::class.java)
        val widgetId = manager.getAppWidgetIds(component).firstOrNull() ?: return@remember null
        val options = manager.getAppWidgetOptions(widgetId)
        widgetSize(context, options)
    }
}

// Draw the photo directly while editing instead of allocating a new bitmap per gesture.
private class PreviewHost(context: Context) : FrameLayout(context) {
    var drawPhoto: (android.graphics.Canvas) -> Unit = {}
    init { setWillNotDraw(false) }

    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        drawPhoto(canvas)
    }
}

@Composable
internal fun WidgetAppearancePreview(
    appearance: WidgetAppearance,
    event: Pair<EventItem, LocalDate>?,
    today: LocalDate,
    size: Size? = null,
    onTransform: ((PhotoStyle) -> Unit)? = null,
) {
    val context = LocalContext.current
    val target = size ?: Size(320, 56)
    val photo = androidx.compose.runtime.key(appearance.photoVersion) {
        produceState<Bitmap?>(null, context) {
            value = withContext(Dispatchers.IO) { loadWidgetPhoto(context, appearance.photoVersion) }
        }.value
    }
    val views = remember(context, appearance, photo, event, today, target) {
        createWidgetViews(context, appearance, photo, event, today, target, preview = true)
    }
    val currentStyle by rememberUpdatedState(appearance.photo)
    val change by rememberUpdatedState(onTransform)
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val scale = minOf(1f, maxWidth.value / target.width, minOf(240f, LocalConfiguration.current.screenHeightDp * .38f) / target.height)
        Box(Modifier.size((target.width * scale).dp, (target.height * scale).dp)) {
            AndroidView(
                factory = { PreviewHost(it) },
                modifier = Modifier.requiredSize(target.width.dp, target.height.dp)
                    .graphicsLayer(scaleX = scale, scaleY = scale),
                update = { host ->
                    host.drawPhoto = { canvas ->
                        drawWidgetBackground(canvas, appearance, photo, target, host.width.toFloat(), host.height.toFloat())
                    }
                    host.invalidate()
                    val child = host.getChildAt(0)
                    if (child == null) {
                        host.addView(views.apply(host.context, host), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
                    } else {
                        views.reapply(host.context, child)
                    }
                },
            )
            if (onTransform != null && photo != null) {
                Box(Modifier.matchParentSize().pointerInput(photo) {
                    var style = currentStyle
                    var observed = style
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        if (observed != currentStyle) style = currentStyle
                        observed = currentStyle
                        style = style.transform(
                            photo.width, photo.height, this.size.width.toFloat(), this.size.height.toFloat(),
                            centroid.x, centroid.y, pan.x, pan.y, zoom,
                        )
                        change?.invoke(style)
                    }
                })
            }
        }
    }
}

@Composable
internal fun WidgetColorDialog(
    appearance: WidgetAppearance,
    event: Pair<EventItem, LocalDate>?,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
) {
    var draftColor by rememberSaveable { mutableIntStateOf(appearance.accentColor) }
    var hex by rememberSaveable { mutableStateOf(formatRgb(draftColor)) }
    var hsv by rememberSaveable { mutableStateOf(toHsv(draftColor)) }
    val hexIsValid = parseRgb(hex) != null

    fun setHsv(hue: Float, saturation: Float, brightness: Float) {
        hsv = floatArrayOf(hue, saturation, brightness)
        draftColor = AndroidColor.HSVToColor(hsv)
        hex = formatRgb(draftColor)
    }

    val (hue, saturation, brightness) = hsv
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(UiText.widgetCustomColorTitle()) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                WidgetAppearancePreview(appearance.copy(accentColor = draftColor), event, today, rememberWidgetPreviewSize())
                ColorWheel(
                    hue = hue,
                    saturation = saturation,
                    selectedColor = Color(draftColor),
                    onColorPicked = { angle, distance -> setHsv(angle, distance, hsv[2]) },
                )
                Column {
                    Text(
                        UiText.widgetColorBrightness((brightness * 100).roundToInt()),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Slider(
                        value = brightness,
                        onValueChange = { setHsv(hsv[0], hsv[1], it) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(
                    value = hex,
                    onValueChange = {
                        hex = it
                        parseRgb(it)?.let { color ->
                            draftColor = color
                            hsv = toHsv(color)
                        }
                    },
                    label = { Text(UiText.widgetHexColor()) },
                    isError = !hexIsValid,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Ascii,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(UiText.cancel()) } },
        confirmButton = {
            TextButton(enabled = hexIsValid, onClick = { onSave(draftColor) }) { Text(UiText.save()) }
        },
    )
}

@Composable
private fun ColorWheel(
    hue: Float,
    saturation: Float,
    selectedColor: Color,
    onColorPicked: (hue: Float, saturation: Float) -> Unit,
) {
    val label = UiText.widgetColorWheel()
    val pickColor by rememberUpdatedState(onColorPicked)
    val spectrum = remember {
        Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red))
    }
    val markerRadius = 10.dp
    Canvas(
        Modifier
            .widthIn(max = 220.dp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .semantics { contentDescription = label }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = size.width / 2f - markerRadius.toPx()
                    if (radius <= 0f || (down.position - center).getDistance() > size.width / 2f) {
                        return@awaitEachGesture
                    }
                    fun pickAt(position: Offset) {
                        val delta = position - center
                        val degrees = atan2(delta.y, delta.x) * (180f / PI.toFloat())
                        pickColor((degrees + 360f) % 360f, (delta.getDistance() / radius).coerceIn(0f, 1f))
                    }
                    down.consume()
                    pickAt(down.position)
                    drag(down.id) { change ->
                        change.consume()
                        pickAt(change.position)
                    }
                }
            },
    ) {
        val radius = size.minDimension / 2f - markerRadius.toPx()
        if (radius <= 0f) return@Canvas
        drawCircle(spectrum, radius)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White, Color.White.copy(alpha = 0f)),
                center = center,
                radius = radius,
            ),
            radius = radius,
        )
        val angle = hue * (PI.toFloat() / 180f)
        val marker = center + Offset(cos(angle), sin(angle)) * (radius * saturation)
        drawCircle(Color.Black, markerRadius.toPx(), marker)
        drawCircle(selectedColor, markerRadius.toPx() - 3.dp.toPx(), marker)
        drawCircle(Color.White, markerRadius.toPx() - 2.dp.toPx(), marker, style = Stroke(2.dp.toPx()))
    }
}

private fun toHsv(color: Int): FloatArray = FloatArray(3).also { AndroidColor.colorToHSV(color, it) }

private fun formatRgb(color: Int): String =
    "#" + (color and 0xFFFFFF).toString(16).padStart(6, '0').uppercase()

private fun parseRgb(text: String): Int? {
    val digits = text.trim().removePrefix("#")
    if (digits.length != 6 || !digits.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
    return digits.toInt(16) or AndroidColor.BLACK
}
