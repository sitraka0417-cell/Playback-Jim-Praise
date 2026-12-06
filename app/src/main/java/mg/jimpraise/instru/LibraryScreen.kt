@file:OptIn(ExperimentalMaterial3Api::class)

package mg.jimpraise.instru

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun LibraryScreen(vm: AppViewModel, onImport: () -> Unit) {
    var renaming by remember { mutableStateOf<Track?>(null) }
    var deleting by remember { mutableStateOf<Track?>(null) }
    val list = vm.visibleTracks

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = vm.query,
            onValueChange = { vm.query = it },
            singleLine = true,
            placeholder = { Text("Rechercher un audio") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = {
                if (vm.query.isNotEmpty()) {
                    IconButton(onClick = { vm.query = "" }) {
                        Icon(Icons.Filled.Close, "Effacer")
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
        Row(
            Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !vm.favoritesOnly,
                onClick = { vm.favoritesOnly = false },
                label = { Text("Tous") }
            )
            FilterChip(
                selected = vm.favoritesOnly,
                onClick = { vm.favoritesOnly = true },
                label = { Text("Favoris") },
                leadingIcon = { Icon(Icons.Filled.Favorite, null, Modifier.size(18.dp)) }
            )
        }
        if (vm.importing) {
            Text(
                "Importation en cours…",
                modifier = Modifier.padding(start = 16.dp, top = 8.dp),
                style = MaterialTheme.typography.bodySmall
            )
            LinearProgressIndicator(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            )
        }

        if (list.isEmpty()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Filled.LibraryMusic, null,
                    Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    if (vm.tracks.isEmpty()) "Aucun audio pour le moment"
                    else "Aucun résultat",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 12.dp)
                )
                if (vm.tracks.isEmpty()) {
                    Text(
                        "Importez vos instrus MP3 ou WAV : ils seront gardés dans l'application.",
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    Button(onClick = onImport) { Text("Importer des audios") }
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                items(list, key = { it.id }) { t ->
                    TrackRow(
                        t = t,
                        isCurrent = t.id == vm.currentId,
                        isPlaying = vm.isPlaying,
                        onClick = { vm.onTrackClicked(t) },
                        onFav = { vm.toggleFavorite(t) },
                        onRename = { renaming = t },
                        onDelete = { deleting = t }
                    )
                }
            }
        }
    }

    renaming?.let { t ->
        var text by remember(t.id) { mutableStateOf(t.title) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Renommer") },
            text = {
                OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(
                    onClick = { vm.rename(t, text); renaming = null },
                    enabled = text.isNotBlank()
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { renaming = null }) { Text("Annuler") }
            }
        )
    }

    deleting?.let { t ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Supprimer ?") },
            text = { Text("« ${t.title} » sera supprimé de l'application.") },
            confirmButton = {
                TextButton(onClick = { vm.delete(t); deleting = null }) { Text("Supprimer") }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text("Annuler") }
            }
        )
    }
}

@Composable
private fun TrackRow(
    t: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onFav: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = {
            Text(
                t.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
            )
        },
        supportingContent = {
            Text(
                buildString {
                    append(formatTime(t.durationMs))
                    if (t.semitones != 0) {
                        append("  ·  ")
                        if (t.semitones > 0) append("+")
                        append("${t.semitones} ½ ton")
                    }
                    if (t.tempo != 1f) append("  ·  ${"%.2f".format(t.tempo)}x")
                }
            )
        },
        leadingContent = {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCurrent) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isCurrent && isPlaying) Icons.Filled.GraphicEq else Icons.Filled.MusicNote,
                    null,
                    tint = if (isCurrent) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onFav) {
                    Icon(
                        if (t.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        "Favori",
                        tint = if (t.favorite) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Filled.MoreVert, "Plus")
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Renommer") },
                            onClick = { menu = false; onRename() }
                        )
                        DropdownMenuItem(
                            text = { Text("Supprimer") },
                            onClick = { menu = false; onDelete() }
                        )
                    }
                }
            }
        }
    )
}
