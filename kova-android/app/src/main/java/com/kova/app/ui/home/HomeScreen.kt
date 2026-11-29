package com.kova.app.ui.home

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kova.app.data.NoteEntity
import com.kova.app.ui.components.AmbientBackdrop
import com.kova.app.ui.components.EmptyState
import com.kova.app.ui.components.NoteCard
import com.kova.app.ui.components.SkeletonNoteGrid
import com.kova.app.ui.components.liquidGlass
import com.kova.app.ui.splash.KovaLogo
import com.kova.app.ui.theme.KovaCapsule
import com.kova.app.ui.theme.KovaMotionDuration
import com.kova.app.ui.theme.expressiveSpring
import com.kova.app.ui.theme.gentleSpring
import com.kova.app.viewmodel.NoteViewModel
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** Which list the home screen is showing, driven by the navigation drawer. */
enum class HomeSection(val title: String) {
    NOTES("Notes"),
    ARCHIVE("Archive"),
    TRASH("Trash")
}

/** One option in the expanding plus-button create menu. */
private data class CreateOption(val type: String, val label: String, val icon: ImageVector)

private val createOptions = listOf(
    CreateOption("text", "New note", Icons.Rounded.Edit),
    CreateOption("reminder", "Reminder", Icons.Outlined.Notifications),
    CreateOption("image", "Image note", Icons.Outlined.Image),
    CreateOption("drawing", "Drawing", Icons.Rounded.Brush),
    CreateOption("voice", "Voice note", Icons.Rounded.Mic)
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    viewModel: NoteViewModel,
    onEditNote: (Long) -> Unit,
    onCreateNote: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    var section by rememberSaveable { mutableStateOf(HomeSection.NOTES) }
    var createMenuOpen by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val query by viewModel.query.collectAsState()
    val isReady by viewModel.isReady.collectAsState()
    val gridColumns by viewModel.gridColumns.collectAsState()
    val activeNotes by viewModel.activeNotes.collectAsState()
    val archivedNotes by viewModel.archivedNotes.collectAsState()
    val trashedNotes by viewModel.trashedNotes.collectAsState()

    var showEmptyTrashDialog by remember { mutableStateOf(false) }
    var exportTarget by remember { mutableStateOf<NoteEntity?>(null) }

    // Per-note export: one shared launcher; the card sets [exportTarget]
    // before launching so the result handler knows which note to write.
    val exportNoteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val target = exportTarget
        if (uri != null && target != null) {
            scope.launch {
                val json = JSONObject().apply {
                    put("version", 1)
                    put("notes", JSONArray().put(NoteViewModel.noteToJson(target)))
                }
                val written = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toString().toByteArray(Charsets.UTF_8))
                        true
                    } ?: false
                }.getOrDefault(false)
                if (!written) {
                    Toast.makeText(context, "Could not write file", Toast.LENGTH_SHORT).show()
                }
            }
        }
        exportTarget = null
    }

    // Export-all backup from the drawer.
    val exportAllLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = viewModel.buildExportJson()
                    if (json.isBlank()) {
                        Toast.makeText(context, "Nothing to export", Toast.LENGTH_SHORT).show()
                    } else {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                        }
                        Toast.makeText(context, "Backup saved", Toast.LENGTH_SHORT).show()
                    }
                }.onFailure {
                    Toast.makeText(context, "Could not write file", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Import from a JSON backup file.
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes().toString(Charsets.UTF_8)
                    } ?: ""
                }.getOrDefault("")
                if (text.isBlank()) {
                    Toast.makeText(context, "Could not read file", Toast.LENGTH_SHORT).show()
                } else {
                    val imported = viewModel.importNotes(text)
                    Toast.makeText(
                        context,
                        "Imported $imported notes",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            KovaDrawer(
                currentSection = section,
                onSectionSelected = { selected ->
                    section = selected
                    createMenuOpen = false
                    scope.launch { drawerState.close() }
                },
                onSettingsSelected = {
                    scope.launch { drawerState.close() }
                    onOpenSettings()
                },
                onExportAll = {
                    scope.launch { drawerState.close() }
                    exportAllLauncher.launch("kova-notes-backup.json")
                },
                onImportNotes = {
                    scope.launch { drawerState.close() }
                    importLauncher.launch(
                        arrayOf(
                            "application/json",
                            "text/plain",
                            "application/octet-stream",
                            "*/*"
                        )
                    )
                }
            )
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            AmbientBackdrop(modifier = Modifier.matchParentSize(), intensity = 0.6f)
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    TopAppBar(
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .liquidGlass(shape = KovaCapsule),
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(
                                    imageVector = Icons.Rounded.Menu,
                                    contentDescription = "Open navigation drawer"
                                )
                            }
                        },
                        title = {
                            TextField(
                                value = query,
                                onValueChange = viewModel::setQuery,
                                placeholder = {
                                    Text(
                                        text = "Search notes",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge,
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
                        },
                        actions = {
                            if (section == HomeSection.TRASH && trashedNotes.isNotEmpty()) {
                                IconButton(onClick = { showEmptyTrashDialog = true }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteSweep,
                                        contentDescription = "Empty trash"
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent
                        )
                    )
                },
                floatingActionButton = {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        createOptions.forEach { option ->
                            AnimatedVisibility(
                                visible = createMenuOpen,
                                enter = scaleIn(
                                    initialScale = 0.5f,
                                    animationSpec = expressiveSpring()
                                ) + fadeIn(tween(KovaMotionDuration.FAST)),
                                exit = scaleOut(tween(150)) + fadeOut(tween(150))
                            ) {
                                CreateMenuPill(
                                    label = option.label,
                                    icon = option.icon,
                                    onClick = {
                                        createMenuOpen = false
                                        onCreateNote(option.type)
                                    }
                                )
                            }
                        }
                        val fabRotation by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = if (createMenuOpen) 135f else 0f,
                            animationSpec = gentleSpring(),
                            label = "fabRotation"
                        )
                        FloatingActionButton(
                            onClick = { createMenuOpen = !createMenuOpen },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            shape = RoundedCornerShape(26.dp),
                            modifier = Modifier
                                .size(72.dp)
                                .graphicsLayer { rotationZ = fabRotation }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = if (createMenuOpen) {
                                    "Close create menu"
                                } else {
                                    "Open create menu"
                                }
                            )
                        }
                    }
                }
            ) { padding ->
                AnimatedContent(
                    targetState = section,
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        val direction = if (forward) 1 else -1
                        (slideInHorizontally(animationSpec = tween(300)) { full ->
                            direction * full / 6
                        } + fadeIn(tween(300))) togetherWith
                            (slideOutHorizontally(animationSpec = tween(300)) { full ->
                                -direction * full / 6
                            } + fadeOut(tween(300)))
                    },
                    label = "homeSection"
                ) { activeSection ->
                    val notes: List<NoteEntity> = when (activeSection) {
                        HomeSection.NOTES -> activeNotes
                        HomeSection.ARCHIVE -> archivedNotes
                        HomeSection.TRASH -> trashedNotes
                    }
                    SectionBody(
                        section = activeSection,
                        notes = notes,
                        query = query,
                        isReady = isReady,
                        gridColumns = gridColumns,
                        contentPadding = padding,
                        onEditNote = onEditNote,
                        viewModel = viewModel,
                        onExportNote = {
                            exportTarget = it
                            exportNoteLauncher.launch("kova-note.json")
                        }
                    )
                }
                if (createMenuOpen) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.25f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { createMenuOpen = false }
                    )
                }
            }
        }
    }

    if (showEmptyTrashDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyTrashDialog = false },
            title = { Text("Empty trash?") },
            text = { Text("All notes in trash will be deleted forever. This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEmptyTrashDialog = false
                        viewModel.emptyTrash()
                    }
                ) {
                    Text(text = "Empty trash", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyTrashDialog = false }) {
                    Text(text = "Cancel", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SectionBody(
    section: HomeSection,
    notes: List<NoteEntity>,
    query: String,
    isReady: Boolean,
    gridColumns: Int,
    contentPadding: PaddingValues,
    onEditNote: (Long) -> Unit,
    viewModel: NoteViewModel,
    onExportNote: (NoteEntity) -> Unit
) {
    val searchActive = query.isNotBlank() && section == HomeSection.NOTES
    when {
        !isReady -> SkeletonNoteGrid(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
        )
        notes.isEmpty() && searchActive -> EmptyState(
            icon = Icons.Outlined.SearchOff,
            title = "No results",
            message = "Nothing matches \"$query\".",
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
        )
        notes.isEmpty() -> EmptyState(
            icon = when (section) {
                HomeSection.NOTES -> Icons.AutoMirrored.Filled.Notes
                HomeSection.ARCHIVE -> Icons.Outlined.Archive
                HomeSection.TRASH -> Icons.Outlined.Delete
            },
            title = when (section) {
                HomeSection.NOTES -> "No notes yet"
                HomeSection.ARCHIVE -> "Nothing archived"
                HomeSection.TRASH -> "Trash is empty"
            },
            message = when (section) {
                HomeSection.NOTES ->
                    "Tap the plus button to capture your first thought."
                HomeSection.ARCHIVE ->
                    "Archived notes rest here, out of the way but never lost."
                HomeSection.TRASH ->
                    "Deleted notes wait here until you remove them forever."
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
        )
        else -> LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(gridColumns.coerceIn(1, 3)),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 12.dp,
                bottom = 96.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalItemSpacing = 12.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
        ) {
            itemsIndexed(
                items = notes,
                key = { _, note -> note.id }
            ) { index, note ->
                StaggeredAppear(index = index) {
                    NoteCard(
                        note = note,
                        inTrash = section == HomeSection.TRASH,
                        inArchive = section == HomeSection.ARCHIVE,
                        onOpen = { onEditNote(note.id) },
                        onTogglePin = { viewModel.togglePin(note) },
                        onToggleArchive = { viewModel.toggleArchive(note) },
                        onDelete = { viewModel.moveToTrash(note) },
                        onDeleteForever = { viewModel.deleteForever(note) },
                        onRestore = { viewModel.restoreFromTrash(note) },
                        onColorChange = { colorIndex ->
                            viewModel.saveNote(
                                existing = note,
                                title = note.title,
                                body = note.body,
                                colorIndex = colorIndex,
                                isPinned = note.isPinned
                            )
                        },
                        onExport = { onExportNote(note) }
                    )
                }
            }
        }
    }
}

/**
 * Card entrance animation: each card fades in and slides up with a small
 * per-index delay, producing a staggered cascade on first appearance.
 */
@Composable
private fun StaggeredAppear(index: Int, content: @Composable () -> Unit) {
    val progress = remember { Animatable(0f) }
    val settleSpec = gentleSpring<Float>()
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay((index.coerceAtMost(10) * 40).toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = settleSpec
        )
    }
    Box(
        modifier = Modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * 40f
        }
    ) {
        content()
    }
}

