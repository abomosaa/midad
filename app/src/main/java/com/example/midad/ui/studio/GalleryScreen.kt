package com.example.midad.ui.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.midad.R
import com.example.midad.data.LawhaEntity
import java.text.DateFormat
import java.util.Date

@Composable
fun GalleryScreen(lawhas: List<LawhaEntity>, onOpen: (LawhaEntity) -> Unit, onNew: () -> Unit, onDelete: (LawhaEntity) -> Unit) {
    var deleting by remember { mutableStateOf<LawhaEntity?>(null) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.studio_gallery), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f).padding(vertical = 12.dp))
            Button(onClick = onNew, modifier = Modifier.padding(vertical = 8.dp)) { Text(stringResource(R.string.studio_new)) }
        }
        Text(stringResource(R.string.studio_gallery_hint), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 16.dp))
        if (lawhas.isEmpty()) Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.studio_gallery_empty), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.studio_gallery_empty_body))
                Button(onClick = onNew) { Text(stringResource(R.string.studio_new)) }
            }
        } else LazyVerticalGrid(columns = GridCells.Adaptive(155.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(lawhas, key = { it.id }) { lawha ->
                val d = remember(lawha.canvasJson) { runCatching { decodeStudioDocument(lawha.canvasJson) }.getOrNull() }
                Card(Modifier.fillMaxWidth()) {
                    Column {
                        val description = stringResource(R.string.studio_preview, lawha.title)
                        if (d != null) Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clickable { onOpen(lawha) }.semantics { contentDescription = description }) {
                            val scale = minOf(size.width / d.width, size.height / d.height)
                            val native = drawContext.canvas.nativeCanvas
                            native.save(); native.translate((size.width - d.width * scale) / 2f, (size.height - d.height * scale) / 2f)
                            renderStudioDocument(native, d, d.width * scale, d.height * scale); native.restore()
                        } else Text(stringResource(R.string.studio_corrupt), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp).heightIn(min = 80.dp))
                        Text(lawha.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 12.dp).clickable { onOpen(lawha) })
                        Text(DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(lawha.updatedAt)), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { onOpen(lawha) }) { Text(stringResource(R.string.studio_open)) }
                            TextButton(onClick = { deleting = lawha }) { Text(stringResource(R.string.studio_delete), color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
    }
    deleting?.let { item -> AlertDialog(onDismissRequest = { deleting = null }, title = { Text(stringResource(R.string.studio_delete)) },
        text = { Text(stringResource(R.string.studio_delete_confirm, item.title)) },
        confirmButton = { TextButton(onClick = { onDelete(item); deleting = null }) { Text(stringResource(R.string.studio_delete)) } },
        dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.studio_cancel)) } }) }
}
