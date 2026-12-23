package dev.noobiegg.cyclekeep

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState

@Composable
@Suppress("DEPRECATION") // Request an installer result when Android keeps the current version.
internal fun UpdateDialog(model: TrackerViewModel) {
    val context = LocalContext.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        model.updatePermissionReturned()
    }
    val installer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        model.updateInstallationReturned()
    }
    val apk = model.installRequest
    LaunchedEffect(apk, lifecycleState) {
        if (apk != null && lifecycleState.isAtLeast(Lifecycle.State.RESUMED)) {
            model.installRequestLaunched()
            try {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
                installer.launch(Intent(Intent.ACTION_INSTALL_PACKAGE).setData(uri)
                    .putExtra(Intent.EXTRA_RETURN_RESULT, true)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            } catch (_: Exception) {
                model.failUpdate("Couldn’t open Android’s installer. You can try again.")
            }
        }
    }

    val stage = model.updateStage ?: return
    val warning = stage == UpdateStage.REVIEW
    var backupExpanded by remember(stage) { mutableStateOf(false) }
    val canClose = warning || stage == UpdateStage.COMPLETE || stage == UpdateStage.FAILED || stage == UpdateStage.RECOVERY
    val title = when (stage) {
        UpdateStage.REVIEW -> "Update Cyclekeep"
        UpdateStage.COMPLETE -> "Update complete"
        UpdateStage.RECOVERY -> "History needs attention"
        UpdateStage.FAILED -> "Update interrupted"
        else -> "Updating Cyclekeep"
    }

    AlertDialog(
        onDismissRequest = model::dismissUpdate,
        properties = DialogProperties(dismissOnBackPress = canClose, dismissOnClickOutside = false),
        icon = if (warning) {
            { Icon(Icons.Default.Warning, contentDescription = "Warning", tint = Color(0xFFBC7900)) }
        } else null,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (warning) {
                    model.availableUpdate?.let { Text("Cyclekeep v${it.version} is ready to download.") }
                    Text("We recommend saving a portable backup in case an update fails or you need to reinstall.")
                    Text("After you tap Proceed, Cyclekeep won’t offer a cancel button. Android will still ask you to approve installation.")
                    PortableUpdateBackup(model, backupExpanded)
                } else {
                    if (stage != UpdateStage.FAILED) UpdateSteps(stage)
                    val detail = model.updateDetail ?: when (stage) {
                        UpdateStage.NEED_PERMISSION -> "Allow installs from Cyclekeep in Android settings to continue."
                        UpdateStage.INSTALLING -> "Approve the installation in Android, then reopen Cyclekeep to verify your history."
                        UpdateStage.COMPLETE -> "Your history matches the temporary backup."
                        UpdateStage.RECOVERY -> "Cyclekeep couldn’t verify your history after updating. You can restore the temporary backup."
                        else -> null
                    }
                    detail?.let { Text(it) }
                }
            }
        },
        confirmButton = {
            when (stage) {
                UpdateStage.REVIEW -> Row(
                    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Button(onClick = model::dismissUpdate, enabled = !model.busy,
                        modifier = Modifier.weight(0.9f), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp),
                        colors = cancelButtonColors()) {
                        Text("Cancel", maxLines = 1, fontSize = 12.sp)
                    }
                    Button(onClick = { backupExpanded = true }, enabled = !model.busy && !model.portableUpdateBackupSaved,
                        modifier = Modifier.weight(1.5f), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32), contentColor = Color.White)) {
                        Text(if (model.portableUpdateBackupSaved) "Backup saved" else "Save portable backup", maxLines = 1, fontSize = 10.sp)
                    }
                    Button(onClick = model::proceedWithUpdate, enabled = !model.busy,
                        modifier = Modifier.weight(0.9f), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp),
                        colors = proceedButtonColors()) { Text("Proceed", maxLines = 1, fontSize = 12.sp) }
                }
                UpdateStage.NEED_PERMISSION -> Button(onClick = {
                    try {
                        permission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", context.packageName, null)))
                    } catch (_: Exception) {
                        model.failUpdate("Couldn’t open Android’s install permissions. You can try again.")
                    }
                }) { Text("Allow installs") }
                UpdateStage.RECOVERY -> Button(onClick = model::recoverAfterUpdate, enabled = !model.busy) { Text("Restore temporary backup") }
                UpdateStage.COMPLETE, UpdateStage.FAILED -> Button(onClick = model::dismissUpdate, enabled = !model.busy) { Text("Done") }
                else -> Unit
            }
        },
        dismissButton = {
            if (stage == UpdateStage.RECOVERY) TextButton(onClick = model::dismissUpdate, enabled = !model.busy) { Text("Close") }
        },
    )
}

@Composable
private fun PortableUpdateBackup(model: TrackerViewModel, expanded: Boolean) {
    var password by remember { mutableStateOf("") }
    var repeated by remember { mutableStateOf("") }
    if (model.portableUpdateBackupSaved) {
        Text("Portable backup saved and verified.", color = Color(0xFF2E7D32))
    } else if (expanded) {
        Text("Leave the passphrase blank for a backup anyone with the file can open.")
        OutlinedTextField(
            password, { password = it }, label = { Text("Passphrase (optional)") },
            singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        if (password.isNotEmpty()) OutlinedTextField(
            repeated, { repeated = it }, label = { Text("Repeat passphrase") },
            singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        Button(
            onClick = {
                model.prepareExport("update-backup", password.toCharArray())
                password = ""
                repeated = ""
            },
            enabled = !model.busy && (password.isEmpty() || password == repeated),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32), contentColor = Color.White),
        ) { Text("Choose backup location") }
    }
    model.updateDetail?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}

@Composable
private fun UpdateSteps(stage: UpdateStage) {
    val activeStep = when (stage) {
        UpdateStage.DOWNLOADING -> 0
        UpdateStage.NEED_PERMISSION, UpdateStage.SAVING_COPY -> 1
        UpdateStage.INSTALLING -> 2
        UpdateStage.VERIFYING, UpdateStage.RECOVERY -> 3
        else -> 4
    }
    listOf("Download and verify APK", "Save temporary backup", "Install update", "Verify history").forEachIndexed { index, label ->
        val status = when {
            index < activeStep -> "Done"
            index > activeStep -> "Waiting"
            stage == UpdateStage.RECOVERY -> "Needs attention"
            stage == UpdateStage.NEED_PERMISSION -> "Waiting for Android permission"
            else -> "In progress"
        }
        Text("$label · $status", style = MaterialTheme.typography.bodyMedium)
    }
    if (stage != UpdateStage.COMPLETE && stage != UpdateStage.RECOVERY && stage != UpdateStage.NEED_PERMISSION) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

@Composable
internal fun proceedButtonColors() = ButtonDefaults.buttonColors(containerColor = Color(0xFF245CA6), contentColor = Color.White)

@Composable
internal fun cancelButtonColors() = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError)
