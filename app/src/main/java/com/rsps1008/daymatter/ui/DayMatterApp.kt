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
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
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
import com.rsps1008.daysmatter.widget.WidgetAppearanceStore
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
    val categoryPager = rememberPagerState { CategoryFilter.entries.size }
    val categoryPageStates = rememberSaveableStateHolder()

    if (showSettings) {
        SettingsScreen(
            widgetEvents = targets.filter { (event, target) -> event.showInWidget && !target.isBefore(today) },
            today = today,
            snackbarHostState = snackbarHostState,
            onWidgetAppearanceChanged = { appearance ->
                WidgetAppearanceStore.save(context, appearance)
                scope.launch(Dispatchers.IO) {
                    runCatching {
                        DayMatterRepository.awaitLoaded()
                        DayMatterWidgetProvider.requestUpdate(context.applicationContext)
                    }.onFailure { error ->
                        if (error is kotlinx.coroutines.CancellationException) throw error
                        android.util.Log.e("DayMatter", "Could not update Widget", error)
                    }
                }
            },
            onDeleteExpired = if (pastCount > 0) {
                { showDeletePastConfirm = true }
            } else null,
            onDismiss = { showSettings = false },
            onImport = { importLauncher.launch(arrayOf("text/*")) },
            onExport = { exportLauncher.launch("daymatter-${LocalDate.now()}.csv") },
            onDriveBackup = { startDriveAction(DriveAction.BACKUP) },
            onDriveRestore = { showDriveRestoreModeDialog = true },
            onDeleteAll = { showClearAllConfirm = true },
        )
    } else {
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
                        .padding(top = 12.dp),
                ) {
                    CategoryTabs(
                        selected = CategoryFilter.entries[categoryPager.currentPage],
                        onSelected = { category ->
                            scope.launch { categoryPager.animateScrollToPage(category.ordinal) }
                        },
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                    categoryPageStates.SaveableStateProvider("categoryPages") {
                        HorizontalPager(
                            state = categoryPager,
                            modifier = Modifier.fillMaxSize(),
                        ) { page ->
                            val category = CategoryFilter.entries[page]
                            val (upcoming, past) = remember(targets, today, category, query) {
                                val search = query.trim()
                                targets.filter { (event, _) ->
                                    category.matches(event.category) && event.title.contains(search, ignoreCase = true)
                                }.partition { !it.second.isBefore(today) }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 12.dp),
                            ) {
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CategoryTabs(
    selected: CategoryFilter,
    onSelected: (CategoryFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CategoryFilter.entries.forEach { item ->
            val requester = remember { BringIntoViewRequester() }
            val isSelected = selected == item
            LaunchedEffect(isSelected) {
                if (isSelected) requester.bringIntoView()
            }
            FilterChip(
                modifier = Modifier.bringIntoViewRequester(requester),
                selected = isSelected,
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
