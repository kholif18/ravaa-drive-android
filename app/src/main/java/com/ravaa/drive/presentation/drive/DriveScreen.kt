package com.ravaa.drive.presentation.drive

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.google.accompanist.swiperefresh.SwipeRefresh
import com.google.accompanist.swiperefresh.rememberSwipeRefreshState
import com.ravaa.drive.data.api.DriveFile
import com.ravaa.drive.data.api.DriveFolder
import com.ravaa.drive.presentation.details.FileDetailsSheet
import com.ravaa.drive.presentation.details.ShareDialog
import com.ravaa.drive.presentation.details.VersionsSheet
import com.ravaa.drive.presentation.upload.UploadViewModel
import kotlinx.coroutines.launch
import com.ravaa.drive.presentation.upload.UploadWidget
import com.ravaa.drive.ui.theme.GlassBackground
import com.ravaa.drive.ui.theme.glassCard
import com.ravaa.drive.util.formatFileSize

/** My Drive ala Google Drive: search pill, breadcrumb folder, storage bar, list/grid, FAB+. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriveScreen(
    nav: NavController? = null,
    onSessionExpired: () -> Unit = {},
    onMenu: () -> Unit = {},
    vm: DriveViewModel = hiltViewModel(),
    uploadVm: UploadViewModel = hiltViewModel()
) {
    val files by vm.files.collectAsState()
    val uploads by uploadVm.uploads.collectAsState()
    val stack by vm.stack.collectAsState()
    val selectedIds by vm.selectedIds.collectAsState()
    val selectionMode = selectedIds.isNotEmpty()
    val isOffline by vm.isOffline.collectAsState()
    val pendingCount by vm.pendingCount.collectAsState(0)
    val storage by vm.storage.collectAsState()
    val error by vm.error.collectAsState()
    val refreshing = vm.loading.collectAsState().value
    var isGrid by remember { mutableStateOf(false) }
    var showFabSheet by remember { mutableStateOf(false) }
    var showNewFolder by remember { mutableStateOf(false) }
    var folderName by remember { mutableStateOf("") }
    var detailsItem by remember { mutableStateOf<Any?>(null) }
    var moveItem by remember { mutableStateOf<Any?>(null) }
    var shareItem by remember { mutableStateOf<Any?>(null) }
    var versionsFileId by remember { mutableStateOf<String?>(null) }
    val moveFolders by vm.moveFolders.collectAsState()
    val scope = rememberCoroutineScope()
    var renameTarget by remember { mutableStateOf<Triple<String, String, Boolean>?>(null) }
    var renameText by remember { mutableStateOf("") }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { vm.load(null); vm.loadStorage() }
    LaunchedEffect(uploads.any { it.status == "success" }) {
        if (uploads.any { it.status == "success" }) vm.refresh()
    }
    LaunchedEffect(error) {
        error?.let {
            if (it == "SESSION_EXPIRED") onSessionExpired()
            else {
                val result = snackbar.showSnackbar(message = it, actionLabel = "Retry")
                if (result == SnackbarResult.ActionPerformed) vm.refresh()
            }
            vm.clearError()
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        uris.forEach { uploadVm.enqueue(it, vm.currentFolderId()) }
    }

    fun itemId(f: Any): String =
        (f as? DriveFile)?.id ?: (f as? DriveFolder)?.id ?: ""

    fun openViewer(file: DriveFile) {
        nav?.navigate(viewerRoute(file, files))
    }

    fun onItemClick(f: Any) {
        if (selectionMode) {
            vm.toggleSelect(itemId(f))
            return
        }
        when (f) {
            is DriveFolder -> vm.openFolder(f)
            is DriveFile -> openViewer(f)
            else -> detailsItem = f
        }
    }

    GlassBackground {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbar) },
            floatingActionButton = {
                FloatingActionButton(onClick = { showFabSheet = true }) { Icon(Icons.Filled.Add, "Create or upload") }
            }
        ) { pad ->
            Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp)) {
                // Hamburger + search pill ala Google Drive
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onMenu, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Menu, "Open menu", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Box(
                        Modifier
                            .weight(1f)
                            .glassCard(28.dp)
                            .clickable { nav?.navigate("search") }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Search, null, tint = MaterialTheme.colorScheme.onSurface.copy(0.85f))
                            Spacer(Modifier.width(12.dp))
                            Text("Search in Drive", color = MaterialTheme.colorScheme.onSurface.copy(0.85f), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                // Mode seleksi (long-press): ganti breadcrumb jadi action bar.
                // Back keluar dari mode ini dulu (bukan keluar layar).
                androidx.activity.compose.BackHandler(enabled = selectionMode) { vm.clearSelection() }
                if (selectionMode) {
                    val selectedItems = files.filter { itemId(it) in selectedIds }
                    val single = selectedItems.singleOrNull()
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { vm.clearSelection() }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Close, "Clear selection", tint = MaterialTheme.colorScheme.onSurface)
                        }
                        Text(
                            "${selectedIds.size} selected",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { vm.downloadSelected { msg -> scope.launch { snackbar.showSnackbar(msg) } } },
                            modifier = Modifier.size(48.dp)
                        ) { Icon(Icons.Filled.Download, "Download", tint = MaterialTheme.colorScheme.onSurface) }
                        IconButton(
                            onClick = { vm.starSelected() },
                            modifier = Modifier.size(48.dp)
                        ) { Icon(Icons.Filled.StarBorder, "Star", tint = MaterialTheme.colorScheme.onSurface) }
                        if (single != null) {
                            IconButton(
                                onClick = { shareItem = single },
                                modifier = Modifier.size(48.dp)
                            ) { Icon(Icons.Filled.People, "Share", tint = MaterialTheme.colorScheme.onSurface) }
                            IconButton(
                                onClick = { moveItem = single },
                                modifier = Modifier.size(48.dp)
                            ) { Icon(Icons.Filled.DriveFileMove, "Move", tint = MaterialTheme.colorScheme.onSurface) }
                        }
                        IconButton(
                            onClick = {
                                val ids = selectedItems.map { itemId(it) }
                                vm.deleteSelected()
                                scope.launch {
                                    val r = snackbar.showSnackbar("Moved to Trash", actionLabel = "Undo")
                                    if (r == SnackbarResult.ActionPerformed) vm.undoTrash(ids)
                                }
                            },
                            modifier = Modifier.size(48.dp)
                        ) { Icon(Icons.Filled.Delete, "Move to Trash", tint = Color(0xFFF87171)) }
                    }
                }
                // Banner offline + antrean menunggu sync
                if (isOffline) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .glassCard(12.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            if (pendingCount > 0) "Offline · $pendingCount changes waiting"
                            else "Offline · showing cached files",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFBBF24)
                        )
                    }
                } else if (pendingCount > 0) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .glassCard(12.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            "$pendingCount changes waiting to sync…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(0.75f)
                        )
                    }
                }
                // Breadcrumb folder (sembunyi saat mode seleksi)
                if (!selectionMode) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "My Drive",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (stack.isEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(0.75f),
                        modifier = Modifier.clickable { vm.openCrumb(-1) }
                    )
                    stack.forEachIndexed { i, folder ->
                        Text("  /  ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(0.55f))
                        Text(
                            folder.name,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (i == stack.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(0.75f),
                            modifier = Modifier.clickable { vm.openCrumb(i) }
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { isGrid = !isGrid }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            if (isGrid) Icons.Filled.ViewList else Icons.Filled.GridView,
                            if (isGrid) "Switch to list view" else "Switch to grid view",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = { vm.refresh() }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Refresh, "Refresh", modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
                }
                // Storage bar mini
                storage?.let { st ->
                    val pct = if (st.limit > 0) (st.used.toDouble() / st.limit).coerceIn(0.0, 1.0).toFloat() else 0f
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        LinearProgressIndicator(
                            progress = { pct },
                            modifier = Modifier.weight(1f).height(4.dp),
                            trackColor = MaterialTheme.colorScheme.onSurface.copy(0.1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${formatFileSize(st.used)} of ${formatFileSize(st.limit)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(0.8f)
                        )
                    }
                }
                UploadWidget(uploadVm)
                SwipeRefresh(
                    state = rememberSwipeRefreshState(refreshing),
                    onRefresh = { vm.refresh() },
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (isGrid && files.isNotEmpty()) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(files) { f ->
                            DriveGridItem(
                                f,
                                onClick = { onItemClick(f) },
                                onLongPress = { vm.toggleSelect(itemId(f)) },
                                selected = itemId(f) in selectedIds,
                                imageLoader = vm.imageLoader,
                                thumbUrl = vm::thumbUrl
                            )
                        }
                        }
                    } else {
                        DriveItemsList(
                            files,
                            "No files here yet",
                            onItemClick = { onItemClick(it) },
                            onMoreClick = { detailsItem = it },
                            selectedIds = selectedIds,
                            onLongPress = { vm.toggleSelect(itemId(it)) },
                            imageLoader = vm.imageLoader,
                            thumbUrl = vm::thumbUrl,
                            isLoading = refreshing,
                            emptyActionLabel = "Upload files",
                            onEmptyAction = { picker.launch("*/*") }
                        )
                    }
                }
            }
            if (showFabSheet) {
                ModalBottomSheet(
                    onDismissRequest = { showFabSheet = false },
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                ) {
                ListItem(headlineContent = { Text("Upload file", color = MaterialTheme.colorScheme.onSurface) }, leadingContent = { Icon(Icons.Filled.Upload, null, tint = MaterialTheme.colorScheme.onSurface.copy(0.9f)) }, modifier = Modifier.clickable { showFabSheet = false; picker.launch("*/*") })
                ListItem(headlineContent = { Text("New folder", color = MaterialTheme.colorScheme.onSurface) }, leadingContent = { Icon(Icons.Filled.CreateNewFolder, null, tint = MaterialTheme.colorScheme.onSurface.copy(0.9f)) }, modifier = Modifier.clickable { showFabSheet = false; folderName = ""; showNewFolder = true })
                    Spacer(Modifier.height(24.dp))
                }
                if (showNewFolder) {
                    AlertDialog(
                        onDismissRequest = { showNewFolder = false },
                        title = { Text("New folder") },
                        text = { OutlinedTextField(value = folderName, onValueChange = { folderName = it }, label = { Text("Folder name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
                        confirmButton = {
                            TextButton(onClick = {
                                if (folderName.isNotBlank()) vm.createFolder(folderName.trim(), vm.currentFolderId())
                                showNewFolder = false
                            }) { Text("Create") }
                        },
                        dismissButton = { TextButton(onClick = { showNewFolder = false }) { Text("Cancel") } }
                    )
                }
            }
            detailsItem?.let { item ->
                val isFolder = item is DriveFolder
                val file = item as? DriveFile
                FileDetailsSheet(
                    item = item,
                    onDismiss = { detailsItem = null },
                    onToggleStar = { vm.toggleStar(it) },
                    onRename = { id, current -> renameTarget = Triple(id, current, isFolder); renameText = current },
                    onTrash = { id ->
                        if (isFolder) vm.trashFolder(id) else vm.trashFile(id)
                        scope.launch {
                            val r = snackbar.showSnackbar("Moved to Trash", actionLabel = "Undo")
                            if (r == SnackbarResult.ActionPerformed) vm.undoTrash(listOf(id))
                        }
                    },
                    onDownload = { id ->
                        scope.launch {
                            try {
                                val saved = vm.downloadToPublic(id, file?.name ?: "download", file?.mimeType)
                                snackbar.showSnackbar("Saved to Download: $saved")
                            } catch (e: Exception) {
                                snackbar.showSnackbar(com.ravaa.drive.util.ErrorMessages.userMessage(e))
                            }
                        }
                    },
                    onMove = { moveItem = item },
                    onShare = { shareItem = item },
                    onCopy = { vm.copyItem(itemId(item), isFolder) },
                    onVersions = { versionsFileId = itemId(item) }
                )
            }
            moveItem?.let { item ->
                val isFolder = item is DriveFolder
                MoveDialog(
                    folders = moveFolders,
                    onNavigate = { vm.loadMoveFolders(it) },
                    onDismiss = { moveItem = null },
                    onMove = { target ->
                        vm.moveItem(itemId(item), target)
                        moveItem = null
                    }
                )
            }
            shareItem?.let { item ->
                val file = item as? DriveFile
                val folder = item as? DriveFolder
                ShareDialog(
                    vm = vm,
                    itemId = itemId(item),
                    itemName = file?.name ?: folder?.name ?: "",
                    isFolder = item is DriveFolder,
                    onDismiss = { shareItem = null }
                )
            }
            versionsFileId?.let { fid ->
                VersionsSheet(vm = vm, fileId = fid, fileName = "", onDismiss = { versionsFileId = null })
            }
            renameTarget?.let { (id, _, isFolder) ->
                AlertDialog(
                    onDismissRequest = { renameTarget = null },
                    title = { Text("Rename") },
                    text = { OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
                    confirmButton = {
                        TextButton(onClick = {
                            if (renameText.isNotBlank()) {
                                if (isFolder) vm.renameFolder(id, renameText.trim()) else vm.renameFile(id, renameText.trim())
                            }
                            renameTarget = null
                        }) { Text("Save") }
                    },
                    dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DriveGridItem(
    f: Any,
    onClick: () -> Unit = {},
    onLongPress: () -> Unit = {},
    selected: Boolean = false,
    imageLoader: coil.ImageLoader? = null,
    thumbUrl: (String) -> String = { "" }
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .glassCard(16.dp)
            .border(
                2.dp,
                if (selected) Color(0xFF3B82F6) else Color.Transparent,
                RoundedCornerShape(16.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongPress)
    ) {
        Column(Modifier.padding(12.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                val file = f as? DriveFile
                val folder = f as? com.ravaa.drive.data.api.DriveFolder
                if (folder != null) {
                    androidx.compose.foundation.Image(
                        androidx.compose.ui.res.painterResource(com.ravaa.drive.R.drawable.kora_folder),
                        contentDescription = folder.name,
                        modifier = Modifier.size(48.dp)
                    )
                } else if (file != null) {
                    FileIcon(file, 48.dp, imageLoader, thumbUrl(file.id).takeIf { imageLoader != null })
                } else {
                    Icon(Icons.Filled.InsertDriveFile, null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onSurface.copy(0.85f))
                }
                if (selected) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        null,
                        tint = Color(0xFF3B82F6),
                        modifier = Modifier.size(20.dp).align(Alignment.TopEnd)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(f.let { (it as? DriveFile)?.name ?: (it as? com.ravaa.drive.data.api.DriveFolder)?.name ?: "Unknown" }, style = MaterialTheme.typography.bodySmall, maxLines = 2, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
