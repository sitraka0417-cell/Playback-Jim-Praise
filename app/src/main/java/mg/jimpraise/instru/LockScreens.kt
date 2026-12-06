package mg.jimpraise.instru

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private const val MAX_PIN = 8
private const val MIN_PIN = 4

@Composable
fun PinDots(count: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(maxOf(count, MIN_PIN)) { i ->
            Box(
                Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(
                        if (i < count) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    )
            )
        }
    }
}

@Composable
private fun PadKey(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(66.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
fun PinPad(
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onFingerprint: (() -> Unit)?
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        listOf("123", "456", "789").forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                row.forEach { ch ->
                    PadKey(onClick = { onDigit(ch) }) { Text(ch.toString(), fontSize = 26.sp) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            if (onFingerprint != null) {
                PadKey(onClick = onFingerprint) {
                    Icon(Icons.Filled.Fingerprint, "Empreinte digitale", Modifier.size(30.dp))
                }
            } else {
                Spacer(Modifier.size(66.dp))
            }
            PadKey(onClick = { onDigit('0') }) { Text("0", fontSize = 26.sp) }
            PadKey(onClick = onBackspace) {
                Icon(Icons.AutoMirrored.Filled.Backspace, "Effacer")
            }
        }
    }
}

@Composable
fun SetupPinScreen(vm: AppViewModel) {
    var first by remember { mutableStateOf<String?>(null) }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Icon(
            Icons.Filled.Lock, null,
            Modifier.size(44.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text(
            "Jim Praise Instru",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            if (first == null) "Créez votre code PIN (4 à 8 chiffres)" else "Confirmez votre code PIN",
            textAlign = TextAlign.Center
        )
        PinDots(pin.length)
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }
        PinPad(
            onDigit = { if (pin.length < MAX_PIN) pin += it },
            onBackspace = { pin = pin.dropLast(1) },
            onFingerprint = null
        )
        Button(
            onClick = {
                val f = first
                if (f == null) {
                    first = pin
                    pin = ""
                    error = null
                } else if (pin == f) {
                    vm.setupPin(pin)
                } else {
                    error = "Les codes ne correspondent pas. Recommencez."
                    first = null
                    pin = ""
                }
            },
            enabled = pin.length >= MIN_PIN,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (first == null) "Continuer" else "Valider") }
    }
}

@Composable
fun LockScreen(vm: AppViewModel, onBiometric: () -> Unit) {
    val ctx = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var wait by remember { mutableStateOf(vm.lockRemainingSeconds()) }

    LaunchedEffect(Unit) {
        while (true) {
            wait = vm.lockRemainingSeconds()
            delay(500)
        }
    }

    val canFinger = vm.biometricEnabled && Biometrics.canUse(ctx)

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Icon(
            Icons.Filled.Lock, null,
            Modifier.size(44.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text(
            "Jim Praise Instru",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text("Entrez votre code PIN")
        PinDots(pin.length)
        val msg = if (wait > 0) "Trop d'essais. Réessayez dans $wait s" else error
        msg?.let {
            Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }
        PinPad(
            onDigit = { if (pin.length < MAX_PIN) pin += it },
            onBackspace = { pin = pin.dropLast(1) },
            onFingerprint = if (canFinger) onBiometric else null
        )
        Button(
            onClick = {
                if (!vm.verifyPin(pin)) {
                    pin = ""
                    error = "Code incorrect"
                    wait = vm.lockRemainingSeconds()
                }
            },
            enabled = pin.length >= MIN_PIN && wait == 0L,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Déverrouiller") }
    }
}
