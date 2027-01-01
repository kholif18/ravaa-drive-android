package com.ravaa.drive.presentation.drive

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import com.ravaa.drive.R
import com.ravaa.drive.data.api.DriveFile
import com.ravaa.drive.data.api.DriveFolder
import com.ravaa.drive.ui.theme.KoraIcons
import com.ravaa.drive.ui.theme.glassCard
import com.ravaa.drive.util.formatDate
import com.ravaa.drive.util.formatFileSize

/** Icon file Kora full-color; gambar/video coba thumbnail server dulu. */
@Composable
fun FileIcon(
    file: DriveFile,
    size: Dp,
    imageLoader: ImageLoader? = null,
    thumbUrl: String? = null
) {
    val kora = KoraIcons.forFile(file.name, file.mimeType ?: "")
    if (imageLoader != null && thumbUrl != null && KoraIcons.isPreviewable(file.name, file.mimeType ?: "")) {
        AsyncImage(
            model = thumbUrl,
            contentDescription = file.name,
            imageLoader = imageLoader,
            placeholder = painterResource(kora),
            error = painterResource(kora),
            fallback = painterResource(kora),
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(RoundedCornerShape(8.dp))
        )
    } else {
        Image(
            painterResource(kora),
            contentDescription = file.name,
            modifier = Modifier.size(size)
        )
    }
}

/** Galeri swipe khusus gambar: (ids joined ",", index file saat ini). */
fun galleryArgs(files: List<Any>, currentId: String): Pair<String, Int> {
    val ids = files.mapNotNull { item ->
        (item as? DriveFile)?.takeIf { f ->
            com.ravaa.drive.presentation.viewer.ViewerViewModel.viewerKind(f.name, f.mimeType ?: "") ==
                com.ravaa.drive.presentation.viewer.ViewerKind.IMAGE
        }?.id
    }
    return ids.joinToString(",") to ids.indexOf(currentId).coerceAtLeast(0)
}

/** Route viewer lengkap dengan galeri (untuk swipe next/previous). */
fun viewerRoute(file: DriveFile, files: List<Any>): String {
    val (gallery, index) = galleryArgs(files, file.id)
    return "viewer?fileId=${file.id}" +
        "&name=${android.net.Uri.encode(file.name)}" +
        "&mime=${android.net.Uri.encode(file.mimeType ?: "")}" +
        "&gallery=$gallery&index=$index"
}

/**
 * Daftar file/folder datar ala Google Drive (skill google-drive-android-ui):
 * baris sentuh besar tanpa kartu per item, folder selalu di depan di data.
 * Dipakai Drive, Search, Starred, Shared, Recent, Trash, Photos.
 * Keadaan pertama: skeleton (isLoading), kosong: ikon + kalimat + aksi opsional.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DriveItemsList(
    files: List<Any>,
    emptyText: String = "Empty",
    onItemClick: (Any) -> Unit = {},
    onMoreClick: (Any) -> Unit = onItemClick,
    selectedIds: Set<String> = emptySet(),
    onLongPress: (Any) -> Unit = {},
    imageLoader: ImageLoader? = null,
    thumbUrl: (String) -> String = { "" },
    trailing: (@Composable (Any) -> Unit)? = null,
    isLoading: Boolean = false,
    emptyActionLabel: String? = null,
    onEmptyAction: (() -> Unit)? = null
) {
    val selectionMode = selectedIds.isNotEmpty()
    if (isLoading && files.isEmpty()) {
        // Skeleton baris — bukan spinner tengah layar.
        val bar = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 4.dp)) {
            items(7) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(bar))
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Box(Modifier.fillMaxWidth(0.7f).height(14.dp).clip(RoundedCornerShape(7.dp)).background(bar))
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth(0.45f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(bar))
                    }
                }
            }
        }
    } else if (files.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                Icon(
                    Icons.Filled.Folder, contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                )
                Spacer(Modifier.height(16.dp))
                Text(emptyText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(0.7f))
                if (emptyActionLabel != null && onEmptyAction != null) {
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onEmptyAction, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(emptyActionLabel)
                    }
                }
            }
        }
    } else {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            items(files) { f ->
                val file = f as? DriveFile
                val folder = f as? DriveFolder
                val id = file?.id ?: folder?.id ?: ""
                val name = file?.name ?: folder?.name ?: "Unknown"
                val isFolder = folder != null
                val selected = id in selectedIds
                // Metadata share (B2/B3): "Shared by X • edit" di Shared with me,
                // atau tanda "Shared" di listing biasa.
                val shareMeta = file?.share ?: folder?.share
                val sharedByName = shareMeta?.sharedBy?.fullName?.takeIf { it.isNotBlank() }
                    ?: shareMeta?.sharedBy?.email
                val shareLabel = when {
                    shareMeta != null && sharedByName != null ->
                        listOfNotNull("Shared by $sharedByName", shareMeta.permission?.takeIf { it.isNotBlank() }).joinToString(" • ")
                    shareMeta != null -> "Shared with me"
                    file?.shared == true || folder?.shared == true -> "Shared"
                    else -> null
                }
                val sub = if (isFolder) {
                    listOfNotNull(shareLabel, "Folder").joinToString(" • ")
                } else {
                    val parts = mutableListOf<String>()
                    if (file?.isStarred == true) parts.add("★")
                    shareLabel?.let { parts.add(it) }
                    parts.add(formatFileSize(file?.fileSize ?: 0L))
                    formatDate(file?.updatedAt).takeIf { it.isNotBlank() }?.let { parts.add(it) }
                    parts.joinToString(" • ")
                }
                ListItem(
                    headlineContent = { Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 2, color = MaterialTheme.colorScheme.onSurface) },
                    supportingContent = { Text(sub, style = MaterialTheme.typography.labelSmall, maxLines = 1, color = MaterialTheme.colorScheme.onSurface.copy(0.65f)) },
                    leadingContent = {
                        if (selected) {
                            Icon(Icons.Filled.CheckCircle, "Selected", modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                        } else if (isFolder) {
                            Image(
                                painterResource(R.drawable.kora_folder),
                                contentDescription = name,
                                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))
                            )
                        } else if (file != null) {
                            FileIcon(file, 40.dp, imageLoader, thumbUrl(file.id).takeIf { imageLoader != null })
                        } else {
                            Icon(Icons.Filled.InsertDriveFile, name, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurface.copy(0.85f))
                        }
                    },
                    trailingContent = {
                        trailing?.invoke(f) ?: IconButton(
                            onClick = { onMoreClick(f) },
                            modifier = Modifier.size(48.dp)
                        ) { Icon(Icons.Filled.MoreVert, "More actions for $name", tint = MaterialTheme.colorScheme.onSurface.copy(0.8f)) }
                    },
                    colors = ListItemDefaults.colors(
                        containerColor = if (selected)
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .combinedClickable(
                            onClick = { if (selectionMode) onLongPress(f) else onItemClick(f) },
                            onLongClick = { onLongPress(f) }
                        )
                )
            }
        }
    }
}
