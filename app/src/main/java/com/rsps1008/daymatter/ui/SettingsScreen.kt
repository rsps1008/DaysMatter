package com.rsps1008.daysmatter.ui

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rsps1008.daysmatter.data.EventCategory
import com.rsps1008.daysmatter.data.EventItem
import com.rsps1008.daysmatter.drive.DriveAutoBackupJob
import com.rsps1008.daysmatter.widget.PhotoStyle
import com.rsps1008.daysmatter.widget.WidgetAppearance
import com.rsps1008.daysmatter.widget.WidgetAppearanceStore
import com.rsps1008.daysmatter.widget.widgetCandidates
import com.rsps1008.daysmatter.widget.saveWidgetPhoto
import com.rsps1008.daysmatter.widget.widgetPhotoFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.widget.Toast
import java.time.LocalDate
import java.util.Date
import kotlin.math.roundToInt

private enum class SettingsPage(val title: () -> String) {
    OVERVIEW(UiText::settings),
    CSV(UiText::csvSettings),
    DRIVE(UiText::googleDrive),
    WIDGET(UiText::widgetSettings),
    DATA(UiText::manageData),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(
    widgetEvents: List<Pair<EventItem, LocalDate>>,
    today: LocalDate,
    snackbarHostState: SnackbarHostState,
    onWidgetAppearanceChanged: (WidgetAppearance) -> Unit,
    onDeleteExpired: (() -> Unit)?,
    onDismiss: () -> Unit,
    onImport: () -> Unit,
    onExport: () -> Unit,
    onDriveBackup: () -> Unit,
    onDriveRestore: () -> Unit,
    onDeleteAll: () -> Unit,
) {
    var page by rememberSaveable { mutableStateOf(SettingsPage.OVERVIEW) }
    val goBack = {
        if (page == SettingsPage.OVERVIEW) onDismiss() else page = SettingsPage.OVERVIEW
    }
    BackHandler(onBack = goBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(page.title(), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = goBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = UiText.back())
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            key(page) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    when (page) {
                        SettingsPage.OVERVIEW -> SettingsPanel {
                            SettingsLink(SettingsPage.CSV, UiText.csvSettingsSummary()) { page = SettingsPage.CSV }
                            HorizontalDivider()
                            SettingsLink(SettingsPage.DRIVE, UiText.driveSettingsSummary()) { page = SettingsPage.DRIVE }
                            HorizontalDivider()
                            SettingsLink(SettingsPage.WIDGET, UiText.widgetSettingsSummary()) { page = SettingsPage.WIDGET }
                            HorizontalDivider()
                            SettingsLink(SettingsPage.DATA, UiText.manageDataSummary()) { page = SettingsPage.DATA }
                        }
                        SettingsPage.CSV -> SettingsPanel {
                            SettingsRow(UiText.importCsv(), onClick = onImport)
                            HorizontalDivider()
                            SettingsRow(UiText.exportCsv(), onClick = onExport)
                        }
                        SettingsPage.DRIVE -> DriveSettings(onDriveBackup, onDriveRestore)
                        SettingsPage.WIDGET -> WidgetSettings(widgetEvents, today, onWidgetAppearanceChanged)
                        SettingsPage.DATA -> SettingsPanel {
                            if (onDeleteExpired != null) {
                                SettingsRow(UiText.deleteExpired(), destructive = true, onClick = onDeleteExpired)
                                HorizontalDivider()
                            }
                            SettingsRow(UiText.deleteAllTitle(), destructive = true, onClick = onDeleteAll)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPanel(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(content = { content() })
    }
}

@Composable
private fun SettingsLink(page: SettingsPage, summary: String, onClick: () -> Unit) {
    SettingsRow(
        title = page.title(),
        summary = summary,
        trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        onClick = onClick,
    )
}

@Composable
private fun SettingsRow(
    title: String,
    summary: String? = null,
    destructive: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Surface(onClick = onClick, color = Color.Transparent) {
        ListItem(
            headlineContent = { Text(title) },
            supportingContent = summary?.let { { Text(it) } },
            trailingContent = trailing,
            colors = ListItemDefaults.colors(
                containerColor = Color.Transparent,
                headlineColor = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            ),
        )
    }
}

@Composable
private fun DriveSettings(onBackup: () -> Unit, onRestore: () -> Unit) {
    val context = LocalContext.current
    var autoBackup by remember { mutableStateOf(DriveAutoBackupJob.isEnabled(context)) }
    var scheduleFailed by rememberSaveable { mutableStateOf(false) }
    val driveStatus by DriveAutoBackupJob.status.collectAsStateWithLifecycle()
    val lastBackup = if (driveStatus.lastSuccess == 0L) {
        UiText.noBackupYet()
    } else {
        val date = Date(driveStatus.lastSuccess)
        val day = DateFormat.getMediumDateFormat(context).format(date)
        val time = DateFormat.getTimeFormat(context).format(date)
        UiText.lastBackup("$day $time")
    }

    SettingsPanel {
        SettingsRow(UiText.googleDriveBackup(), summary = lastBackup, onClick = onBackup)
        HorizontalDivider()
        SettingsRow(UiText.googleDriveRestore(), onClick = onRestore)
    }
    SettingsPanel {
        ListItem(
            modifier = Modifier.toggleable(
                value = autoBackup,
                role = Role.Switch,
                onValueChange = { enabled ->
                    scheduleFailed = !DriveAutoBackupJob.setEnabled(context, enabled)
                    autoBackup = DriveAutoBackupJob.isEnabled(context)
                },
            ),
            headlineContent = { Text(UiText.autoBackup()) },
            supportingContent = { Text(UiText.autoBackupHint()) },
            trailingContent = { Switch(checked = autoBackup, onCheckedChange = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
        if (scheduleFailed || (autoBackup && driveStatus.failed)) {
            Text(
                if (scheduleFailed) UiText.autoBackupScheduleFailed() else UiText.autoBackupRetry(),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
    Text(
        UiText.googleDriveDescription(),
        modifier = Modifier.padding(horizontal = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WidgetSettings(
    events: List<Pair<EventItem, LocalDate>>,
    today: LocalDate,
    onAppearanceChanged: (WidgetAppearance) -> Unit,
) {
    val context = LocalContext.current
    val initial = remember(context) { WidgetAppearanceStore.load(context) }
    var transparency by rememberSaveable { mutableFloatStateOf(initial.backgroundTransparencyPercent.toFloat()) }
    var color by rememberSaveable { mutableStateOf(initial.accentColor) }
    var category by rememberSaveable { mutableStateOf(initial.category) }
    var fixedEvent by rememberSaveable { mutableStateOf(initial.fixedEventId) }
    var textScale by rememberSaveable { mutableFloatStateOf(initial.textScalePercent.toFloat()) }
    var photoVersion by rememberSaveable { mutableStateOf(initial.photoVersion) }
    var photoStyle by rememberSaveable { mutableStateOf(initial.photo) }
    var editingPhoto by rememberSaveable { mutableStateOf(false) }
    var photoLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var showColorPicker by rememberSaveable { mutableStateOf(false) }
    val colorOptions = listOf(
        WidgetColorOption(UiText.widgetColorDefault(), 0xFF404040.toInt()),
        WidgetColorOption(UiText.widgetColorRed(), 0xFFFF3333.toInt()),
        WidgetColorOption(UiText.widgetColorBlue(), 0xFF4EA1FF.toInt()),
        WidgetColorOption(UiText.widgetColorGreen(), 0xFF38C172.toInt()),
        WidgetColorOption(UiText.widgetColorOrange(), 0xFFF7B32B.toInt()),
        WidgetColorOption(UiText.widgetColorPurple(), 0xFFB46BFF.toInt()),
    )

    fun appearance() = WidgetAppearance(
        backgroundTransparencyPercent = transparency.roundToInt(),
        accentColor = color,
        category = category,
        fixedEventId = fixedEvent,
        textScalePercent = textScale.roundToInt(),
        photoVersion = photoVersion,
        photo = photoStyle,
    )

    fun applyAppearance() = onAppearanceChanged(appearance())

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && !photoLoading) {
            photoLoading = true
            scope.launch {
                val result = runCatching { withContext(Dispatchers.IO) { saveWidgetPhoto(context, uri) } }
                photoLoading = false
                result.onSuccess {
                    photoStyle = photoStyle.copy(zoom = 1f, x = .5f, y = .5f, brightness = 0)
                    photoVersion = System.currentTimeMillis().coerceAtLeast(1L)
                    applyAppearance()
                }.onFailure {
                    if (it is kotlinx.coroutines.CancellationException) throw it
                    Toast.makeText(context, UiText.widgetPhotoError(), Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val previewEvent = remember(events, category, fixedEvent) {
        widgetCandidates(events, appearance()).firstOrNull()
    }
    val previewSize = rememberWidgetPreviewSize()

    SettingsPanel {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(UiText.widgetPreview(), style = MaterialTheme.typography.titleMedium)
            WidgetAppearancePreview(appearance(), previewEvent, today, previewSize)
        }
    }
    SettingsPanel {
        SettingsRow(
            title = UiText.widgetPhoto(),
            summary = UiText.widgetChoosePhoto(),
            onClick = {
                if (!photoLoading) photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        )
        if (photoVersion != 0L) {
            HorizontalDivider()
            SettingsRow(UiText.editPhoto(), onClick = { if (!photoLoading) editingPhoto = true })
            HorizontalDivider()
            SettingsRow(UiText.widgetRemovePhoto(), onClick = {
                if (!photoLoading) {
                    photoStyle = PhotoStyle()
                    photoVersion = 0L
                    applyAppearance()
                    widgetPhotoFile(context).delete()
                }
            })
        }
    }
    SettingsPanel {
        WidgetChoice(
            label = UiText.widgetCategoryFilter(),
            current = EventCategory.entries.firstOrNull { it.name == category }?.label ?: UiText.allCategories(),
            options = listOf(null to UiText.allCategories()) + EventCategory.entries.map { it.name to it.label },
            onSelected = {
                category = it
                applyAppearance()
            },
        )
        HorizontalDivider()
        WidgetChoice(
            label = UiText.widgetFixed(),
            current = events.firstOrNull { it.first.id == fixedEvent }?.first?.title ?: UiText.widgetNoFixed(),
            options = listOf(0L to UiText.widgetNoFixed()) + events.map { (event, _) -> event.id to event.title },
            onSelected = {
                fixedEvent = it
                applyAppearance()
            },
        )
    }
    SettingsPanel {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(UiText.widgetTextSize(textScale.roundToInt()), style = MaterialTheme.typography.titleSmall)
            Slider(
                value = textScale,
                onValueChange = { textScale = it },
                onValueChangeFinished = ::applyAppearance,
                valueRange = 85f..115f,
                steps = 5,
            )
            Text("${UiText.widgetTransparency()} ${transparency.roundToInt()}%", style = MaterialTheme.typography.titleSmall)
            Slider(
                value = transparency,
                onValueChange = { transparency = it },
                onValueChangeFinished = ::applyAppearance,
                valueRange = 0f..100f,
            )
            Text(if (photoVersion != 0L && photoStyle.framed) UiText.cardColor() else UiText.widgetColor(), style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                colorOptions.forEach { option ->
                    WidgetColorSwatch(option, selected = color == option.color, onClick = {
                        color = option.color
                        applyAppearance()
                    })
                }
                val isCustom = colorOptions.none { it.color == color }
                WidgetColorSwatch(
                    option = WidgetColorOption(
                        UiText.widgetCustomColor(),
                        if (isCustom) color else MaterialTheme.colorScheme.primaryContainer.toArgb(),
                    ),
                    selected = isCustom,
                    custom = true,
                    onClick = { showColorPicker = true },
                )
            }
        }
    }
    if (editingPhoto && photoVersion != 0L) {
        PhotoEditor(appearance(), previewEvent, today, previewSize,
            onDismiss = { editingPhoto = false },
            onSave = {
                photoStyle = it
                applyAppearance()
                editingPhoto = false
            },
        )
    }
    if (showColorPicker) {
        WidgetColorDialog(
            appearance = appearance(),
            event = previewEvent,
            today = today,
            onDismiss = { showColorPicker = false },
            onSave = {
                color = it
                applyAppearance()
                showColorPicker = false
            },
        )
    }
}

@Composable
private fun <T> WidgetChoice(label: String, current: String, options: List<Pair<T, String>>, onSelected: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        SettingsRow(
            title = label,
            summary = current,
            trailing = { Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null) },
            onClick = { expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, title) ->
                DropdownMenuItem(
                    text = { Text(title) },
                    onClick = {
                        expanded = false
                        onSelected(value)
                    },
                )
            }
        }
    }
}

private data class WidgetColorOption(val label: String, val color: Int)

@Composable
private fun WidgetColorSwatch(
    option: WidgetColorOption,
    selected: Boolean,
    custom: Boolean = false,
    onClick: () -> Unit,
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant
    val swatchColor = Color(option.color)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(58.dp)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = swatchColor,
            border = BorderStroke(if (selected) 3.dp else 1.dp, borderColor),
            modifier = Modifier.size(44.dp),
        ) {
            if (custom) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Filled.ColorLens,
                        contentDescription = null,
                        tint = if (swatchColor.luminance() >= 0.4f) Color.Black else Color.White,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(option.label, style = MaterialTheme.typography.labelSmall)
    }
}
