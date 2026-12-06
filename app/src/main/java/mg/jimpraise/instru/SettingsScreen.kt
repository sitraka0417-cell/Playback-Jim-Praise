@file:OptIn(ExperimentalMaterial3Api::class)

package mg.jimpraise.instru

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
    )
}

@Composable
fun SettingsScreen(vm: AppViewModel, activity: FragmentActivity) {
    val ctx = LocalContext.current
    var showChangePin by remember { mutableStateOf(false) }
    val storageBytes = remember(vm.tracks) { vm.storageBytes() }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        SectionTitle("Sécurité")
        ListItem(
            headlineContent = { Text("Empreinte digitale") },
            supportingContent = {
                Text(
                    if (Biometrics.canUse(ctx)) "Déverrouiller l'application avec l'empreinte"
                    else "Aucune empreinte enregistrée sur ce téléphone"
                )
            },
            trailingContent = {
                Switch(
                    checked = vm.biometricEnabled,
                    onCheckedChange = { want ->
                        if (!want) {
                            vm.setBiometric(false)
                        } else if (!Biometrics.canUse(ctx)) {
                            vm.toast("Aucune empreinte n'est enregistrée sur ce téléphone")
                        } else {
                            Biometrics.prompt(
                                activity = activity,
                                title = "Activer l'empreinte",
                                subtitle = "Confirmez avec votre empreinte",
                                negative = "Annuler",
                                onSuccess = { vm.setBiometric(true) }
                            )
                        }
                    }
                )
            }
        )
        ListItem(
            headlineContent = { Text("Changer le code PIN") },
            supportingContent = { Text("4 à 8 chiffres") },
            modifier = Modifier.clickableItem { showChangePin = true }
        )
        ListItem(
            headlineContent = { Text("Verrouillage automatique") },
            supportingContent = { Text("Délai avant de redemander le code quand l'app passe en arrière-plan") }
        )
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(0 to "Immédiat", 30 to "30 s", 60 to "1 min", 300 to "5 min").forEach { (s, label) ->
                FilterChip(
                    selected = vm.autoLockSeconds == s,
                    onClick = { vm.setAutoLock(s) },
                    label = { Text(label) }
                )
            }
        }
        ListItem(
            headlineContent = { Text("Bloquer les captures d'écran") },
            supportingContent = { Text("Masque aussi l'aperçu dans les applications récentes") },
            trailingContent = {
                Switch(
                    checked = vm.blockScreenshots,
                    onCheckedChange = { vm.updateBlockScreenshots(it) }
                )
            }
        )

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        SectionTitle("Lecture")
        ListItem(
            headlineContent = { Text("Garder l'écran allumé") },
            supportingContent = { Text("Pendant que le lecteur est ouvert (pratique pour jouer)") },
            trailingContent = {
                Switch(
                    checked = vm.keepScreenOn,
                    onCheckedChange = { vm.updateKeepScreenOn(it) }
                )
            }
        )

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        SectionTitle("Apparence")
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(0 to "Système", 1 to "Clair", 2 to "Sombre").forEach { (m, label) ->
                FilterChip(
                    selected = vm.themeMode == m,
                    onClick = { vm.updateThemeMode(m) },
                    label = { Text(label) }
                )
            }
        }

        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        SectionTitle("Stockage")
        ListItem(
            headlineContent = { Text("${vm.tracks.size} audio(s) dans l'application") },
            supportingContent = {
                Text("%.1f Mo utilisés".format(storageBytes / 1_048_576.0))
            }
        )
    }

    if (showChangePin) {
        ChangePinDialog(vm) { showChangePin = false }
    }
}

private fun Modifier.clickableItem(onClick: () -> Unit): Modifier =
    this.then(Modifier.clickable(onClick = onClick))

@Composable
private fun PinField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) onChange(it) },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
    )
}

@Composable
private fun ChangePinDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    var old by remember { mutableStateOf("") }
    var new1 by remember { mutableStateOf("") }
    var new2 by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Changer le code PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PinField("Code actuel", old) { old = it }
                PinField("Nouveau code (4 à 8 chiffres)", new1) { new1 = it }
                PinField("Confirmer le nouveau code", new2) { new2 = it }
                err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    new1.length < 4 -> err = "Le nouveau code doit avoir au moins 4 chiffres"
                    new1 != new2 -> err = "Les deux nouveaux codes sont différents"
                    !vm.changePin(old, new1) -> err = "Code actuel incorrect"
                    else -> {
                        vm.toast("Code PIN modifié")
                        onDismiss()
                    }
                }
            }) { Text("Valider") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}
