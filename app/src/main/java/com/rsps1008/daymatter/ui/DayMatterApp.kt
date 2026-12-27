package com.rsps1008.daysmatter.ui

import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.IntentSenderRequest
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rsps1008.daysmatter.MainViewModel
import com.rsps1008.daysmatter.data.CategoryFilter
import com.rsps1008.daysmatter.data.CountdownLogic
import com.rsps1008.daysmatter.data.DayMatterRepository
import com.rsps1008.daysmatter.data.EventCategory
import com.rsps1008.daysmatter.data.EventItem
import com.rsps1008.daysmatter.data.RepeatType
import com.rsps1008.daysmatter.drive.GoogleDriveBackupService
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import android.content.BroadcastReceiver
import android.content.IntentFilter
import java.time.ZonedDateTime
import java.time.Duration
import com.rsps1008.daysmatter.drive.DriveAutoBackupJob
import com.rsps1008.daysmatter.widget.DayMatterWidgetProvider
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.max

private val dateFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd")

private enum class DriveAction {
    BACKUP,
    RESTORE,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayMatterApp(
    viewModel: MainViewModel = viewModel(),
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val events by viewModel.events.collectAsStateWithLifecycle()
    val today = rememberToday()
    var loaded by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        runCatching { DayMatterRepository.awaitLoaded() }
            .onSuccess { loaded = true }
            .onFailure { loadFailed = true }
    }
    fun reportStorageFailure(error: Throwable) {
        if (error is kotlinx.coroutines.CancellationException) throw error
        android.util.Log.e("DayMatter", "Event operation failed", error)
        scope.launch { snackbarHostState.showSnackbar(UiText.storageError()) }
    }
    suspend fun importAndReport(csv: String, replace: Boolean, fromDrive: Boolean) {
        val result = viewModel.importCsv(csv, replace)
        snackbarHostState.showSnackbar(UiText.restoreResult(result.imported.size, result.skippedLines.size, replace, fromDrive))
    }
    var query by rememberSaveable { mutableStateOf("") }
    var showPast by rememberSaveable { mutableStateOf(true) }
    var showDeletePastConfirm by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf(CategoryFilter.ALL) }
    var editorTarget by remember { mutableStateOf<EventItem?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var pendingImportCsv by remember { mutableStateOf<String?>(null) }
    var showImportModeDialog by rememberSaveable { mutableStateOf(false) }
    var showClearAllConfirm by rememberSaveable { mutableStateOf(false) }
    var pendingDriveAction by rememberSaveable { mutableStateOf<DriveAction?>(null) }
    var showDriveRestoreModeDialog by rememberSaveable { mutableStateOf(false) }
    var pendingDriveRestoreReplaceExisting by rememberSaveable { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        checkNotNull(context.contentResolver.openInputStream(uri))
                            .bufferedReader(Charsets.UTF_8).use { it.readText() }
                    }
                }.onSuccess { csv ->
                    pendingImportCsv = csv
                    showImportModeDialog = true
                }.onFailure(::reportStorageFailure)
            }
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val csv = viewModel.exportCsv()
                    withContext(Dispatchers.IO) {
                        checkNotNull(context.contentResolver.openOutputStream(uri)).use { output ->
                            output.write(csv.toByteArray(Charsets.UTF_8))
                        }
                    }
                }.onSuccess { snackbarHostState.showSnackbar(UiText.exportDone()) }
                    .onFailure(::reportStorageFailure)
            }
        }
    }

    suspend fun performDriveAction(action: DriveAction, token: String, replace: Boolean) {
        when (action) {
            DriveAction.BACKUP -> {
                GoogleDriveBackupService.backupCsv(context, token, viewModel.exportCsv())
                snackbarHostState.showSnackbar(UiText.googleDriveBackupDone())
            }
            DriveAction.RESTORE -> importAndReport(
                GoogleDriveBackupService.restoreCsv(token), replace, fromDrive = true,
            )
        }
    }

    suspend fun reportDriveError(action: DriveAction, error: Throwable) {
        if (error is kotlinx.coroutines.CancellationException) throw error
        val details = error.message ?: UiText.googleDriveUnavailable()
        snackbarHostState.showSnackbar(
            if (action == DriveAction.BACKUP) UiText.googleDriveBackupFailed(details)
            else UiText.googleDriveRestoreFailed(details),
        )
    }

    val driveAuthLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val activity = context.findActivity() ?: return@rememberLauncherForActivityResult
        val action = pendingDriveAction ?: return@rememberLauncherForActivityResult
        val replace = pendingDriveRestoreReplaceExisting
        pendingDriveAction = null
        val data = result.data
        scope.launch {
            if (result.resultCode != Activity.RESULT_OK || data == null) {
                snackbarHostState.showSnackbar(UiText.googleDriveCancelled())
                return@launch
            }
            runCatching {
                val authorization = GoogleDriveBackupService.resolveAuthorization(activity, data)
                val token = checkNotNull(authorization.accessToken) { UiText.googleDriveAuthFailed() }
                performDriveAction(action, token, replace)
            }.onFailure { reportDriveError(action, it) }
        }
    }

    fun startDriveAction(action: DriveAction, replace: Boolean = false) {
        if (pendingDriveAction != null) return
        val activity = context.findActivity() ?: return
        pendingDriveAction = action
        pendingDriveRestoreReplaceExisting = replace
        scope.launch {
            runCatching {
                val authorization = GoogleDriveBackupService.authorize(activity)
                if (authorization.hasResolution()) {
                    val resolution = checkNotNull(authorization.pendingIntent) { UiText.googleDriveAuthFailed() }
                    driveAuthLauncher.launch(IntentSenderRequest.Builder(resolution.intentSender).build())
                } else {
                    val token = checkNotNull(authorization.accessToken) { UiText.googleDriveAuthFailed() }
                    pendingDriveAction = null
                    performDriveAction(action, token, replace)
                }
            }.onFailure {
                pendingDriveAction = null
                reportDriveError(action, it)
            }
        }
    }

    val targets = remember(events, today) { CountdownLogic.sortedTargets(events, today) }
    val pastCount = remember(targets, today) { targets.count { it.second.isBefore(today) } }
    val (upcoming, past) = remember(targets, today, filter, query) {
        targets.filter { (event, _) ->
            filter.matches(event.category) && event.title.contains(query.trim(), ignoreCase = true)
        }.partition { !it.second.isBefore(today) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            UiText.appTitle(),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            UiText.eventsCount(events.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = UiText.settings())
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { if (loaded) editorTarget = EventItem(title = "", category = EventCategory.OTHER, date = today) }) {
                Icon(Icons.Default.Add, contentDescription = UiText.addEvent())
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(
                    Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        Color(0xFF12203A),
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                CategoryTabs(selected = filter, onSelected = { filter = it })

                Spacer(modifier = Modifier.height(8.dp))
                if (loaded && events.isNotEmpty()) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(UiText.searchEvents()) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                when {
                    loadFailed -> Text(UiText.storageError())
                    !loaded -> Text(UiText.loadingEvents())
                    events.isEmpty() -> EmptyState()
                    upcoming.isEmpty() && past.isEmpty() -> Text(UiText.noMatchingEvents())
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 80.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(upcoming, key = { it.first.id }) { (event, target) ->
                            CountdownRow(event, target, today) { editorTarget = event }
                        }
                        if (past.isNotEmpty()) {
                            item(key = "past") {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { showPast = !showPast }) {
                                        Text((if (showPast) "▾ " else "▸ ") + UiText.pastEvents(past.size))
                                    }
                                }
                            }
                            if (showPast) {
                                items(past, key = { it.first.id }) { (event, target) ->
                                    CountdownRow(event, target, today) { editorTarget = event }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editorTarget != null) {
        EventEditorDialog(
            event = editorTarget,
            onDismiss = { editorTarget = null },
            onSave = { event ->
                scope.launch {
                    runCatching { viewModel.save(event) }
                        .onSuccess { editorTarget = null }
                        .onFailure(::reportStorageFailure)
                }
            },
            onDelete = { eventId ->
                scope.launch {
                    runCatching {
                        val deleted = viewModel.delete(eventId) ?: return@launch
                        editorTarget = null
                        val result = snackbarHostState.showSnackbar(
                            message = UiText.eventDeleted(deleted.title),
                            actionLabel = UiText.undo(),
                            withDismissAction = true,
                            duration = SnackbarDuration.Long,
                        )
                        if (result == SnackbarResult.ActionPerformed) viewModel.save(deleted.copy(id = 0L))
                    }.onFailure(::reportStorageFailure)
                }
            }
        )
    }

    if (showSettings) {
        SettingsDialog(
            widgetEvents = events.filter { it.showInWidget && !CountdownLogic.resolveTargetDate(it, today).isBefore(today) },
            onDeleteExpired = if (pastCount > 0) {
                { showSettings = false; showDeletePastConfirm = true }
            } else null,
            onDismiss = { showSettings = false },
            onImport = {
                showSettings = false
                importLauncher.launch(arrayOf("text/*"))
            },
            onExport = {
                showSettings = false
                exportLauncher.launch("daymatter-${LocalDate.now()}.csv")
            },
            onDriveBackup = {
                showSettings = false
                startDriveAction(DriveAction.BACKUP)
            },
            onDriveRestore = {
                showSettings = false
                showDriveRestoreModeDialog = true
            },
            onDeleteAll = {
                showSettings = false
                showClearAllConfirm = true
            }
        )
    }

    if (showImportModeDialog) {
        val csv = pendingImportCsv
        AlertDialog(
            onDismissRequest = {
                pendingImportCsv = null
                showImportModeDialog = false
            },
            title = { Text(UiText.importCsvTitle()) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(UiText.importCsvQuestion(), style = MaterialTheme.typography.bodyLarge)
                    FilledTonalButton(
                        onClick = {
                            val input = csv ?: return@FilledTonalButton
                            scope.launch {
                                pendingImportCsv = null
                                showImportModeDialog = false
                                runCatching { importAndReport(input, replace = false, fromDrive = false) }
                                    .onFailure(::reportStorageFailure)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(UiText.importKeepExisting())
                    }
                    Button(
                        onClick = {
                            val input = csv ?: return@Button
                            scope.launch {
                                pendingImportCsv = null
                                showImportModeDialog = false
                                runCatching { importAndReport(input, replace = true, fromDrive = false) }
                                    .onFailure(::reportStorageFailure)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(UiText.importReplaceExisting())
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingImportCsv = null
                        showImportModeDialog = false
                    }
                ) {
                    Text(UiText.cancel())
                }
            }
        )
    }

    if (showDeletePastConfirm) {
        AlertDialog(
            onDismissRequest = { showDeletePastConfirm = false },
            title = { Text(UiText.deleteExpired()) },
            text = { Text(UiText.deleteExpiredBody(pastCount)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        runCatching { viewModel.deleteExpired(today) }
                            .onSuccess { showDeletePastConfirm = false }
                            .onFailure(::reportStorageFailure)
                    }
                }) { Text(UiText.delete()) }
            },
            dismissButton = {
                TextButton(onClick = { showDeletePastConfirm = false }) { Text(UiText.cancel()) }
            },
        )
    }

    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            title = { Text(UiText.deleteAllTitle()) },
            text = {
                Text(
                    UiText.deleteAllBody(),
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            runCatching { viewModel.clearAll() }
                                .onSuccess {
                                    showClearAllConfirm = false
                                    snackbarHostState.showSnackbar(UiText.deleteAllDone())
                                }.onFailure(::reportStorageFailure)
                        }
                    }
                ) {
                    Text(UiText.delete())
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirm = false }) {
                    Text(UiText.cancel())
                }
            }
        )
    }

    if (showDriveRestoreModeDialog) {
        AlertDialog(
            onDismissRequest = { showDriveRestoreModeDialog = false },
            title = { Text(UiText.restoreTitle()) },
            text = {
                Text(
                    UiText.restoreBody(),
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDriveRestoreModeDialog = false
                        startDriveAction(DriveAction.RESTORE, replace = false)
                    }
                ) {
                    Text(UiText.restoreKeepExisting())
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDriveRestoreModeDialog = false
                        startDriveAction(DriveAction.RESTORE, replace = true)
                    }
                ) {
                    Text(UiText.restoreReplaceExisting())
                }
            }
        )
    }
}

