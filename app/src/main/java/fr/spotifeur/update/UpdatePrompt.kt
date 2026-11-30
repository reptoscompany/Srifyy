package fr.spotifeur.update

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.spotifeur.BuildConfig
import fr.spotifeur.R
import fr.spotifeur.ui.glass.GlassButton
import fr.spotifeur.ui.glass.GlassDialog
import fr.spotifeur.ui.glass.GlassOutlinedButton
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.GlassTonalButton
import fr.spotifeur.ui.glass.GlassTypography
import fr.spotifeur.ui.theme.GoogleSansRounded
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UpdatePrompt() {
    val context = LocalContext.current
    val updater = remember { AppUpdater.get(context) }
    val state by updater.state.collectAsStateWithLifecycle()
    var userRequestedInstall by remember { mutableStateOf(false) }

    val installer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_CANCELED) {
            updater.installerCancelled()
        }
    }

    fun launchInstaller(current: UpdateState.Ready) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", current.file)
            @Suppress("DEPRECATION")
            val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
                .putExtra(Intent.EXTRA_RETURN_RESULT, true)
            intent.clipData = ClipData.newRawUri("SRIFYY update", uri)
            installer.launch(intent)
        } catch (_: Exception) {
            updater.installerFailed()
        }
    }

    val installPermission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (context.packageManager.canRequestPackageInstalls()) {
            (updater.state.value as? UpdateState.Ready)?.let(::launchInstaller)
        }
    }

    LaunchedEffect(state, userRequestedInstall) {
        val current = state
        if (current is UpdateState.Ready && userRequestedInstall && !current.installCancelled) {
            userRequestedInstall = false
            try {
                if (!context.packageManager.canRequestPackageInstalls()) {
                    installPermission.launch(
                        Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${context.packageName}"),
                        ),
                    )
                } else {
                    launchInstaller(current)
                }
            } catch (_: Exception) {
                updater.installerFailed()
            }
        } else if (current is UpdateState.Failed || current == UpdateState.Idle) {
            userRequestedInstall = false
        }
    }

    if (state == UpdateState.Idle) return

    val release = when (val current = state) {
        is UpdateState.Available -> current.release
        is UpdateState.Downloading -> current.release
        is UpdateState.Ready -> current.release
        is UpdateState.Failed -> current.release
        is UpdateState.Notes -> current.release
        else -> null
    }
    val isMandatory = release?.mandatory == true && state !is UpdateState.Notes
    val canInstallPackages = if (state is UpdateState.Ready) context.packageManager.canRequestPackageInstalls() else true

    fun openRelease() {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release?.page ?: GitHubRelease.LATEST_PAGE)))
        } catch (_: android.content.ActivityNotFoundException) {
        }
    }

    val title = when (state) {
        UpdateState.Checking -> R.string.update_checking
        UpdateState.Current -> R.string.update_current_title
        is UpdateState.Downloading -> R.string.update_downloading
        is UpdateState.Ready -> R.string.update_ready
        is UpdateState.Failed -> R.string.update_failed_title
        is UpdateState.Notes -> R.string.update_notes_title
        else -> R.string.update_available
    }
    val buttonPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)

    GlassDialog(
        onDismissRequest = { if (!isMandatory) updater.dismiss() },
        title = stringResource(title),
        icon = {
            GlassSurface(
                shape = CircleShape,
                tier = GlassTier.Accent,
                borderBrush = GlassTokens.VioletBorderBrush,
                modifier = Modifier.size(40.dp),
            ) {
                Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(R.drawable.srifyy_launcher_symbol),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !isMandatory,
            dismissOnClickOutside = !isMandatory,
        ),
        confirmButton = {
            when (val current = state) {
                is UpdateState.Available -> GlassButton(
                    onClick = {
                        if (current.release.apk != null) {
                            userRequestedInstall = true
                            updater.download(current.release)
                        } else {
                            openRelease()
                        }
                    },
                    contentPadding = buttonPadding,
                ) {
                    Text(stringResource(if (current.release.apk != null) R.string.update_action else R.string.update_release_page))
                }
                is UpdateState.Ready -> GlassButton(
                    onClick = {
                        try {
                            if (!canInstallPackages) {
                                installPermission.launch(
                                    Intent(
                                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        Uri.parse("package:${context.packageName}"),
                                    ),
                                )
                            } else {
                                launchInstaller(current)
                            }
                        } catch (_: Exception) {
                            updater.installerFailed()
                        }
                    },
                    contentPadding = buttonPadding,
                ) {
                    Text(stringResource(if (canInstallPackages) R.string.update_install else R.string.update_allow_install))
                }
                is UpdateState.Failed -> GlassTonalButton(
                    onClick = {
                        val releaseToRetry = current.release
                        if (releaseToRetry != null) {
                            userRequestedInstall = true
                            updater.download(releaseToRetry)
                        } else {
                            updater.check(manual = true)
                        }
                    },
                    contentPadding = buttonPadding,
                ) {
                    Text(stringResource(R.string.update_retry))
                }
                UpdateState.Current, is UpdateState.Notes -> GlassTonalButton(
                    onClick = updater::dismiss,
                    contentPadding = buttonPadding,
                ) {
                    Text(stringResource(R.string.update_close))
                }
                else -> Unit
            }
        },
        dismissButton = {
            if (state is UpdateState.Failed) {
                GlassOutlinedButton(onClick = ::openRelease, contentPadding = buttonPadding) {
                    Text(stringResource(R.string.update_release_page))
                }
            } else if (!isMandatory && state !is UpdateState.Current && state !is UpdateState.Notes) {
                GlassOutlinedButton(onClick = updater::dismiss, contentPadding = buttonPadding) {
                    Text(stringResource(if (state is UpdateState.Downloading || state == UpdateState.Checking) R.string.update_cancel else R.string.update_later))
                }
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (release != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GlassSurface(
                        shape = GlassShapes.pill,
                        tier = GlassTier.Accent,
                    ) {
                        Text(
                            text = "SRIFYY ${release.tag}",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            style = GlassTypography.chipLabel.copy(
                                color = GlassTokens.VioletHighlight,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                    val sizeBytes = release.apk?.bytes ?: -1L
                    if (sizeBytes > 0L) {
                        GlassSurface(
                            shape = GlassShapes.pill,
                            tier = GlassTier.Subtle,
                        ) {
                            Text(
                                text = stringResource(R.string.update_size_mb, megabytes(sizeBytes)),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                style = GlassTypography.chipLabel.copy(color = GlassTokens.TextSecondary),
                            )
                        }
                    }
                    if (isMandatory) {
                        GlassSurface(
                            shape = GlassShapes.pill,
                            tier = GlassTier.Subtle,
                            borderBrush = GlassTokens.VioletBorderBrush,
                        ) {
                            Text(
                                text = stringResource(R.string.update_mandatory_badge),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                style = GlassTypography.chipLabel.copy(
                                    color = GlassTokens.VioletHighlight,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    }
                }
            }
            when (val current = state) {
                is UpdateState.Available, is UpdateState.Notes -> {
                    if (state is UpdateState.Available) {
                        Text(
                            text = stringResource(R.string.update_version_summary, BuildConfig.VERSION_NAME, release?.tag.orEmpty()),
                            style = GlassTypography.body,
                            color = GlassTokens.TextSecondary,
                        )
                        if (isMandatory) {
                            Text(
                                text = stringResource(R.string.update_mandatory_note),
                                style = GlassTypography.body,
                                color = GlassTokens.VioletHighlight,
                            )
                        }
                    }
                    if (release?.notes?.isNotBlank() == true) {
                        GlassSurface(
                            shape = GlassShapes.sm,
                            tier = GlassTier.Subtle,
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ReleaseNotes(release.notes)
                            }
                        }
                    }
                    if (state is UpdateState.Available && release?.apk == null) {
                        Text(
                            text = stringResource(R.string.update_no_apk),
                            style = GlassTypography.body,
                            color = GlassTokens.TextSecondary,
                        )
                    }
                }
                is UpdateState.Downloading -> {
                    if (current.total > 0) {
                        val fraction = (current.done.toFloat() / current.total).coerceIn(0f, 1f)
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            shape = GlassShapes.pill,
                            tier = GlassTier.Subtle,
                            borderWidth = 0.75.dp,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .fillMaxHeight()
                                    .clip(GlassShapes.pill)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(GlassTokens.VioletGlow, GlassTokens.VioletAccent, GlassTokens.VioletHighlight)
                                        )
                                    )
                            )
                        }
                        Text(
                            text = stringResource(R.string.update_progress, megabytes(current.done), megabytes(current.total), (current.done * 100 / current.total).toInt()),
                            style = GlassTypography.body,
                            color = GlassTokens.TextSecondary,
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().clip(GlassShapes.pill),
                            color = GlassTokens.VioletAccent,
                            trackColor = Color.White.copy(alpha = 0.12f),
                        )
                        Text(
                            text = stringResource(R.string.update_downloaded, megabytes(current.done)),
                            style = GlassTypography.body,
                            color = GlassTokens.TextSecondary,
                        )
                    }
                }
                is UpdateState.Ready -> {
                    Text(
                        text = stringResource(
                            when {
                                !canInstallPackages -> R.string.update_permission_required
                                current.installCancelled -> R.string.update_install_cancelled
                                else -> R.string.update_install_description
                            },
                        ),
                        style = GlassTypography.body,
                        color = if (!canInstallPackages || current.installCancelled) GlassTokens.TextPrimary else GlassTokens.TextSecondary,
                    )
                }
                is UpdateState.Failed -> {
                    val failureMessageRes = when (current.reason) {
                        FailureReason.OFFLINE -> R.string.update_offline_failed
                        FailureReason.RATE_LIMITED -> R.string.update_rate_limited
                        FailureReason.CHECKSUM_MISMATCH -> R.string.update_checksum_failed
                        FailureReason.VERIFICATION_FAILED -> R.string.update_verification_failed
                        else -> if (current.release == null) R.string.update_check_failed else R.string.update_download_failed
                    }
                    Text(
                        text = stringResource(failureMessageRes),
                        style = GlassTypography.body,
                        color = GlassTokens.TextError,
                    )
                }
                UpdateState.Current -> Text(
                    text = stringResource(R.string.update_current_description, BuildConfig.VERSION_NAME),
                    style = GlassTypography.body,
                    color = GlassTokens.TextSecondary,
                )
                UpdateState.Checking -> LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clip(GlassShapes.pill),
                    color = GlassTokens.VioletAccent,
                    trackColor = Color.White.copy(alpha = 0.12f),
                )
                else -> Unit
            }
        }
    }
}

@Composable
private fun ReleaseNotes(markdown: String) {
    markdown.lineSequence().take(160).map(String::trim).filter { it.isNotBlank() && it != "---" }.forEach { raw ->
        val heading = raw.startsWith('#')
        val text = raw.trimStart('#').trim().replace("**", "").replace("`", "")
            .replace(Regex("\\[([^]]+)]\\([^)]+\\)"), "$1")
            .replace(Regex("^[-*] "), "• ")
        Text(
            text = text,
            fontFamily = GoogleSansRounded,
            fontSize = if (heading) 14.sp else 13.sp,
            fontWeight = if (heading) FontWeight.SemiBold else FontWeight.Normal,
            lineHeight = if (heading) 19.sp else 18.sp,
            color = if (heading) GlassTokens.TextPrimary else GlassTokens.TextSecondary,
        )
    }
}

private fun megabytes(bytes: Long) = String.format(Locale.getDefault(), "%.1f", bytes / (1024.0 * 1024.0))
