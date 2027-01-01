package com.ravaa.drive.presentation.search

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.ravaa.drive.presentation.drive.DriveItemsList
import com.ravaa.drive.presentation.drive.DriveViewModel

@Composable
fun SearchScreen(
    vm: DriveViewModel = hiltViewModel(),
    onMenu: () -> Unit = {},
    nav: androidx.navigation.NavController? = null
) {
    var q by remember { mutableStateOf("") }
    val files by vm.files.collectAsState()
    val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onMenu, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Menu, "Menu", tint = MaterialTheme.colorScheme.onSurface)
            }
            Text("Search", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        }
        OutlinedTextField(
            value = q,
            onValueChange = { q = it; vm.search(it) },
            label = { Text("Search My Drive", color = MaterialTheme.colorScheme.onSurface.copy(0.7f)) },
            placeholder = { Text("At least 2 characters…", color = MaterialTheme.colorScheme.onSurface.copy(0.4f)) },
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.onSurface.copy(0.06f),
                unfocusedContainerColor = MaterialTheme.colorScheme.onSurface.copy(0.04f),
                focusedBorderColor = Color(0xFF3B82F6),
                unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(0.14f),
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                cursorColor = Color(0xFF3B82F6)
            )
        )
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = false,
                onClick = {},
                label = { Text("Docs", color = MaterialTheme.colorScheme.onSurface.copy(0.85f)) },
                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = false, borderColor = MaterialTheme.colorScheme.onSurface.copy(0.25f))
            )
            FilterChip(
                selected = false,
                onClick = {},
                label = { Text("Images", color = MaterialTheme.colorScheme.onSurface.copy(0.85f)) },
                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = false, borderColor = MaterialTheme.colorScheme.onSurface.copy(0.25f))
            )
            FilterChip(
                selected = false,
                onClick = {},
                label = { Text("Audio", color = MaterialTheme.colorScheme.onSurface.copy(0.85f)) },
                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = false, borderColor = MaterialTheme.colorScheme.onSurface.copy(0.25f))
            )
        }
        if (q.trim().length >= 2) {
            Text("Results for \"$q\"", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(0.75f))
            DriveItemsList(
                files,
                "No results found",
                onItemClick = {
                    val file = it as? com.ravaa.drive.data.api.DriveFile ?: return@DriveItemsList
                    nav?.navigate(com.ravaa.drive.presentation.drive.viewerRoute(file, files))
                },
                imageLoader = vm.imageLoader,
                thumbUrl = vm::thumbUrl
            )
        } else {
            Text("Type at least 2 characters to search", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(0.75f))
        }
    }
}
