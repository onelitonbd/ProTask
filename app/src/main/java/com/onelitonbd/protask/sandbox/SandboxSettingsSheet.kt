package com.onelitonbd.protask.sandbox

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.compose.runtime.livedata.observeAsState

private val Panel = Color(0xFF202024)
private val Muted = Color(0xFF8E8D94)
private val Main = Color(0xFFE8E7EB)
private val Purple = Color(0xFF8A7CFF)

@Composable
fun SandboxSettingsSheet(
    manager: SandboxManager,
    smokeResult: String?,
    smokeError: String?,
    smokeRunning: Boolean,
    onInstall: () -> Unit,
    onCancelInstall: () -> Unit,
    onSmokeTest: () -> Unit,
    onReset: () -> Unit,
) {
    val context = LocalContext.current
    val workInfoList by WorkManager.getInstance(context)
        .getWorkInfosForUniqueWorkLiveData(UbuntuInstallWorker.UNIQUE_WORK_NAME)
        .observeAsState(initial = emptyList())
    val workInfo = workInfoList.firstOrNull {
        it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.BLOCKED
    } ?: workInfoList.lastOrNull()
    val active = workInfo?.state == WorkInfo.State.ENQUEUED ||
        workInfo?.state == WorkInfo.State.RUNNING || workInfo?.state == WorkInfo.State.BLOCKED
    val installed = manager.isUbuntuInstalled()
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var freeBytes by remember { mutableStateOf<Long?>(null) }
    var usedBytes by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(workInfo?.state, installed) {
        freeBytes = runCatching { manager.availableBytes() }.getOrNull()
        usedBytes = if (installed) runCatching { manager.ubuntuBytes() }.getOrNull() else 0L
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp).padding(bottom = 30.dp),
    ) {
        Text("Local Sandbox", color = Main, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(7.dp))
        Text("Install Ubuntu only when you choose. The root filesystem lives in ProTask app storage; your selected project folder is stored separately.", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
        Spacer(Modifier.height(18.dp))

        InfoCard {
            Text("Ubuntu ${UbuntuInstallWorker.UBUNTU_RELEASE} · ARM64", color = Main, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(5.dp))
            Text("About 29 MB download; reserve at least 350 MB free app storage for extraction and system files.", color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
            if (freeBytes != null) {
                Text("Available now: ${formatBytes(freeBytes!!)}", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 7.dp))
            }
            if (installed && usedBytes != null) {
                Text("Ubuntu rootfs: ${formatBytes(usedBytes!!)}", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Spacer(Modifier.height(14.dp))

        if (!manager.isSupported) {
            InfoCard {
                Text("This build or device does not include the arm64 PRoot runtime.", color = Color(0xFFFFB4AB), fontSize = 13.sp, lineHeight = 18.sp)
                Text("Install Ubuntu from an official ProTask arm64 build. Ubuntu is not bundled in the APK.", color = Muted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp))
            }
        } else if (active) {
            val stage = workInfo?.progress?.getString(UbuntuInstallWorker.KEY_STAGE) ?: "preparing"
            val progress = workInfo?.progress?.getInt(UbuntuInstallWorker.KEY_PROGRESS, -1) ?: -1
            Text("${stage.replaceFirstChar(Char::uppercase)}${if (progress >= 0) " · $progress%" else ""}", color = Main, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            if (progress >= 0) LinearProgressIndicator(progress = progress / 100f, modifier = Modifier.fillMaxWidth())
            else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            TextButton(onClick = onCancelInstall, modifier = Modifier.padding(top = 4.dp)) { Text("Cancel install", color = Color(0xFFFFB4AB)) }
        } else if (installed) {
            Text("Ubuntu is installed and ready.", color = Color(0xFFA9D7AE), fontSize = 14.sp, fontWeight = FontWeight.Medium)
        } else {
            val error = workInfo?.takeIf { it.state == WorkInfo.State.FAILED }?.outputData?.getString(UbuntuInstallWorker.KEY_ERROR)
            if (error != null) {
                Text(error, color = Color(0xFFFF9B8F), fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(bottom = 9.dp))
            }
            Button(
                onClick = onInstall,
                enabled = manager.isSupported,
                modifier = Modifier.fillMaxWidth().height(49.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Purple),
            ) { Text(if (error != null) "Retry Ubuntu install" else "Install Ubuntu", color = Color.White, fontWeight = FontWeight.SemiBold) }
        }

        if (installed) {
            Spacer(Modifier.height(13.dp))
            Button(
                onClick = onSmokeTest,
                enabled = !smokeRunning,
                modifier = Modifier.fillMaxWidth().height(47.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Panel),
            ) { Text(if (smokeRunning) "Running local test…" else "Run harmless shell test", color = Main) }
            if (smokeRunning) {
                Spacer(Modifier.height(9.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            smokeResult?.let { result ->
                InfoCard(Modifier.padding(top = 10.dp)) {
                    Text(result, color = Color(0xFFA9D7AE), fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
            smokeError?.let { error ->
                InfoCard(Modifier.padding(top = 10.dp)) {
                    Text(error, color = Color(0xFFFF9B8F), fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = { confirmReset = true }, enabled = !smokeRunning, modifier = Modifier.fillMaxWidth()) {
                Text("Reset Ubuntu", color = Color(0xFFFFB4AB))
            }
        }

        Spacer(Modifier.height(16.dp))
        InfoCard {
            Text("Workspace and command access", color = Main, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text("This milestone exposes only a fixed smoke test. Ubuntu cannot browse, read or edit your selected project, and arbitrary commands are not enabled.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(10.dp))
        InfoCard {
            Text("PRoot limitation", color = Main, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text("PRoot is a Linux userland, not a VM or security boundary. It does not grant Android root; processes remain subject to ProTask's Android app permissions. Reset removes only Ubuntu system files, not the user-selected workspace.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text("PRoot and Talloc open-source license texts and corresponding source are included with each release that bundles PRoot.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset Ubuntu?", color = Main) },
            text = { Text("This deletes Ubuntu and its installed packages from ProTask storage. Project folders are kept separately and will not be deleted.", color = Muted) },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; onReset() }) { Text("Reset Ubuntu", color = Color(0xFFFFB4AB)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Cancel", color = Muted) }
            },
            containerColor = Color(0xFF171719),
        )
    }
}

@Composable
private fun InfoCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Panel).padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = { content() },
    )
}

internal fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024 * 1024 -> "%.1f GB".format(bytes / (1024.0 * 1024 * 1024))
    bytes >= 1024L * 1024 -> "%.0f MB".format(bytes / (1024.0 * 1024))
    else -> "$bytes bytes"
}
