@file:OptIn(ExperimentalMaterial3Api::class)

package mg.jimpraise.instru

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun PlayerScreen(vm: AppViewModel) {
    val t = vm.currentTrack
    val view = LocalView.current
    val keepOn = vm.keepScreenOn
    DisposableEffect(keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }

    if (t == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "Choisissez un audio dans la bibliothèque",
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(32.dp)
            )
        }
        return
    }

    val cs = MaterialTheme.colorScheme
    var drag by remember { mutableStateOf<Float?>(null) }
    val dur = vm.durationMs.coerceAtLeast(1L).toFloat()
    val pos = drag ?: vm.positionMs.toFloat().coerceIn(0f, dur)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Pochette
        Box(
            Modifier
                .size(190.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(cs.primary, cs.secondary))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.MusicNote, null,
                Modifier.size(88.dp),
                tint = Color.White
            )
        }

        Text(
            t.title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        // Barre de progression
        Column(Modifier.fillMaxWidth()) {
            Slider(
                value = pos,
                onValueChange = { drag = it },
                onValueChangeFinished = {
                    drag?.let { vm.seekTo(it.toLong()) }
                    drag = null
                },
                valueRange = 0f..dur
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(pos.toLong()), style = MaterialTheme.typography.bodySmall)
                Text(formatTime(vm.durationMs), style = MaterialTheme.typography.bodySmall)
            }
        }

        // Commandes
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.toggleShuffle() }) {
                Icon(
                    Icons.Filled.Shuffle, "Aléatoire",
                    tint = if (vm.shuffle) cs.primary else cs.onSurfaceVariant
                )
            }
            IconButton(onClick = { vm.previous() }) {
                Icon(Icons.Filled.SkipPrevious, "Précédent", Modifier.size(34.dp))
            }
            FilledIconButton(onClick = { vm.togglePlay() }, modifier = Modifier.size(68.dp)) {
                Icon(
                    if (vm.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    if (vm.isPlaying) "Pause" else "Lecture",
                    Modifier.size(38.dp)
                )
            }
            IconButton(onClick = { vm.next() }) {
                Icon(Icons.Filled.SkipNext, "Suivant", Modifier.size(34.dp))
            }
            IconButton(onClick = { vm.cycleRepeat() }) {
                Icon(
                    if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne
                    else Icons.Filled.Repeat,
                    "Répéter",
                    tint = if (vm.repeatMode == Player.REPEAT_MODE_OFF) cs.onSurfaceVariant
                    else cs.primary
                )
            }
        }

        // Outils musicien
        Card(Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Outils musicien",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                // Tonalité
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tonalité", style = MaterialTheme.typography.titleSmall)
                    TextButton(
                        onClick = { vm.updateSemitones(0) },
                        enabled = vm.semitones != 0
                    ) { Text("Original") }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(onClick = { vm.updateSemitones(vm.semitones - 1) }) {
                        Icon(Icons.Filled.Remove, "Baisser")
                    }
                    val n = vm.semitones
                    Text(
                        if (n == 0) "Original"
                        else "${if (n > 0) "+" else ""}$n demi-ton${if (abs(n) > 1) "s" else ""}",
                        modifier = Modifier.width(150.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium
                    )
                    FilledTonalIconButton(onClick = { vm.updateSemitones(vm.semitones + 1) }) {
                        Icon(Icons.Filled.Add, "Monter")
                    }
                }

                // Tempo
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Tempo  ${"%.2f".format(vm.tempo)}x",
                        style = MaterialTheme.typography.titleSmall
                    )
                    TextButton(
                        onClick = { vm.resetTempo() },
                        enabled = vm.tempo != 1f
                    ) { Text("Normal") }
                }
                Slider(
                    value = vm.tempo,
                    onValueChange = { vm.updateTempo((it * 20).roundToInt() / 20f) },
                    onValueChangeFinished = { vm.persistParams() },
                    valueRange = 0.5f..1.5f,
                    steps = 19
                )
                Text(
                    "Le tempo change sans modifier la hauteur. Tonalité et tempo sont mémorisés pour ce morceau.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )

                // Boucle A-B
                Text("Boucle A-B", style = MaterialTheme.typography.titleSmall)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { vm.markA() },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) { Text("A  ${vm.loopA?.let { formatTime(it) } ?: "--:--"}", maxLines = 1) }
                    OutlinedButton(
                        onClick = { vm.markB() },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) { Text("B  ${vm.loopB?.let { formatTime(it) } ?: "--:--"}", maxLines = 1) }
                    TextButton(
                        onClick = { vm.clearLoop() },
                        enabled = vm.loopA != null || vm.loopB != null
                    ) { Text("Effacer") }
                }
                if (vm.loopA != null && vm.loopB != null) {
                    Text(
                        "Boucle active : le passage A → B se répète.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.primary
                    )
                }

                // Minuterie
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Timer, null, tint = cs.onSurfaceVariant)
                        Text(
                            "  Minuterie de sommeil",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    TextButton(onClick = { vm.showSleepDialog = true }) {
                        Text(if (vm.sleepRemainingMs > 0) formatTime(vm.sleepRemainingMs) else "Régler")
                    }
                }
            }
        }
    }
}
