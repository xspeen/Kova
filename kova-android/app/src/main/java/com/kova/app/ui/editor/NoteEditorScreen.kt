package com.kova.app.ui.editor

import android.Manifest
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kova.app.data.NoteAttachment
import com.kova.app.data.NoteAttachments
import com.kova.app.ui.components.AttachmentImage
import com.kova.app.ui.components.ColorSwatchRow
import com.kova.app.ui.components.liquidGlass
import com.kova.app.viewmodel.NoteViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val reminderFormat = SimpleDateFormat("EEE, MMM d · HH:mm", Locale.getDefault())

private fun formatReminder(epochMs: Long): String = reminderFormat.format(Date(epochMs))

private fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

/**
 * Full-screen note editor. Auto-saves when leaving the screen. Supports the
 * color palette, pin toggle, delete-to-trash, image attachments, drawings,
 * voice recordings and local reminders.
 *
 * [createType] pre-opens the matching tool when launched from the plus-menu:
 * "text", "reminder", "image", "drawing" or "voice".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    viewModel: NoteViewModel,
    noteId: Long,
    createType: String = "text",
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val existing by viewModel.observeNote(noteId).collectAsState(initial = null)

    var initialized by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var colorIndex by remember { mutableIntStateOf(0) }
    var isPinned by remember { mutableStateOf(false) }
    var attachmentsJson by remember { mutableStateOf("") }
    var reminderAt by remember { mutableStateOf(0L) }
    var shouldSave by remember { mutableStateOf(true) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    // Drawing canvas overlay.
    var showDrawing by remember { mutableStateOf(false) }

    // Reminder pickers.
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var pendingDateMillis by remember { mutableStateOf<Long?>(null) }

    // Voice recording state.
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var playingPath by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(existing, noteId) {
        if (!initialized && (existing != null || noteId <= 0L)) {
            existing?.let { note ->
                title = note.title
                body = note.body
                colorIndex = note.colorIndex
                isPinned = note.isPinned
                attachmentsJson = note.attachments
                reminderAt = note.reminderAt
            }
            initialized = true
        }
    }

    val startRecording: () -> Unit = {
        runCatching {
            val file = NoteAttachments.newFile(context, "m4a")
            val mic = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mic.setAudioSource(MediaRecorder.AudioSource.MIC)
            mic.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mic.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mic.setOutputFile(file.absolutePath)
            mic.prepare()
            mic.start()
            recorder = mic
            recordingFile = file
            isRecording = true
            recordSeconds = 0
        }.onFailure {
            isRecording = false
        }
    }

    val stopRecording: () -> Unit = {
        val mic = recorder
        val file = recordingFile
        if (mic != null && file != null) {
            runCatching { mic.stop() }
            runCatching { mic.release() }
            recorder = null
            recordingFile = null
            isRecording = false
            attachmentsJson = NoteAttachments.withAdded(
                attachmentsJson,
                NoteAttachment(
                    type = NoteAttachments.TYPE_AUDIO,
                    path = file.absolutePath,
                    durationMs = recordSeconds * 1000L
                )
            )
            recordSeconds = 0
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startRecording()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val copied = withContext(Dispatchers.IO) {
                    runCatching {
                        val file = NoteAttachments.newFile(context, "jpg")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            file.outputStream().use { input.copyTo(it) }
                        }
                        file
                    }.getOrNull()
                }
                if (copied != null) {
                    attachmentsJson = NoteAttachments.withAdded(
                        attachmentsJson,
                        NoteAttachment(type = NoteAttachments.TYPE_IMAGE, path = copied.absolutePath)
                    )
                }
            }
        }
    }

    // Pre-open the matching tool when launched from the plus-menu.
    LaunchedEffect(initialized) {
        if (!initialized || noteId > 0L) return@LaunchedEffect
        when (createType) {
            "image" -> photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            "drawing" -> showDrawing = true
            "reminder" -> showDatePicker = true
            "voice" -> micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Recording timer.
    LaunchedEffect(isRecording) {
        while (isRecording) {
            delay(1000)
            recordSeconds += 1
        }
    }

    // Auto-save whenever the editor leaves composition (back, delete, etc.).
    DisposableEffect(Unit) {
        onDispose {
            if (isRecording) {
                stopRecording()
            }
            runCatching { player?.release() }
            player = null
            if (initialized && shouldSave) {
                val newTitle = title.trim()
                val hasAttachments = NoteAttachments.parse(attachmentsJson).isNotEmpty()
                if (newTitle.isNotEmpty() || body.isNotBlank() || hasAttachments) {
                    viewModel.saveNote(
                        existing = existing,
                        title = newTitle,
                        body = body,
                        colorIndex = colorIndex,
                        isPinned = isPinned,
                        attachments = attachmentsJson,
                        reminderAt = reminderAt
                    )
                }
            }
        }
    }

    BackHandler { onBack() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {},
                actions = {
                    IconButton(onClick = { isPinned = !isPinned }) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = if (isPinned) "Unpin note" else "Pin note",
                            tint = if (isPinned) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Delete note"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                val attachments = NoteAttachments.parse(attachmentsJson)
                val visuals = attachments.filter {
                    it.type == NoteAttachments.TYPE_IMAGE || it.type == NoteAttachments.TYPE_DRAWING
                }
                val audio = attachments.filter { it.type == NoteAttachments.TYPE_AUDIO }

                if (visuals.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp)
                    ) {
                        visuals.forEach { item ->
                            Box {
                                AttachmentImage(
                                    path = item.path,
                                    contentDescription = "Attachment preview",
                                    modifier = Modifier
                                        .size(150.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                IconButton(
                                    onClick = {
                                        attachmentsJson = NoteAttachments.withoutPath(
                                            attachmentsJson,
                                            item.path
                                        )
                                        scope.launch(Dispatchers.IO) {
                                            runCatching { File(item.path).delete() }
                                        }
                                    },
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Remove attachment",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
                audio.forEach { clip ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .liquidGlass(shape = RoundedCornerShape(14.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        IconButton(
                            onClick = {
                                val path = clip.path
                                if (playingPath == path) {
                                    runCatching {
                                        player?.stop()
                                        player?.release()
                                    }
                                    player = null
                                    playingPath = null
                                } else {
                                    runCatching {
                                        player?.release()
                                        val mediaPlayer = MediaPlayer()
                                        mediaPlayer.setDataSource(path)
                                        mediaPlayer.prepare()
                                        mediaPlayer.start()
                                        mediaPlayer.setOnCompletionListener {
                                            it.release()
                                            if (playingPath == path) {
                                                player = null
                                                playingPath = null
                                            }
                                        }
                                        player = mediaPlayer
                                        playingPath = path
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = if (playingPath == clip.path) {
                                    "Stop playback"
                                } else {
                                    "Play recording"
                                },
                                tint = if (playingPath == clip.path) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        Text(
                            text = "Voice note · ${formatDuration(clip.durationMs)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(
                            onClick = {
                                if (playingPath == clip.path) {
                                    runCatching {
                                        player?.stop()
                                        player?.release()
                                    }
                                    player = null
                                    playingPath = null
                                }
                                attachmentsJson = NoteAttachments.withoutPath(
                                    attachmentsJson,
                                    clip.path
                                )
                                scope.launch(Dispatchers.IO) {
                                    runCatching { File(clip.path).delete() }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "Remove recording",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                if (reminderAt > 0L) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .liquidGlass(shape = RoundedCornerShape(14.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Reminder · ${formatReminder(reminderAt)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        TextButton(onClick = { reminderAt = 0L }) {
                            Text(text = "Clear", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                TextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = {
                        Text(
                            text = "Title",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    textStyle = MaterialTheme.typography.titleLarge,
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                TextField(
                    value = body,
                    onValueChange = { body = it },
                    placeholder = {
                        Text(
                            text = "Note",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge,
                    minLines = 4,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (isRecording) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .liquidGlass(shape = RoundedCornerShape(16.dp))
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    RecordingDot()
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Recording voice note · ${recordSeconds}s",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = stopRecording) {
                        Text(text = "Done", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                IconButton(
                    onClick = {
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Image,
                        contentDescription = "Add image",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showDrawing = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Brush,
                        contentDescription = "Add drawing",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        if (isRecording) {
                            stopRecording()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (isRecording) "Stop recording" else "Record voice",
                        tint = if (isRecording) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(onClick = { showDatePicker = true }) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = "Set reminder",
                        tint = if (reminderAt > 0L) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                ColorSwatchRow(
                    selected = colorIndex,
                    onSelected = { colorIndex = it },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }

    if (showDrawing) {
        DrawingDialog(
            onSaved = { file ->
                showDrawing = false
                if (file != null) {
                    attachmentsJson = NoteAttachments.withAdded(
                        attachmentsJson,
                        NoteAttachment(type = NoteAttachments.TYPE_DRAWING, path = file.absolutePath)
                    )
                }
            },
            onDismiss = { showDrawing = false }
        )
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDateMillis = dateState.selectedDateMillis
                        showDatePicker = false
                        if (dateState.selectedDateMillis != null) {
                            showTimePicker = true
                        }
                    }
                ) {
                    Text(text = "Next", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(text = "Cancel", color = MaterialTheme.colorScheme.primary)
                }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState()
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Reminder time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val base = pendingDateMillis ?: System.currentTimeMillis()
                        val calendar = java.util.Calendar.getInstance()
                        calendar.timeInMillis = base
                        calendar.set(java.util.Calendar.HOUR_OF_DAY, timeState.hour)
                        calendar.set(java.util.Calendar.MINUTE, timeState.minute)
                        calendar.set(java.util.Calendar.SECOND, 0)
                        var millis = calendar.timeInMillis
                        if (millis <= System.currentTimeMillis()) {
                            millis += 24L * 60 * 60 * 1000
                        }
                        reminderAt = millis
                        if (Build.VERSION.SDK_INT >= 33) {
                            notificationPermissionLauncher.launch(
                                Manifest.permission.POST_NOTIFICATIONS
                            )
                        }
                        showTimePicker = false
                    }
                ) {
                    Text(text = "Set", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(text = "Cancel", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Move to trash?") },
            text = {
                Text(
                    if (existing != null) {
                        "This note will be moved to trash. You can restore it from there."
                    } else {
                        "This note has no content and will be discarded."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        shouldSave = false
                        existing?.let { viewModel.moveToTrash(it) }
                        onBack()
                    }
                ) {
                    Text(text = "Delete", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(text = "Cancel", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }
}

/** Small pulsing red dot for the recording indicator. */
@Composable
private fun RecordingDot() {
    val transition = rememberInfiniteTransition(label = "recDot")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "recDotAlpha"
    )
    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.error.copy(alpha = alpha))
    )
}