@Composable
private fun rememberToday(): LocalDate {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var today by remember { mutableStateOf(LocalDate.now()) }
    var timeChange by remember { mutableStateOf(0) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { timeChange++ }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    LaunchedEffect(lifecycle, timeChange) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val now = ZonedDateTime.now()
                today = now.toLocalDate()
                val midnight = today.plusDays(1).atStartOfDay(now.zone)
                delay(Duration.between(now, midnight).toMillis().coerceAtLeast(1))
            }
        }
    }
    return today
}

@Composable
private fun CountdownRow(event: EventItem, target: LocalDate, today: LocalDate, onClick: () -> Unit) {
    val countdown = remember(event, target, today) { CountdownLogic.resolveCountdown(event, today, target) }
    val years = target.year - event.date.year
    val milestone = if (event.repeatType == RepeatType.YEARLY && years > 0) {
        when (event.category) {
            EventCategory.BIRTHDAY -> UiText.age(years)
            EventCategory.ANNIVERSARY -> UiText.anniversary(years)
            else -> null
        }
    } else null
    EventListItem(
        event = event,
        countdownText = countdown.displayText,
        countdownDays = countdown.days,
        detailText = listOfNotNull(event.category.label, countdown.subtitle, milestone).joinToString(" · "),
        onClick = onClick,
    )
}

