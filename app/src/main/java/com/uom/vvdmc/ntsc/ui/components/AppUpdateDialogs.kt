package com.uom.vvdmc.ntsc.ui.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.uom.vvdmc.ntsc.data.model.AppUpdateConfig
import com.uom.vvdmc.ntsc.data.model.AppUpdateTarget
import com.uom.vvdmc.ntsc.data.model.LogCategory
import com.uom.vvdmc.ntsc.util.ActivityLogger
import com.uom.vvdmc.ntsc.util.AppHaptics
import com.uom.vvdmc.ntsc.util.AppUpdateManager
import com.uom.vvdmc.ntsc.util.FirebaseSyncManager
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ClientAppUpdateDialog(
    updateConfig: AppUpdateConfig,
    currentVersionCode: Long,
    currentVersionName: String,
    isAdminUser: Boolean = false,
    onSuppressNextLock: () -> Unit,
    onDismissOptional: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var isDownloading by remember(updateConfig.versionCode) { mutableStateOf(false) }
    var downloadedBytes by remember(updateConfig.versionCode) { mutableLongStateOf(0L) }
    var totalBytes by remember(updateConfig.versionCode) { mutableLongStateOf(-1L) }
    var downloadedApkFile by remember(updateConfig.versionCode) { mutableStateOf<File?>(null) }
    var waitingUnknownSourcesPermission by remember(updateConfig.versionCode) { mutableStateOf(false) }
    var errorMessage by remember(updateConfig.versionCode) { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner, downloadedApkFile, waitingUnknownSourcesPermission) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && waitingUnknownSourcesPermission) {
                waitingUnknownSourcesPermission = false
                val file = downloadedApkFile
                if (file != null && file.exists() && AppUpdateManager.canInstallUnknownApps(context)) {
                    onSuppressNextLock()
                    val launched = AppUpdateManager.launchApkInstaller(context, file)
                    if (!launched) {
                        errorMessage = "Could not open Android installer for ${file.name}."
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun startDownloadAndInstall() {
        val cached = downloadedApkFile
        if (cached != null && cached.exists() && cached.length() > 0L && errorMessage == null) {
            if (AppUpdateManager.canInstallUnknownApps(context)) {
                onSuppressNextLock()
                if (!AppUpdateManager.launchApkInstaller(context, cached)) {
                    errorMessage = "Failed to launch Android package installer."
                }
            } else {
                waitingUnknownSourcesPermission = true
                onSuppressNextLock()
                AppUpdateManager.openUnknownAppSourcesSettings(context)
            }
            return
        }

        isDownloading = true
        downloadedBytes = 0L
        totalBytes = -1L
        errorMessage = null

        scope.launch {
            val result = AppUpdateManager.downloadApk(
                context = context,
                downloadUrl = updateConfig.downloadUrl,
                versionCode = updateConfig.versionCode,
                expectedSha256 = updateConfig.sha256,
                onProgress = { dBytes, tBytes ->
                    downloadedBytes = dBytes
                    totalBytes = tBytes
                }
            )
            isDownloading = false
            result.onSuccess { file ->
                downloadedApkFile = file
                if (AppUpdateManager.canInstallUnknownApps(context)) {
                    onSuppressNextLock()
                    val launched = AppUpdateManager.launchApkInstaller(context, file)
                    if (!launched) {
                        errorMessage = "Downloaded APK, but failed to start Android installer."
                    }
                } else {
                    waitingUnknownSourcesPermission = true
                    Toast.makeText(
                        context,
                        "Enable 'Allow from this source' for this app, then press Back to install.",
                        Toast.LENGTH_LONG
                    ).show()
                    onSuppressNextLock()
                    AppUpdateManager.openUnknownAppSourcesSettings(context)
                }
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "Download failed. Please try again."
            }
        }
    }

    val canDismiss = (!updateConfig.isMandatory || isAdminUser) && !isDownloading

    AlertDialog(
        onDismissRequest = {
            if (canDismiss) {
                onDismissOptional()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = canDismiss,
            dismissOnClickOutside = canDismiss
        ),
        icon = {
            Icon(
                imageVector = Icons.Default.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (updateConfig.versionName.isNotBlank()) {
                        "Update Available — v${updateConfig.versionName}"
                    } else {
                        "App Update Available"
                    },
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Installed: v$currentVersionName ($currentVersionCode)  →  New: v${updateConfig.versionName.ifBlank { updateConfig.versionCode.toString() }} (${updateConfig.versionCode})",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (updateConfig.isMandatory) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Mandatory update required by Admin to continue.",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                if (updateConfig.releaseNotes.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "What's New",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = updateConfig.releaseNotes,
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (updateConfig.sha256.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Security,
                            contentDescription = null,
                            tint = Color(0xFF2E7D32),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SHA-256 verification enabled",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isDownloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (totalBytes > 0L) {
                            val progress = (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Downloading… ${AppUpdateManager.formatBytes(downloadedBytes)} / ${AppUpdateManager.formatBytes(totalBytes)} (${(progress * 100).toInt()}%)",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                text = "Downloading… ${AppUpdateManager.formatBytes(downloadedBytes)}",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (downloadedApkFile != null && !isDownloading && errorMessage == null) {
                    Surface(
                        color = Color(0xFFE8F5E9),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF2E7D32),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (!AppUpdateManager.canInstallUnknownApps(context)) {
                                    "APK downloaded! Enable 'Allow from this source' in Android Settings, then tap Install APK."
                                } else {
                                    "APK ready (${AppUpdateManager.formatBytes(downloadedApkFile?.length() ?: 0L)}). Tap Install APK."
                                },
                                fontSize = 11.5.sp,
                                color = Color(0xFF1B5E20)
                            )
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            OutlinedButton(
                                onClick = {
                                    onSuppressNextLock()
                                    AppUpdateManager.openInExternalBrowser(context, updateConfig.downloadUrl)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open Download Link in Browser", fontSize = 11.5.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isDownloading,
                onClick = {
                    AppHaptics.performHaptic(context)
                    startDownloadAndInstall()
                }
            ) {
                Icon(
                    imageVector = if (downloadedApkFile != null && errorMessage == null) {
                        Icons.Default.InstallMobile
                    } else {
                        Icons.Default.CloudDownload
                    },
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        isDownloading -> "Downloading..."
                        downloadedApkFile != null && errorMessage == null -> "Install APK"
                        errorMessage != null -> "Retry Download"
                        else -> "Update Now"
                    }
                )
            }
        },
        dismissButton = {
            if (canDismiss) {
                TextButton(
                    onClick = {
                        AppHaptics.performHaptic(context)
                        onDismissOptional()
                    }
                ) {
                    Text(if (updateConfig.isMandatory && isAdminUser) "Skip (Admin)" else "Later")
                }
            }
        }
    )
}

private enum class PushTargetOption(val label: String) {
    BOTH("Both Apps"),
    EMPLOYEE("Employee"),
    ADMIN("Admin")
}

@Composable
fun AdminPushAppUpdateDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentCode = remember { AppUpdateManager.getCurrentVersionCode(context) }
    val currentName = remember { AppUpdateManager.getCurrentVersionName(context) }
    val activeEmpUpdate = FirebaseSyncManager.latestEmployeeAppUpdate
    val activeAdminUpdate = FirebaseSyncManager.latestAdminAppUpdate

    var selectedTargetOption by remember { mutableStateOf(PushTargetOption.BOTH) }

    val seedConfig = activeAdminUpdate ?: activeEmpUpdate
    var versionCodeText by remember {
        mutableStateOf(seedConfig?.versionCode?.takeIf { it > 0L }?.toString() ?: "")
    }
    var versionNameText by remember {
        mutableStateOf(seedConfig?.versionName?.ifBlank { "" } ?: "")
    }
    var empUrlText by remember {
        mutableStateOf(activeEmpUpdate?.downloadUrl ?: "")
    }
    var empSha256Text by remember {
        mutableStateOf(activeEmpUpdate?.sha256 ?: "")
    }
    var adminUrlText by remember {
        mutableStateOf(activeAdminUpdate?.downloadUrl ?: "")
    }
    var adminSha256Text by remember {
        mutableStateOf(activeAdminUpdate?.sha256 ?: "")
    }
    var releaseNotesText by remember {
        mutableStateOf(seedConfig?.releaseNotes ?: "")
    }
    var isMandatory by remember {
        mutableStateOf(seedConfig?.isMandatory ?: false)
    }

    var showAdvanced by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }
    var isFetching by remember { mutableStateOf(false) }
    var isPublishing by remember { mutableStateOf(false) }
    var fetchedLabel by remember { mutableStateOf<String?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val isBusy = isFetching || isPublishing

    fun handleFetchLatest() {
        AppHaptics.performHaptic(context)
        validationError = null
        isFetching = true
        scope.launch {
            val result = AppUpdateManager.fetchLatestGitHubDualRelease()
            isFetching = false
            result.onSuccess { dual ->
                versionCodeText = if (dual.versionCode > 0L) dual.versionCode.toString() else ""
                versionNameText = dual.versionName
                releaseNotesText = dual.releaseNotes

                dual.employeeRelease?.let { emp ->
                    empUrlText = emp.downloadUrl
                    empSha256Text = emp.sha256
                }
                dual.adminRelease?.let { adm ->
                    adminUrlText = adm.downloadUrl
                    adminSha256Text = adm.sha256
                }

                val parts = mutableListOf<String>()
                dual.employeeRelease?.let { emp ->
                    val size = if (emp.assetSizeBytes > 0L) " (${AppUpdateManager.formatBytes(emp.assetSizeBytes)})" else ""
                    parts.add("Employee APK$size")
                }
                dual.adminRelease?.let { adm ->
                    val size = if (adm.assetSizeBytes > 0L) " (${AppUpdateManager.formatBytes(adm.assetSizeBytes)})" else ""
                    parts.add("Admin APK$size")
                }
                if (dual.employeeRelease != null && dual.adminRelease == null && selectedTargetOption == PushTargetOption.BOTH) {
                    selectedTargetOption = PushTargetOption.EMPLOYEE
                } else if (dual.adminRelease != null && dual.employeeRelease == null && selectedTargetOption == PushTargetOption.BOTH) {
                    selectedTargetOption = PushTargetOption.ADMIN
                }

                fetchedLabel = "Fetched ${dual.tagName.ifBlank { "v${dual.versionName}" }} (build ${dual.versionCode}) • ${parts.joinToString(" + ")}"
                Toast.makeText(
                    context,
                    "Fetched v${dual.versionName} (build ${dual.versionCode}) from GitHub",
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure { err ->
                validationError = err.localizedMessage ?: "Failed to fetch latest release from GitHub."
            }
        }
    }

    fun handlePushUpdate() {
        AppHaptics.performHaptic(context)
        val parsedCode = versionCodeText.trim().toLongOrNull()
        val cleanName = versionNameText.trim()

        val includeEmp = selectedTargetOption != PushTargetOption.ADMIN
        val includeAdmin = selectedTargetOption != PushTargetOption.EMPLOYEE

        val empUrlErr = if (includeEmp) {
            if (empUrlText.isBlank()) {
                "Employee APK URL is missing. Tap 'Fetch Update' or open 'Advanced / More'."
            } else {
                AppUpdateConfig.validateApkUrl(empUrlText)
            }
        } else null

        val adminUrlErr = if (includeAdmin) {
            if (adminUrlText.isBlank()) {
                "Admin APK URL is missing. Tap 'Fetch Update' or open 'Advanced / More'."
            } else {
                AppUpdateConfig.validateApkUrl(adminUrlText)
            }
        } else null

        when {
            parsedCode == null || parsedCode <= 0L -> {
                validationError = "Enter a valid positive integer Version Code (e.g. ${currentCode + 1})."
                showAdvanced = true
            }
            cleanName.isEmpty() -> {
                validationError = "Enter a Version Name (e.g. 1.4.0)."
                showAdvanced = true
            }
            empUrlErr != null -> {
                validationError = empUrlErr
            }
            adminUrlErr != null -> {
                validationError = adminUrlErr
            }
            includeEmp && !AppUpdateConfig.isValidSha256OrBlank(empSha256Text) -> {
                validationError = "Employee SHA-256 must be blank or a valid 64-character hex string."
                showAdvanced = true
            }
            includeAdmin && !AppUpdateConfig.isValidSha256OrBlank(adminSha256Text) -> {
                validationError = "Admin SHA-256 must be blank or a valid 64-character hex string."
                showAdvanced = true
            }
            else -> {
                validationError = null
                isPublishing = true

                val targetsToPublish = buildList {
                    if (includeEmp) {
                        add(
                            AppUpdateTarget.EMPLOYEE to AppUpdateConfig(
                                versionCode = parsedCode,
                                versionName = cleanName,
                                downloadUrl = empUrlText.trim(),
                                releaseNotes = releaseNotesText.trim(),
                                sha256 = AppUpdateConfig.normalizeSha256(empSha256Text),
                                isMandatory = isMandatory,
                                publishedBy = "Admin"
                            )
                        )
                    }
                    if (includeAdmin) {
                        add(
                            AppUpdateTarget.ADMIN to AppUpdateConfig(
                                versionCode = parsedCode,
                                versionName = cleanName,
                                downloadUrl = adminUrlText.trim(),
                                releaseNotes = releaseNotesText.trim(),
                                sha256 = AppUpdateConfig.normalizeSha256(adminSha256Text),
                                isMandatory = isMandatory,
                                publishedBy = "Admin"
                            )
                        )
                    }
                }

                fun publishNext(index: Int) {
                    if (index >= targetsToPublish.size) {
                        isPublishing = false
                        val targetLabel = selectedTargetOption.label
                        ActivityLogger.log(
                            context = context,
                            category = LogCategory.SETTINGS_EXPORT,
                            action = "App Update Published ($targetLabel)",
                            details = "Published v$cleanName (build $parsedCode) for $targetLabel | Mandatory: $isMandatory"
                        )
                        Toast.makeText(
                            context,
                            "Update v$cleanName pushed for $targetLabel!",
                            Toast.LENGTH_LONG
                        ).show()
                        onDismiss()
                        return
                    }
                    val (target, cfg) = targetsToPublish[index]
                    FirebaseSyncManager.publishAppUpdate(cfg, target) { success, err ->
                        if (success) {
                            publishNext(index + 1)
                        } else {
                            isPublishing = false
                            validationError = err ?: "Failed to publish update for ${target.label}."
                        }
                    }
                }

                publishNext(0)
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 760.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Push App Update", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(
                                text = "This device (Admin): v$currentName (build $currentCode)",
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TextButton(enabled = !isBusy, onClick = onDismiss) {
                        Text("Close")
                    }
                }

                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Target App Selector
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Target App",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PushTargetOption.entries.forEach { option ->
                                FilterChip(
                                    selected = selectedTargetOption == option,
                                    enabled = !isBusy,
                                    onClick = {
                                        AppHaptics.performHaptic(context)
                                        selectedTargetOption = option
                                        validationError = null
                                    },
                                    label = {
                                        Text(
                                            text = option.label,
                                            fontSize = 12.sp,
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Active cloud update banners
                    if (activeEmpUpdate != null || activeAdminUpdate != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Live Cloud Updates",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                listOfNotNull(
                                    activeEmpUpdate?.let { AppUpdateTarget.EMPLOYEE to it },
                                    activeAdminUpdate?.let { AppUpdateTarget.ADMIN to it }
                                ).forEach { (target, cfg) ->
                                    val dateStr = if (cfg.publishedAtMillis > 0L) {
                                        SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH)
                                            .format(Date(cfg.publishedAtMillis))
                                    } else "Active"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${target.label}: v${cfg.versionName.ifBlank { cfg.versionCode.toString() }} (${cfg.versionCode})",
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Text(
                                                text = "$dateStr • ${if (cfg.isMandatory) "Mandatory" else "Optional"}",
                                                fontSize = 10.5.sp,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                            )
                                        }
                                        TextButton(
                                            enabled = !isBusy,
                                            onClick = {
                                                AppHaptics.performHaptic(context)
                                                isPublishing = true
                                                FirebaseSyncManager.clearAppUpdate(target) { success, err ->
                                                    isPublishing = false
                                                    if (success) {
                                                        ActivityLogger.log(
                                                            context = context,
                                                            category = LogCategory.SETTINGS_EXPORT,
                                                            action = "Cloud App Update Cleared (${target.label})",
                                                            details = "Cleared live v${cfg.versionName} (${cfg.versionCode}) for ${target.label}"
                                                        )
                                                        Toast.makeText(context, "${target.label} live update cleared.", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        Toast.makeText(context, err ?: "Failed to clear update", Toast.LENGTH_LONG).show()
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.textButtonColors(
                                                contentColor = MaterialTheme.colorScheme.error
                                            )
                                        ) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Clear", fontSize = 11.5.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Compact status feedback for fetched release
                    if (!fetchedLabel.isNullOrBlank()) {
                        Surface(
                            color = Color(0xFFE8F5E9),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFF81C784)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF2E7D32),
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = fetchedLabel.orEmpty(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF1B5E20)
                                )
                            }
                        }
                    }

                    // Two primary action buttons: Fetch Update + Push Update
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            enabled = !isBusy,
                            onClick = { handleFetchLatest() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isFetching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Fetching...", maxLines = 1)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.CloudSync,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Fetch Update", maxLines = 1)
                            }
                        }

                        Button(
                            enabled = !isBusy,
                            onClick = { handlePushUpdate() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isPublishing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pushing...", maxLines = 1)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.SystemUpdate,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Push Update", maxLines = 1)
                            }
                        }
                    }

                    if (!validationError.isNullOrBlank()) {
                        Text(
                            text = validationError.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // Small "Advanced / More" toggle line
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isBusy) {
                                AppHaptics.performHaptic(context)
                                showAdvanced = !showAdvanced
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (showAdvanced) "Hide Advanced / More" else "Advanced / More",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = if (showAdvanced) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    // Hidden manual fields
                    AnimatedVisibility(visible = showAdvanced) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            HorizontalDivider()

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showGuide = !showGuide }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.Info,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "GitHub Releases (${AppUpdateManager.GITHUB_OWNER}/${AppUpdateManager.GITHUB_REPO})",
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp
                                            )
                                        }
                                        Icon(
                                            imageVector = if (showGuide) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = null
                                        )
                                    }
                                    AnimatedVisibility(visible = showGuide) {
                                        Text(
                                            text = "1. Commit & tag a new version (e.g. v1.4.0) and push to GitHub.\n" +
                                                "2. GitHub Actions builds & signs ntsc-employee-release.apk and ntsc-admin-release.apk automatically.\n" +
                                                "3. Tap 'Fetch Update' above to auto-fill Version, APK URLs & SHA-256 hashes, then tap 'Push Update'.",
                                            fontSize = 11.5.sp,
                                            lineHeight = 16.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = 8.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = versionCodeText,
                                    onValueChange = {
                                        if (it.all { ch -> ch.isDigit() }) {
                                            versionCodeText = it
                                            validationError = null
                                        }
                                    },
                                    label = { Text("Version Code *") },
                                    placeholder = { Text((currentCode + 1).toString()) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = versionNameText,
                                    onValueChange = {
                                        versionNameText = it
                                        validationError = null
                                    },
                                    label = { Text("Version Name *") },
                                    placeholder = { Text("1.4.0") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (selectedTargetOption != PushTargetOption.ADMIN) {
                                OutlinedTextField(
                                    value = empUrlText,
                                    onValueChange = {
                                        empUrlText = it
                                        validationError = null
                                    },
                                    label = { Text("Employee APK URL (HTTPS) *") },
                                    placeholder = { Text("https://github.com/slayer-rockzzz/VVDMC_NTSC/releases/download/v1.4.0/ntsc-employee-release.apk") },
                                    singleLine = false,
                                    maxLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = empSha256Text,
                                    onValueChange = {
                                        empSha256Text = it
                                        validationError = null
                                    },
                                    label = { Text("Employee SHA-256 (Optional)") },
                                    placeholder = { Text("64-character hex hash") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            if (selectedTargetOption != PushTargetOption.EMPLOYEE) {
                                OutlinedTextField(
                                    value = adminUrlText,
                                    onValueChange = {
                                        adminUrlText = it
                                        validationError = null
                                    },
                                    label = { Text("Admin APK URL (HTTPS) *") },
                                    placeholder = { Text("https://github.com/slayer-rockzzz/VVDMC_NTSC/releases/download/v1.4.0/ntsc-admin-release.apk") },
                                    singleLine = false,
                                    maxLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = adminSha256Text,
                                    onValueChange = {
                                        adminSha256Text = it
                                        validationError = null
                                    },
                                    label = { Text("Admin SHA-256 (Optional)") },
                                    placeholder = { Text("64-character hex hash") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            OutlinedTextField(
                                value = releaseNotesText,
                                onValueChange = { releaseNotesText = it },
                                label = { Text("Release Notes (Shown to users)") },
                                placeholder = { Text("• Bug fixes and improvements") },
                                singleLine = false,
                                minLines = 2,
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Mandatory Update",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = "Hide 'Later' button until user updates",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = isMandatory,
                                        onCheckedChange = { isMandatory = it }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
