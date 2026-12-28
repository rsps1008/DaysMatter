package com.rsps1008.daysmatter.ui

import android.util.Size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rsps1008.daysmatter.data.EventItem
import com.rsps1008.daysmatter.widget.PhotoStyle
import com.rsps1008.daysmatter.widget.WidgetAppearance
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
internal fun PhotoEditor(
    appearance: WidgetAppearance,
    event: Pair<EventItem, LocalDate>?,
    today: LocalDate,
    size: Size?,
    onDismiss: () -> Unit,
    onSave: (PhotoStyle) -> Unit,
) {
    var draft by rememberSaveable(appearance.photoVersion) { mutableStateOf(appearance.photo) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.padding(12.dp), shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onDismiss) { Text(UiText.cancel()) }
                    TextButton(onClick = { onSave(draft) }) { Text(UiText.save()) }
                }
                WidgetAppearancePreview(appearance.copy(photo = draft), event, today, size) { draft = it }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Text(UiText.photoHint(), style = MaterialTheme.typography.bodySmall)
                    PhotoSlider(UiText.photoZoom(), (draft.zoom * 100).roundToInt(), 100..300) {
                        draft = draft.copy(zoom = it / 100f)
                    }
                    PhotoSlider(UiText.photoLight(), draft.brightness, -100..100) {
                        draft = draft.copy(brightness = it)
                    }
                    TextButton(onClick = { draft = draft.copy(zoom = 1f, x = .5f, y = .5f, brightness = 0) }) {
                        Text(UiText.resetPhoto())
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(UiText.photoFrame(), Modifier.weight(1f))
                        Switch(checked = draft.framed, onCheckedChange = { draft = draft.copy(framed = it) })
                    }
                    if (draft.framed) {
                        Text(UiText.cardHint(), style = MaterialTheme.typography.bodySmall)
                        PhotoSlider(UiText.cardWidth(), draft.cardWidth, 60..98) { draft = draft.copy(cardWidth = it) }
                        PhotoSlider(UiText.cardHeight(), draft.cardHeight, 20..95) { draft = draft.copy(cardHeight = it) }
                        PhotoSlider(UiText.cardOpacity(), draft.cardOpacity, 0..100) { draft = draft.copy(cardOpacity = it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhotoSlider(label: String, value: Int, range: IntRange, change: (Int) -> Unit) {
    Text("$label  $value%", style = MaterialTheme.typography.titleSmall)
    Slider(
        value = value.toFloat(),
        valueRange = range.first.toFloat()..range.last.toFloat(),
        onValueChange = { change(it.roundToInt()) },
    )
}
