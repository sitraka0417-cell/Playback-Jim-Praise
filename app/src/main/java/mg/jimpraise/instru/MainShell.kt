@file:OptIn(ExperimentalMaterial3Api::class)

package mg.jimpraise.instru

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.launch

@Composable
fun MainShell(vm: AppViewModel, activity: FragmentActivity) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val ctx = LocalContext.current
    var showAbout by remember { mutableStateOf(false) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(Unit) {
        vm.events.collect { snackbar.showSnackbar(it) }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> vm.importUris(uris) }
    val pickAudio: () -> Unit = {
        vm.skipNextLock = true
        importLauncher.launch(arrayOf("audio/*"))
    }

    BackHandler(enabled = drawerState.isOpen || vm.screen != Screen.Library) {
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        } else {
            vm.screen = Screen.Library
        }
    }

    fun go(action: () -> Unit) {
        action()
        scope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                DrawerHeader(vm.tracks.size)
                val pad = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                NavigationDrawerItem(
                    label = { Text("Bibliothèque") },
                    icon = { Icon(Icons.Filled.LibraryMusic, null) },
                    selected = vm.screen == Screen.Library && !vm.favoritesOnly,
                    onClick = { go { vm.favoritesOnly = false; vm.screen = Screen.Library } },
                    modifier = pad
                )
                NavigationDrawerItem(
                    label = { Text("Favoris") },
                    icon = { Icon(Icons.Filled.Favorite, null) },
                    selected = vm.screen == Screen.Library && vm.favoritesOnly,
                    onClick = { go { vm.favoritesOnly = true; vm.screen = Screen.Library } },
                    modifier = pad
                )
                NavigationDrawerItem(
                    label = { Text("Lecteur") },
                    icon = { Icon(Icons.Filled.MusicNote, null) },
                    selected = vm.screen == Screen.Player,
                    onClick = { go { vm.screen = Screen.Player } },
                    modifier = pad
                )
                HorizontalDivider(Modifier.padding(vertical = 8.dp, horizontal = 16.dp))
                NavigationDrawerItem(
                    label = { Text("Minuterie de sommeil") },
                    icon = { Icon(Icons.Filled.Timer, null) },
                    badge = {
                        if (vm.sleepRemainingMs > 0) Text(formatTime(vm.sleepRemainingMs))
                    },
                    selected = false,
                    onClick = { go { vm.showSleepDialog = true } },
                    modifier = pad
                )
                NavigationDrawerItem(
                    label = { Text("Paramètres") },
                    icon = { Icon(Icons.Filled.Settings, null) },
                    selected = vm.screen == Screen.Settings,
                    onClick = { go { vm.screen = Screen.Settings } },
                    modifier = pad
                )
                NavigationDrawerItem(
                    label = { Text("À propos") },
                    icon = { Icon(Icons.Filled.Info, null) },
                    selected = false,
                    onClick = { go { showAbout = true } },
                    modifier = pad
                )
                HorizontalDivider(Modifier.padding(vertical = 8.dp, horizontal = 16.dp))
                NavigationDrawerItem(
                    label = { Text("Verrouiller maintenant") },
                    icon = { Icon(Icons.Filled.Lock, null) },
                    selected = false,
                    onClick = { go { vm.lockNow() } },
                    modifier = pad
                )
            }
        }
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            when (vm.screen) {
                                Screen.Library -> if (vm.favoritesOnly) "Favoris" else "Bibliothèque"
                                Screen.Player -> "Lecteur"
                                Screen.Settings -> "Paramètres"
                            }
                        )
                    },
                    navigationIcon = {
                        if (vm.screen == Screen.Player) {
                            IconButton(onClick = { vm.screen = Screen.Library }) {
                                Icon(Icons.Filled.KeyboardArrowDown, "Réduire")
                            }
                        } else {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Filled.Menu, "Menu")
                            }
                        }
                    },
                    actions = {
                        if (vm.sleepRemainingMs > 0) {
                            Text(
                                "⏱ ${formatTime(vm.sleepRemainingMs)}",
                                modifier = Modifier.padding(end = 12.dp),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (vm.screen != Screen.Player && vm.currentTrack != null) MiniPlayer(vm)
            },
            floatingActionButton = {
                if (vm.screen == Screen.Library) {
                    ExtendedFloatingActionButton(
                        onClick = pickAudio,
                        icon = { Icon(Icons.Filled.Add, null) },
                        text = { Text("Importer") }
                    )
                }
            }
        ) { padding ->
            Box(Modifier.padding(padding)) {
                when (vm.screen) {
                    Screen.Library -> LibraryScreen(vm, pickAudio)
                    Screen.Player -> PlayerScreen(vm)
                    Screen.Settings -> SettingsScreen(vm, activity)
                }
            }
        }
    }

    if (vm.showSleepDialog) {
        AlertDialog(
            onDismissRequest = { vm.showSleepDialog = false },
            title = { Text("Minuterie de sommeil") },
            text = {
                Column {
                    listOf(
                        0 to "Désactiver",
                        15 to "15 minutes",
                        30 to "30 minutes",
                        45 to "45 minutes",
                        60 to "1 heure",
                        90 to "1 h 30"
                    ).forEach { (minutes, label) ->
                        TextButton(onClick = {
                            vm.startSleep(minutes)
                            vm.showSleepDialog = false
                        }) { Text(label) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { vm.showSleepDialog = false }) { Text("Fermer") }
            }
        )
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("Jim Praise Instru") },
            text = {
                Text(
                    "Version 1.0.0\n\n" +
                        "Lecteur d'instrus (playback) pour Jim Praise : importez vos fichiers MP3 ou WAV, " +
                        "ils sont gardés dans l'application, protégés par PIN et empreinte digitale.\n\n" +
                        "Astuce : chaque morceau mémorise sa tonalité et son tempo."
                )
            },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun DrawerHeader(count: Int) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.primaryContainer
                    )
                )
            )
            .statusBarsPadding()
            .padding(20.dp)
    ) {
        Column {
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.MusicNote, null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Jim Praise Instru",
                color = MaterialTheme.colorScheme.onPrimary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                "$count audio${if (count > 1) "s" else ""}",
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
fun MiniPlayer(vm: AppViewModel) {
    val t = vm.currentTrack ?: return
    Surface(
        tonalElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { vm.screen = Screen.Player }
    ) {
        Column(Modifier.navigationBarsPadding()) {
            LinearProgressIndicator(
                progress = {
                    if (vm.durationMs > 0) {
                        (vm.positionMs.toFloat() / vm.durationMs).coerceIn(0f, 1f)
                    } else 0f
                },
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.MusicNote, null, tint = MaterialTheme.colorScheme.primary)
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                ) {
                    Text(
                        t.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "${formatTime(vm.positionMs)} / ${formatTime(vm.durationMs)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(onClick = { vm.previous() }) {
                    Icon(Icons.Filled.SkipPrevious, "Précédent")
                }
                IconButton(onClick = { vm.togglePlay() }) {
                    Icon(
                        if (vm.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        if (vm.isPlaying) "Pause" else "Lecture"
                    )
                }
                IconButton(onClick = { vm.next() }) {
                    Icon(Icons.Filled.SkipNext, "Suivant")
                }
            }
        }
    }
}