/** A liquid-glass pill for one create-menu option. */
@Composable
private fun CreateMenuPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .liquidGlass(shape = KovaCapsule)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun KovaDrawer(
    currentSection: HomeSection,
    onSectionSelected: (HomeSection) -> Unit,
    onSettingsSelected: () -> Unit,
    onExportAll: () -> Unit,
    onImportNotes: () -> Unit
) {
    ModalDrawerSheet {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 12.dp)
            ) {
                KovaLogo(logoSize = 40.dp)
                Spacer(modifier = Modifier.size(14.dp))
                Column {
                    Text(
                        text = "Kova",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Your thoughts. Yours alone.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            HorizontalDivider()

            Spacer(modifier = Modifier.height(8.dp))
            DrawerItem(
                label = HomeSection.NOTES.title,
                icon = Icons.AutoMirrored.Filled.Notes,
                selected = currentSection == HomeSection.NOTES,
                onClick = { onSectionSelected(HomeSection.NOTES) }
            )
            DrawerItem(
                label = HomeSection.ARCHIVE.title,
                icon = Icons.Outlined.Archive,
                selected = currentSection == HomeSection.ARCHIVE,
                onClick = { onSectionSelected(HomeSection.ARCHIVE) }
            )
            DrawerItem(
                label = HomeSection.TRASH.title,
                icon = Icons.Outlined.Delete,
                selected = currentSection == HomeSection.TRASH,
                onClick = { onSectionSelected(HomeSection.TRASH) }
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Text(
                text = "Library tools",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 8.dp)
            )
            DrawerItem(
                label = "Export notes",
                icon = Icons.Outlined.FileDownload,
                selected = false,
                onClick = onExportAll
            )
            DrawerItem(
                label = "Import notes",
                icon = Icons.Outlined.FileUpload,
                selected = false,
                onClick = onImportNotes
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            DrawerItem(
                label = "Settings",
                icon = Icons.Outlined.Settings,
                selected = false,
                onClick = onSettingsSelected
            )

            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "Kova 1.0.3",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
private fun DrawerItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        label = { Text(text = label) },
        icon = { Icon(imageVector = icon, contentDescription = null) },
        selected = selected,
        onClick = onClick,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}