private tailrec fun Context.findActivity(): Activity? {
    return when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}

@Composable
private fun CategoryTabs(selected: CategoryFilter, onSelected: (CategoryFilter) -> Unit) {
    val scrollState = rememberScrollState()
    Row(
        modifier = Modifier
            .horizontalScroll(scrollState)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CategoryFilter.entries.forEach { item ->
            FilterChip(
                selected = selected == item,
                onClick = { onSelected(item) },
                label = { Text(item.label, style = MaterialTheme.typography.bodyMedium) },
            )
        }
    }
}

@Composable
private fun EmptyState() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 28.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
    ) {
        Column(
            modifier = Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(UiText.noEventsTitle(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                UiText.noEventsBody(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EventListItem(
    event: EventItem,
    countdownText: String,
    countdownDays: Long,
    detailText: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.62f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            ) {
                androidx.compose.foundation.Image(
                    painter = painterResource(event.category.iconRes),
                    contentDescription = event.category.label,
                    modifier = Modifier
                        .padding(9.dp)
                        .size(22.dp),
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.primary),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    event.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    detailText,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = when {
                    countdownDays == 0L -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
                    countdownDays < 0L -> MaterialTheme.colorScheme.error.copy(alpha = 0.18f)
                    else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                },
            ) {
                Text(
                    text = countdownText,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EventEditorDialog(
    event: EventItem?,
    onDismiss: () -> Unit,
    onSave: (EventItem) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val initial = event ?: return
    var title by remember(initial.id) { mutableStateOf(initial.title) }
    var category by remember(initial.id) { mutableStateOf(initial.category) }
    var date by remember(initial.id) { mutableStateOf(initial.date) }
    var repeatType by remember(initial.id) { mutableStateOf(initial.repeatType) }
    var repeatIntervalText by remember(initial.id) { mutableStateOf(if (initial.repeatInterval > 0) initial.repeatInterval.toString() else "") }
    var enableReminder by remember(initial.id) { mutableStateOf(initial.enableReminder) }
    var reminderTime by remember(initial.id) { mutableStateOf(initial.reminderTime ?: LocalTime.of(9, 0)) }
    var showInWidget by remember(initial.id) { mutableStateOf(initial.showInWidget) }
    var expanded by remember { mutableStateOf(false) }
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val interval = repeatIntervalText.toIntOrNull() ?: 0
                    val item = initial.copy(
                        title = title.trim(),
                        category = category,
                        date = date,
                        repeatType = repeatType,
                        repeatInterval = if (repeatType == RepeatType.CUSTOM) max(1, interval) else 0,
                        enableReminder = enableReminder,
                        reminderTime = if (enableReminder) reminderTime else null,
                        showInWidget = showInWidget,
                    )
                    if (item.title.isNotBlank()) onSave(item)
                }
            ) {
                Text(UiText.save())
            }
        },
        dismissButton = {
            Row {
                if (initial.id != 0L) {
                    TextButton(onClick = { onDelete(initial.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(UiText.delete())
                    }
                }
                TextButton(onClick = onDismiss) { Text(UiText.cancel()) }
            }
        },
        title = { Text(UiText.editEventTitle(initial.id == 0L)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(UiText.eventName()) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )

                Text(UiText.category(), fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EventCategory.entries.forEach { item ->
                        FilterChip(
                            selected = category == item,
                            onClick = { category = item },
                            label = { Text(item.label) }
                        )
                    }
                }

                Text(UiText.date(), fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = {
                    DatePickerDialog(
                        context,
                        { _, year, month, day ->
                            date = LocalDate.of(year, month + 1, day)
                        },
                        date.year,
                        date.monthValue - 1,
                        date.dayOfMonth,
                    ).show()
                }) {
                    Text(date.format(dateFormatter))
                }

                Text(UiText.repeatRule(), fontWeight = FontWeight.Bold)
                Box {
                    OutlinedButton(onClick = { expanded = true }) {
                        Text(repeatType.label)
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        RepeatType.entries.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(item.label) },
                                onClick = {
                                    repeatType = item
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                if (repeatType == RepeatType.CUSTOM) {
                    OutlinedTextField(
                        value = repeatIntervalText,
                        onValueChange = { repeatIntervalText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(UiText.repeatEveryXDays()) },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = enableReminder, onCheckedChange = { enableReminder = it })
                    Text(UiText.enableReminder())
                    Spacer(modifier = Modifier.weight(1f))
                    if (enableReminder) {
                        OutlinedButton(onClick = {
                            TimePickerDialog(
                                context,
                                { _, hour, minute -> reminderTime = LocalTime.of(hour, minute) },
                                reminderTime.hour,
                                reminderTime.minute,
                                true,
                            ).show()
                        }) {
                            Text(reminderTime.toString())
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = showInWidget, onCheckedChange = { showInWidget = it })
                    Text(UiText.showInWidget())
                }
            }
        }
    )
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun SettingsDialog(
    widgetEvents: List<EventItem>,
    onDeleteExpired: (() -> Unit)?,
    onDismiss: () -> Unit,
    onImport: () -> Unit,
    onExport: () -> Unit,
    onDriveBackup: () -> Unit,
    onDriveRestore: () -> Unit,
    onDeleteAll: () -> Unit,
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val initialAppearance = remember(context) { com.rsps1008.daysmatter.widget.WidgetAppearanceStore.load(context) }
    var backgroundTransparency by rememberSaveable { mutableStateOf(initialAppearance.backgroundTransparencyPercent.toFloat()) }
    var accentColor by rememberSaveable { mutableStateOf(initialAppearance.accentColor) }
    var widgetCategory by rememberSaveable { mutableStateOf(initialAppearance.category) }
    var fixedEvent by rememberSaveable { mutableStateOf(initialAppearance.fixedEventId) }
    var textScale by rememberSaveable { mutableStateOf(initialAppearance.textScalePercent.toFloat()) }
    val settingsScope = rememberCoroutineScope()
    var autoBackup by remember { mutableStateOf(DriveAutoBackupJob.isEnabled(context)) }
    var scheduleFailed by remember { mutableStateOf(false) }
    val driveStatus by DriveAutoBackupJob.status.collectAsStateWithLifecycle()
    val colorOptions = remember {
        listOf(
            WidgetColorOption(UiText.widgetColorDefault(), 0xFF404040.toInt()),
            WidgetColorOption(UiText.widgetColorRed(), 0xFFFF3333.toInt()),
            WidgetColorOption(UiText.widgetColorBlue(), 0xFF4EA1FF.toInt()),
            WidgetColorOption(UiText.widgetColorGreen(), 0xFF38C172.toInt()),
            WidgetColorOption(UiText.widgetColorOrange(), 0xFFF7B32B.toInt()),
            WidgetColorOption(UiText.widgetColorPurple(), 0xFFB46BFF.toInt()),
        )
    }

    fun applyWidgetAppearance() {
        com.rsps1008.daysmatter.widget.WidgetAppearanceStore.save(
            context,
            com.rsps1008.daysmatter.widget.WidgetAppearance(
                backgroundTransparencyPercent = backgroundTransparency.toInt(),
                accentColor = accentColor,
                category = widgetCategory,
                fixedEventId = fixedEvent,
                textScalePercent = textScale.toInt(),
            ),
        )
        settingsScope.launch(Dispatchers.IO) {
            runCatching {
                DayMatterRepository.awaitLoaded()
                DayMatterWidgetProvider.requestUpdate(context.applicationContext)
            }.onFailure { android.util.Log.e("DayMatter", "Could not update Widget", it) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(UiText.settings()) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    tonalElevation = 2.dp,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(UiText.backupRestore(), fontWeight = FontWeight.Bold)

                        Text(UiText.localData(), fontWeight = FontWeight.Bold)
                        Text(
                            UiText.localDataDescription(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FilledTonalButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
                            Text(UiText.importCsv())
                        }
                        Button(onClick = onExport, modifier = Modifier.fillMaxWidth()) {
                            Text(UiText.exportCsv())
                        }
                        OutlinedButton(
                            onClick = onDeleteAll,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(UiText.deleteAllData())
                        }

                        if (onDeleteExpired != null) {
                            OutlinedButton(onClick = onDeleteExpired, modifier = Modifier.fillMaxWidth()) {
                                Text(UiText.deleteExpired())
                            }
                        }

                        HorizontalDivider()

                        Text(UiText.googleDrive(), fontWeight = FontWeight.Bold)
                        Text(
                            UiText.googleDriveDescription(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FilledTonalButton(onClick = onDriveBackup, modifier = Modifier.fillMaxWidth()) {
                            Text(UiText.googleDriveBackup())
                        }
                        Button(onClick = onDriveRestore, modifier = Modifier.fillMaxWidth()) {
                            Text(UiText.googleDriveRestore())
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(UiText.autoBackup(), modifier = Modifier.weight(1f))
                            Switch(checked = autoBackup, onCheckedChange = { enabled ->
                                scheduleFailed = !DriveAutoBackupJob.setEnabled(context, enabled)
                                autoBackup = DriveAutoBackupJob.isEnabled(context)
                            })
                        }
                        Text(UiText.autoBackupHint(), style = MaterialTheme.typography.bodySmall)
                        val last = driveStatus.lastSuccess
                        Text(if (last == 0L) UiText.noBackupYet() else UiText.lastBackup(
                            android.text.format.DateFormat.getMediumDateFormat(context).format(java.util.Date(last)) +
                                " " + android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(last)),
                        ))
                        if (scheduleFailed) Text(UiText.autoBackupScheduleFailed())
                        if (autoBackup && driveStatus.failed) Text(UiText.autoBackupRetry())

                    }
                }

                Surface(
                    tonalElevation = 2.dp,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(UiText.widgetSettings(), fontWeight = FontWeight.Bold)
                        WidgetChoice(
                            label = UiText.widgetCategoryFilter(),
                            current = EventCategory.entries.firstOrNull { it.name == widgetCategory }?.label
                                ?: UiText.allCategories(),
                            options = listOf(null to UiText.allCategories()) +
                                EventCategory.entries.map { it.name to it.label },
                            onSelected = { widgetCategory = it; applyWidgetAppearance() },
                        )
                        WidgetChoice(
                            label = UiText.widgetFixed(),
                            current = widgetEvents.firstOrNull { it.id == fixedEvent }?.title ?: UiText.widgetNoFixed(),
                            options = listOf(0L to UiText.widgetNoFixed()) + widgetEvents.map { it.id to it.title },
                            onSelected = { fixedEvent = it; applyWidgetAppearance() },
                        )
                        Text(UiText.widgetTextSize(textScale.toInt()), fontWeight = FontWeight.Bold)
                        Slider(
                            value = textScale,
                            onValueChange = { textScale = it },
                            onValueChangeFinished = { applyWidgetAppearance() },
                            valueRange = 85f..115f,
                            steps = 5,
                        )

                        Text(
                            UiText.widgetSettingsDescription(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(UiText.widgetPreview(), fontWeight = FontWeight.Bold)
                                WidgetAppearancePreview(
                                    backgroundTransparency = backgroundTransparency.toInt(),
                                    accentColor = accentColor,
                                    textScale = textScale / 100f,
                                )
                            }
                        }

                        Text(
                            "${UiText.widgetTransparency()} ${backgroundTransparency.toInt()}%",
                            fontWeight = FontWeight.Bold,
                        )
                        Slider(
                            value = backgroundTransparency,
                            onValueChange = { backgroundTransparency = it },
                            onValueChangeFinished = { applyWidgetAppearance() },
                            valueRange = 0f..100f,
                        )

                        Text(UiText.widgetColor(), fontWeight = FontWeight.Bold)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            colorOptions.forEach { option ->
                                WidgetColorSwatch(
                                    option = option,
                                    selected = accentColor == option.color,
                                    onClick = {
                                        accentColor = option.color
                                        applyWidgetAppearance()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(UiText.close()) }
        }
    )
}

@Composable
private fun <T> WidgetChoice(label: String, current: String, options: List<Pair<T, String>>, onSelected: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Text(label, fontWeight = FontWeight.Bold)
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(current, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, title) ->
                DropdownMenuItem(text = { Text(title) }, onClick = {
                    expanded = false
                    onSelected(value)
                })
            }
        }
    }
}

private data class WidgetColorOption(
    val label: String,
    val color: Int,
)

@Composable
private fun WidgetColorSwatch(
    option: WidgetColorOption,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    val borderColor = if (selected) Color.White else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(58.dp),
    ) {
        Surface(
            shape = shape,
            tonalElevation = if (selected) 6.dp else 1.dp,
            shadowElevation = if (selected) 4.dp else 0.dp,
            color = Color(option.color),
            border = androidx.compose.foundation.BorderStroke(2.dp, borderColor),
            modifier = Modifier
                .size(42.dp)
                .clickable(onClick = onClick),
        ) {}
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            option.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun WidgetAppearancePreview(
    backgroundTransparency: Int,
    accentColor: Int,
    textScale: Float,
) {
    val backgroundAlpha = ((100 - backgroundTransparency.coerceIn(0, 100)) * 255 / 100)
        .coerceIn(0, 255)
    val backgroundColor = Color(accentColor).copy(alpha = backgroundAlpha / 255f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = backgroundColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFFF3333).copy(alpha = 0.18f),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("24", color = Color(0xFFFF3333), fontWeight = FontWeight.Bold)
                    Text("日", color = Color(0x993A3A3A), fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        UiText.sampleEvent(),
                        fontSize = (16 * textScale).sp,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xE62C3442),
                    ) {
                        Text(
                            EventCategory.BIRTHDAY.label,
                            fontSize = (11 * textScale).sp,
                            color = Color(0xFFD9E2F2),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    "2026/05/24",
                    fontSize = (13 * textScale).sp,
                    color = Color(0xFFF1F5F9),
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text("18", color = Color(0xFFFF3333), fontWeight = FontWeight.Bold, fontSize = (21 * textScale).sp)
                Text(UiText.widgetUnit(18), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (15 * textScale).sp)
            }
        }
    }
}
