package fr.spotifeur.presentation.screens

import android.accounts.AccountManager
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import fr.spotifeur.BuildConfig
import fr.spotifeur.R
import fr.spotifeur.SpotifeurModel
import fr.spotifeur.data.auth.GoogleAccountStore
import fr.spotifeur.data.auth.GoogleSignInMode
import fr.spotifeur.data.auth.NativeGoogleAuth
import fr.spotifeur.data.auth.NativeGoogleAuthOutcome
import fr.spotifeur.data.auth.resolveGooglePickerMode
import fr.spotifeur.data.auth.shouldClearUnlinkedGoogleIdentityOnCancel
import fr.spotifeur.data.diagnostics.DiagnosticLog
import fr.spotifeur.data.youtube.YouTubeAuthRequired
import fr.spotifeur.data.youtube.YouTubeFailure
import fr.spotifeur.data.youtube.cookieValue
import fr.spotifeur.ui.glass.GlassBackdrop
import fr.spotifeur.ui.glass.GlassButton
import fr.spotifeur.ui.glass.GlassCircleIconButton
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassMotionSprings
import fr.spotifeur.ui.glass.GlassOutlinedButton
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassSpacing
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.GlassTonalButton
import fr.spotifeur.ui.glass.GlassTypography
import fr.spotifeur.ui.glass.LocalGlassMotion
import fr.spotifeur.ui.theme.SpotifeurStatusBarStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlin.coroutines.resume

/** Google's sign-in page, then music.youtube.com: the cookies it leaves open the account's playlists. */
private const val SIGN_IN_URL = "https://accounts.google.com/ServiceLogin?ltmpl=music&service=youtube&passive=true" +
    "&continue=https%3A%2F%2Fwww.youtube.com%2Fsignin%3Faction_handle_signin%3Dtrue%26next%3Dhttps%253A%252F%252Fmusic.youtube.com%252F"
private const val MUSIC_ORIGIN = "https://music.youtube.com"
private const val MUSIC_HOST = "music.youtube.com"
private const val GOOGLE_ACCOUNT_TYPE = "com.google"
private val YOUTUBE_HOMES = setOf("www.youtube.com", "m.youtube.com", "youtube.com")
private val ALLOWED_NAVIGATION_SCHEMES = setOf("http", "https", "about")
internal const val CONFIG_MAX_ATTEMPTS = 6
internal const val CONFIG_RETRY_DELAY_MS = 250L

/** The web client's configuration holds the anonymous identity and, for a brand account, its page id. */
private const val READ_CONFIG =
    "(function(){try{if(typeof ytcfg!=='undefined'&&ytcfg&&typeof ytcfg.get==='function'){" +
        "return {v:ytcfg.get('VISITOR_DATA')||'',d:ytcfg.get('DATASYNC_ID')||''}" +
        "}}catch(e){}return {v:'',d:''}})()"

internal data class YouTubePageConfig(
    val visitorData: String? = null,
    val dataSyncId: String? = null,
) {
    val hasCompleteConfig: Boolean get() = visitorData != null && dataSyncId != null
}

internal enum class LeaveAction {
    IGNORE,
    POP_BACK,
    CONTINUE_TO_MUSIC,
    FINISH,
}

internal data class GoogleAccountChoice(
    val email: String,
    val displayName: String? = null,
    val photoUrl: String? = null,
    val fromCredentialManager: Boolean = false,
)

internal enum class GooglePickerStrategy {
    CREDENTIAL_MANAGER,
    ANDROID_ACCOUNT_CHOOSER,
}

internal sealed interface CredentialFailureOutcome {
    data object Cancelled : CredentialFailureOutcome
    data class FallbackToSystemChooser(val reason: String) : CredentialFailureOutcome
    data class ShowError(val message: String) : CredentialFailureOutcome
}

internal sealed interface GoogleSignInStep {
    data object AccountPickerLanding : GoogleSignInStep
    data class WebSessionAuthorization(
        val selectedAccount: GoogleAccountChoice?,
        val sessionId: Int,
    ) : GoogleSignInStep
}

internal fun normalizeGoogleWebClientId(raw: String?): String? =
    raw?.trim()?.takeIf { it.isNotEmpty() && !it.startsWith("YOUR_") }

internal fun resolveGooglePickerStrategy(
    webClientId: String?,
    supportsCredentialManager: Boolean = true,
): GooglePickerStrategy =
    if (normalizeGoogleWebClientId(webClientId) != null && supportsCredentialManager) {
        GooglePickerStrategy.CREDENTIAL_MANAGER
    } else {
        GooglePickerStrategy.ANDROID_ACCOUNT_CHOOSER
    }

internal fun buildYouTubeSignInUrl(selectedEmail: String?): String {
    val trimmed = selectedEmail?.trim()?.takeIf(String::isNotEmpty) ?: return SIGN_IN_URL
    val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
    return "$SIGN_IN_URL&Email=$encoded&login_hint=$encoded"
}

internal fun classifyCredentialFailure(
    failure: Throwable,
    noAccountsMessage: String,
    genericErrorMessage: String,
): CredentialFailureOutcome = when (failure) {
    is GetCredentialCancellationException -> CredentialFailureOutcome.Cancelled
    is GetCredentialProviderConfigurationException,
    is GetCredentialUnsupportedException, ->
        CredentialFailureOutcome.FallbackToSystemChooser(failure.javaClass.simpleName)
    is NoCredentialException -> CredentialFailureOutcome.ShowError(noAccountsMessage)
    is GetCredentialException ->
        CredentialFailureOutcome.ShowError(failure.errorMessage?.toString()?.takeIf(String::isNotBlank) ?: genericErrorMessage)
    else -> CredentialFailureOutcome.ShowError(genericErrorMessage)
}

internal fun parseAccountChooserResult(
    resultCode: Int,
    accountName: String?,
    accountType: String?,
): GoogleAccountChoice? {
    if (resultCode != Activity.RESULT_OK) return null
    val email = accountName?.trim()?.takeIf(String::isNotEmpty) ?: return null
    if (!accountType.isNullOrBlank() && accountType != GOOGLE_ACCOUNT_TYPE) return null
    return GoogleAccountChoice(email = email, fromCredentialManager = false)
}

internal fun createGoogleAccountChooserIntent(): Intent =
    AccountManager.newChooseAccountIntent(
        null,
        null,
        arrayOf(GOOGLE_ACCOUNT_TYPE),
        null,
        null,
        null,
        null,
    )

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Flush WebView cookies first and return the YouTube Music header only when Google auth cookies exist. */
private fun signedInCookie(): String? {
    val cookieManager = CookieManager.getInstance()
    cookieManager.flush()
    return cookieManager.getCookie(MUSIC_ORIGIN)
        ?.takeIf(::hasSignedInAuthCookies)
}

internal fun hasSignedInAuthCookies(cookieHeader: String?): Boolean {
    if (cookieHeader.isNullOrBlank()) return false
    return cookieValue(cookieHeader, "SAPISID") != null ||
        cookieValue(cookieHeader, "__Secure-3PAPISID") != null
}

internal fun isAllowedNavigationScheme(scheme: String?): Boolean =
    scheme?.lowercase() in ALLOWED_NAVIGATION_SCHEMES

internal fun parseYouTubePageConfig(rawJsResult: String?): YouTubePageConfig {
    val trimmed = rawJsResult?.trim()
    if (trimmed.isNullOrEmpty() || trimmed == "null" || trimmed == "undefined") {
        return YouTubePageConfig()
    }
    val json = runCatching {
        val parsed = JSONTokener(trimmed).nextValue()
        when (parsed) {
            is JSONObject -> parsed
            is String -> JSONObject(parsed)
            else -> null
        }
    }.getOrNull() ?: return YouTubePageConfig()
    return YouTubePageConfig(
        visitorData = json.optString("v").takeIf { it.isNotBlank() },
        dataSyncId = json.optString("d").takeIf { it.isNotBlank() },
    )
}

/**
 * Extracts `VISITOR_DATA` and `DATASYNC_ID`, retrying briefly up to [maxAttempts] when either
 * field is not yet populated immediately after `onPageFinished`.
 */
internal suspend fun extractYouTubePageConfigWithRetry(
    evaluateConfig: suspend () -> String?,
    pause: suspend (Long) -> Unit = { delay(it) },
    maxAttempts: Int = CONFIG_MAX_ATTEMPTS,
    retryDelayMs: Long = CONFIG_RETRY_DELAY_MS,
): YouTubePageConfig {
    val attempts = maxAttempts.coerceAtLeast(1)
    var latest = YouTubePageConfig()
    repeat(attempts) { attempt ->
        latest = parseYouTubePageConfig(evaluateConfig())
        if (latest.hasCompleteConfig || attempt == attempts - 1) return latest
        pause(retryDelayMs)
    }
    return latest
}

internal fun resolveLeaveAction(
    checking: Boolean,
    hasAuthCookies: Boolean,
    currentHost: String,
    sentToMusic: Boolean,
): LeaveAction = when {
    checking -> LeaveAction.IGNORE
    !hasAuthCookies -> LeaveAction.POP_BACK
    currentHost == MUSIC_HOST -> LeaveAction.FINISH
    sentToMusic -> LeaveAction.POP_BACK
    else -> LeaveAction.CONTINUE_TO_MUSIC
}

internal fun sanitizeUrlForLog(rawUrl: String?): String {
    if (rawUrl.isNullOrBlank()) return "unknown"
    return runCatching {
        val parsed = java.net.URI(rawUrl)
        val scheme = parsed.scheme ?: "unknown"
        val host = parsed.host ?: ""
        val path = parsed.path?.take(64).orEmpty()
        if (host.isEmpty()) scheme else "$scheme://$host$path"
    }.getOrDefault("invalid")
}

internal fun formatYouTubeSignInError(failure: Throwable, fallback: String): String = when (failure) {
    is YouTubeAuthRequired -> failure.message?.takeIf(String::isNotBlank) ?: fallback
    is YouTubeFailure -> when (failure.status) {
        "401" -> "Google rejected the session credentials (HTTP 401). Sign in again."
        "403" -> "YouTube Music refused this Google session (HTTP 403). Check YouTube Music access or retry."
        "429" -> "Google temporarily rate-limited sign-in verification (HTTP 429). Wait a moment and retry."
        null -> failure.message?.takeIf(String::isNotBlank) ?: fallback
        else -> "YouTube Music verification failed (HTTP ${failure.status})."
    }
    is IOException -> "Network connection interrupted while verifying your Google account."
    else -> fallback
}

internal fun formatWebViewLoadError(errorCode: Int, description: CharSequence?, host: String?): String {
    val detail = description?.toString()?.takeIf(String::isNotBlank)
    val where = host?.takeIf(String::isNotBlank)?.let { " ($it)" }.orEmpty()
    return if (detail != null) {
        "Could not load Google sign-in$where: $detail [$errorCode]."
    } else {
        "Could not load Google sign-in$where (error $errorCode)."
    }
}

internal fun formatWebViewHttpError(statusCode: Int, host: String?): String {
    val where = host?.takeIf(String::isNotBlank)?.let { " from $it" }.orEmpty()
    return when (statusCode) {
        403 -> "Google blocked or refused the sign-in page (HTTP 403)$where."
        429 -> "Too many requests to Google sign-in (HTTP 429)$where. Wait and retry."
        in 500..599 -> "Google sign-in is temporarily unavailable (HTTP $statusCode)$where."
        else -> "Sign-in page returned HTTP $statusCode$where."
    }
}

private suspend fun WebView.evaluateConfigRaw(): String? = suspendCancellableCoroutine { cont ->
    evaluateJavascript(READ_CONFIG) { result ->
        if (cont.isActive) cont.resume(result)
    }
}

@Composable
fun GoogleSignInScreen(model: SpotifeurModel, navController: NavHostController) {
    val isSwitchingAccount = remember { model.youTubeAccount.value != null }
    GoogleSignInContent(
        model = model,
        isSwitchingAccount = isSwitchingAccount,
        autoLaunchPicker = true,
        onFinished = { navController.popBackStack() },
        onClose = { navController.popBackStack() },
    )
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GoogleSignInContent(
    model: SpotifeurModel,
    initialAccount: GoogleAccountChoice? = null,
    isSwitchingAccount: Boolean = false,
    startWithWebAuthorization: Boolean = false,
    autoLaunchPicker: Boolean = true,
    onFinished: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val activityContext = remember(context) { context.findActivity() ?: context }
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.google_signin_failed)
    val pickerNoAccounts = stringResource(R.string.google_picker_no_accounts)
    val pickerUnavailable = stringResource(R.string.google_picker_unavailable)
    val pickerFailed = stringResource(R.string.google_picker_failed)

    var step by remember(initialAccount, startWithWebAuthorization) {
        mutableStateOf<GoogleSignInStep>(
            if (initialAccount != null || startWithWebAuthorization) {
                GoogleSignInStep.WebSessionAuthorization(selectedAccount = initialAccount, sessionId = 1)
            } else {
                GoogleSignInStep.AccountPickerLanding
            }
        )
    }
    var nextSessionId by remember { mutableIntStateOf(if (step is GoogleSignInStep.WebSessionAuthorization) 2 else 1) }
    var pickingAccount by remember { mutableStateOf(false) }
    var autoLaunched by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var sentToMusic by remember { mutableStateOf(false) }
    val hadYouTubeSessionAtStart = remember { model.youTubeAccount.value != null }
    var pickedGoogleIdentityThisFlow by remember { mutableStateOf(false) }

    fun closeWithReconciliation() {
        if (pickedGoogleIdentityThisFlow && shouldClearUnlinkedGoogleIdentityOnCancel(
                hadExistingYouTubeSession = hadYouTubeSessionAtStart,
                isYouTubeCurrentlySignedIn = model.youTubeAccount.value != null,
            )
        ) {
            GoogleAccountStore.clear()
            scope.launch { NativeGoogleAuth.signOut(context) }
        }
        onClose()
    }

    fun openAuthorizationStep(account: GoogleAccountChoice?) {
        error = null
        sentToMusic = false
        webView = null
        step = GoogleSignInStep.WebSessionAuthorization(
            selectedAccount = account,
            sessionId = nextSessionId++,
        )
    }

    val systemAccountChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        pickingAccount = false
        val account = parseAccountChooserResult(
            resultCode = result.resultCode,
            accountName = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME),
            accountType = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_TYPE),
        )
        if (account != null) {
            DiagnosticLog.record("youtube-account", "native account chooser selected account=${account.email.substringAfter('@', "google")}")
            openAuthorizationStep(account)
        } else if (result.resultCode == Activity.RESULT_CANCELED) {
            if (step is GoogleSignInStep.AccountPickerLanding && autoLaunchPicker) {
                closeWithReconciliation()
            }
        } else {
            openAuthorizationStep(null)
        }
    }

    fun launchSystemGoogleAccountChooser() {
        val launchResult = runCatching {
            systemAccountChooserLauncher.launch(createGoogleAccountChooserIntent())
        }
        if (launchResult.isFailure) {
            pickingAccount = false
            val throwable = launchResult.exceptionOrNull()
            DiagnosticLog.record("youtube-account", "system account chooser failed=${throwable?.javaClass?.simpleName}")
            openAuthorizationStep(null)
        }
    }

    fun launchGoogleAccountPicker(
        mode: GoogleSignInMode = GoogleSignInMode.DEFAULT,
        closeOnCancel: Boolean = false,
    ) {
        if (pickingAccount || checking) return
        pickingAccount = true
        error = null
        val strategy = resolveGooglePickerStrategy(BuildConfig.GOOGLE_WEB_CLIENT_ID)
        if (strategy == GooglePickerStrategy.ANDROID_ACCOUNT_CHOOSER) {
            launchSystemGoogleAccountChooser()
            return
        }
        scope.launch {
            val outcome = NativeGoogleAuth.signIn(activityContext, mode)
            when (outcome) {
                is NativeGoogleAuthOutcome.Success -> {
                    pickingAccount = false
                    pickedGoogleIdentityThisFlow = true
                    DiagnosticLog.record("youtube-account", "credential manager selected account=${outcome.session.email.substringAfter('@', "google")}")
                    openAuthorizationStep(
                        GoogleAccountChoice(
                            email = outcome.session.email,
                            displayName = outcome.session.displayName,
                            photoUrl = outcome.session.photoUrl,
                            fromCredentialManager = true,
                        )
                    )
                }
                NativeGoogleAuthOutcome.Cancelled -> {
                    pickingAccount = false
                    if (closeOnCancel) closeWithReconciliation()
                }
                NativeGoogleAuthOutcome.Offline,
                is NativeGoogleAuthOutcome.TokenValidationFailed -> {
                    pickingAccount = false
                    error = NativeGoogleAuth.formatOutcomeMessage(context, outcome)
                }
                else -> {
                    // Fallback seamlessly to system account chooser / direct web auth when Credential Manager cannot supply an ID token.
                    launchSystemGoogleAccountChooser()
                }
            }
        }
    }

    fun finish(view: WebView, cookie: String) {
        if (checking) return
        checking = true
        error = null
        scope.launch {
            try {
                val config = extractYouTubePageConfigWithRetry(evaluateConfig = { view.evaluateConfigRaw() })
                if (config.visitorData == null) {
                    DiagnosticLog.record("youtube-account", "sign-in proceeding without VISITOR_DATA after bounded retry")
                }
                val latestCookie = signedInCookie() ?: cookie
                model.connectGoogle(latestCookie, config.visitorData, config.dataSyncId)
                onFinished()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                error = formatYouTubeSignInError(failure, failed)
                checking = false
                DiagnosticLog.record("youtube-account", "sign-in ${failure.javaClass.simpleName} \"${failure.message}\"")
            }
        }
    }

    LaunchedEffect(autoLaunchPicker) {
        if (autoLaunchPicker && !autoLaunched && step is GoogleSignInStep.AccountPickerLanding) {
            autoLaunched = true
            launchGoogleAccountPicker(
                mode = resolveGooglePickerMode(
                    isSwitchingAccount = isSwitchingAccount,
                    hasActiveYouTubeSession = hadYouTubeSessionAtStart,
                ),
                closeOnCancel = true,
            )
        }
    }

    /** Google may end the sign-in on www.youtube.com or m.youtube.com: the session is there, music.youtube.com reads it. */
    fun continueToMusic(view: WebView, host: String) {
        if (sentToMusic) return
        sentToMusic = true
        DiagnosticLog.record("youtube-account", "sign-in ended on $host, opening music.youtube.com")
        view.loadUrl(MUSIC_ORIGIN)
    }

    /** Leaving after signing in keeps the account instead of dropping it. */
    fun leave() {
        if (step is GoogleSignInStep.AccountPickerLanding) {
            closeWithReconciliation()
            return
        }
        val view = webView
        val cookie = signedInCookie()
        val host = view?.url?.let { runCatching { it.toUri().host.orEmpty() }.getOrDefault("") }.orEmpty()
        when (resolveLeaveAction(checking, cookie != null, host, sentToMusic)) {
            LeaveAction.IGNORE -> Unit
            LeaveAction.POP_BACK -> {
                error = null
                step = GoogleSignInStep.AccountPickerLanding
            }
            LeaveAction.FINISH -> if (view != null && cookie != null) finish(view, cookie) else closeWithReconciliation()
            LeaveAction.CONTINUE_TO_MUSIC -> if (view != null) continueToMusic(view, host.ifBlank { "unknown" }) else closeWithReconciliation()
        }
    }

    BackHandler {
        when (step) {
            GoogleSignInStep.AccountPickerLanding -> if (!pickingAccount) closeWithReconciliation()
            is GoogleSignInStep.WebSessionAuthorization -> {
                val view = webView
                when {
                    checking -> Unit
                    signedInCookie() != null -> leave()
                    view != null && view.canGoBack() -> view.goBack()
                    else -> {
                        error = null
                        step = GoogleSignInStep.AccountPickerLanding
                    }
                }
            }
        }
    }

    SpotifeurStatusBarStyle(
        color = Color.Transparent,
        useDarkIcons = false,
        navigationColor = Color.Transparent,
        useDarkNavigationIcons = false,
    )
    GlassBackdrop(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = GlassTokens.CanvasObsidian,
                        titleContentColor = GlassTokens.TextPrimary,
                        navigationIconContentColor = GlassTokens.TextPrimary,
                    ),
                    title = {
                        Text(
                            stringResource(R.string.google_signin_title),
                            style = GlassTypography.sheetTitle,
                            color = GlassTokens.TextPrimary,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    },
                    navigationIcon = {
                        GlassCircleIconButton(
                            onClick = ::leave,
                            contentDescription = stringResource(R.string.action_cancel),
                            size = 40.dp,
                            tier = GlassTier.Subtle,
                            borderBrush = GlassTokens.SpecularBorderBrush,
                            modifier = Modifier.padding(start = 10.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(20.dp))
                        }
                    },
                )
            },
        ) { inner ->
            val hasSong by model.ui.derivedHasSong.collectAsStateWithLifecycle()
            Box(
                Modifier
                    .padding(inner)
                    .padding(bottom = if (hasSong) fr.spotifeur.presentation.components.MiniPlayerHeight else 0.dp)
                    .fillMaxSize()
            ) {
                when (val currentStep = step) {
                    GoogleSignInStep.AccountPickerLanding -> {
                        GoogleAccountPickerLanding(
                            pickingAccount = pickingAccount,
                            errorMessage = error,
                            onContinueWithGoogle = {
                                launchGoogleAccountPicker(
                                    mode = resolveGooglePickerMode(
                                        isSwitchingAccount = isSwitchingAccount || pickedGoogleIdentityThisFlow,
                                        hasActiveYouTubeSession = hadYouTubeSessionAtStart,
                                    ),
                                )
                            },
                            onWebAuthorizationFallback = { openAuthorizationStep(null) },
                        )
                    }

                    is GoogleSignInStep.WebSessionAuthorization -> {
                        val targetUrl = remember(currentStep.selectedAccount?.email, currentStep.sessionId) {
                            buildYouTubeSignInUrl(currentStep.selectedAccount?.email)
                        }
                        Column(Modifier.fillMaxSize()) {
                            currentStep.selectedAccount?.let { chosen ->
                                GlassSurface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    shape = GlassShapes.md,
                                    tier = GlassTier.Standard,
                                    borderBrush = GlassTokens.VioletBorderBrush,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_google),
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = Color.Unspecified,
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = chosen.displayName?.takeIf(String::isNotBlank) ?: chosen.email,
                                                style = GlassTypography.chipLabel,
                                                color = GlassTokens.TextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = stringResource(R.string.google_picker_selected_hint, chosen.email),
                                                style = GlassTypography.cardSubtitle,
                                                color = GlassTokens.TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                launchGoogleAccountPicker(mode = GoogleSignInMode.SWITCH_ACCOUNT)
                                            },
                                            enabled = !checking && !pickingAccount,
                                        ) {
                                            Text(
                                                text = stringResource(R.string.google_picker_change_account),
                                                color = GlassTokens.VioletHighlight,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                            }
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                key(currentStep.sessionId) {
                                    AndroidView(
                                        modifier = Modifier.fillMaxSize(),
                                        factory = { viewContext ->
                                            WebView(viewContext).apply {
                                                settings.javaScriptEnabled = true
                                                settings.domStorageEnabled = true
                                                // Google refuses embedded WebViews that advertise "; wv" in the User-Agent.
                                                settings.userAgentString = settings.userAgentString.replace("; wv", "")
                                                    .replace(Regex("""Version/\S+\s"""), "")
                                                CookieManager.getInstance().let { cookies ->
                                                    cookies.setAcceptCookie(true)
                                                    cookies.setAcceptThirdPartyCookies(this, true)
                                                }
                                                webViewClient = object : WebViewClient() {
                                                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                                        val url = request.url
                                                        if (isAllowedNavigationScheme(url?.scheme)) return false
                                                        DiagnosticLog.record(
                                                            "youtube-account",
                                                            "blocked unsupported scheme=${url?.scheme.orEmpty()} url=${sanitizeUrlForLog(url?.toString())}",
                                                        )
                                                        if (request.isForMainFrame && !checking) {
                                                            error = "Unsupported navigation link (${url?.scheme ?: "unknown"}). Continue sign-in inside this window."
                                                        }
                                                        return true
                                                    }

                                                    override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                                                        val scheme = runCatching { url?.toUri()?.scheme }.getOrNull()
                                                        if (scheme == "http" || scheme == "https") {
                                                            error = null
                                                        }
                                                    }

                                                    override fun onPageFinished(view: WebView, url: String?) {
                                                        val host = url?.let { runCatching { it.toUri().host.orEmpty() }.getOrDefault("") }.orEmpty()
                                                        // accounts.youtube.com sets the cookies and consent.youtube.com asks for the user's choice: never cut them short.
                                                        if (host != MUSIC_HOST && host !in YOUTUBE_HOMES) return
                                                        val cookie = signedInCookie()
                                                        if (cookie == null) {
                                                            DiagnosticLog.record("youtube-account", "auth cookies unavailable on $host")
                                                            return
                                                        }
                                                        if (host == MUSIC_HOST) finish(view, cookie) else continueToMusic(view, host)
                                                    }

                                                    override fun onReceivedError(
                                                        view: WebView,
                                                        request: WebResourceRequest,
                                                        webError: WebResourceError,
                                                    ) {
                                                        if (!request.isForMainFrame) return
                                                        DiagnosticLog.record(
                                                            "youtube-account",
                                                            "webview error=${webError.errorCode} url=${sanitizeUrlForLog(request.url?.toString())}",
                                                        )
                                                        if (!checking) {
                                                            error = formatWebViewLoadError(webError.errorCode, webError.description, request.url?.host)
                                                        }
                                                    }

                                                    override fun onReceivedHttpError(
                                                        view: WebView,
                                                        request: WebResourceRequest,
                                                        errorResponse: WebResourceResponse,
                                                    ) {
                                                        if (!request.isForMainFrame) return
                                                        val status = errorResponse.statusCode
                                                        DiagnosticLog.record(
                                                            "youtube-account",
                                                            "webview http=$status url=${sanitizeUrlForLog(request.url?.toString())}",
                                                        )
                                                        if (status >= 400 && !checking) {
                                                            error = formatWebViewHttpError(status, request.url?.host)
                                                        }
                                                    }
                                                }
                                                // Clear previous WebView cookies so switching accounts uses the selected account cleanly.
                                                CookieManager.getInstance().removeAllCookies { loadUrl(targetUrl) }
                                                webView = this
                                            }
                                        },
                                        onRelease = { it.stopLoading(); it.destroy() },
                                    )
                                }
                                val authMotion = LocalGlassMotion.current
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = checking,
                                    enter = fadeIn(authMotion.spec(GlassMotionSpecs.FastFloat)),
                                    exit = fadeOut(authMotion.spec(GlassMotionSpecs.FastExitFloat)),
                                ) {
                                    GlassSurface(
                                        modifier = Modifier.fillMaxSize(),
                                        shape = GlassShapes.xs,
                                        tier = GlassTier.Elevated,
                                        borderWidth = 0.dp,
                                    ) {
                                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                                            CircularProgressIndicator(
                                                color = GlassTokens.VioletHighlight,
                                                trackColor = Color.White.copy(alpha = 0.14f),
                                            )
                                            Text(
                                                stringResource(R.string.google_signin_checking),
                                                Modifier.padding(16.dp),
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = GlassTokens.TextPrimary,
                                            )
                                        }
                                    }
                                }
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = error != null,
                                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
                                    enter = fadeIn(authMotion.spec(GlassMotionSpecs.FastFloat)) +
                                        expandVertically(animationSpec = authMotion.spec(GlassMotionSprings.standard())),
                                    exit = fadeOut(authMotion.spec(GlassMotionSpecs.FastExitFloat)) +
                                        shrinkVertically(animationSpec = authMotion.spec(GlassMotionSprings.standard())),
                                ) {
                                error?.let { message ->
                                    GlassSurface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = GlassShapes.lg,
                                        tier = GlassTier.Elevated,
                                        containerColor = GlassTokens.FillErrorFallback,
                                        borderBrush = GlassTokens.ErrorBorderBrush,
                                    ) {
                                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text(message, color = GlassTokens.TextError, style = MaterialTheme.typography.bodyMedium)
                                            GlassTonalButton(onClick = {
                                                error = null
                                                val view = webView
                                                val existingCookie = signedInCookie()
                                                val host = view?.url?.let { runCatching { it.toUri().host.orEmpty() }.getOrDefault("") }.orEmpty()
                                                if (view != null && existingCookie != null) {
                                                    if (host == MUSIC_HOST) finish(view, existingCookie)
                                                    else {
                                                        sentToMusic = false
                                                        continueToMusic(view, host.ifBlank { "retry" })
                                                    }
                                                } else {
                                                    sentToMusic = false
                                                    view?.loadUrl(targetUrl)
                                                }
                                            }) { Text(stringResource(R.string.google_signin_retry)) }
                                        }
                                    }
                                }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleAccountPickerLanding(
    pickingAccount: Boolean,
    errorMessage: String?,
    onContinueWithGoogle: () -> Unit,
    onWebAuthorizationFallback: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = GlassSpacing.lg, vertical = GlassSpacing.md),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            shape = GlassShapes.xl,
            tier = GlassTier.Elevated,
            borderBrush = GlassTokens.SpotlightBorderBrush,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(GlassSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.md),
                horizontalAlignment = Alignment.Start,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.sm),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(GlassTokens.FillAccent)
                            .border(1.dp, GlassTokens.VioletBorderBrush, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_source_youtube_music),
                            contentDescription = null,
                            tint = GlassTokens.VioletHighlight,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    GlassSurface(
                        shape = GlassShapes.pill,
                        tier = GlassTier.Accent,
                        borderBrush = GlassTokens.VioletBorderBrush,
                    ) {
                        Text(
                            text = stringResource(R.string.search_source_youtube),
                            style = GlassTypography.chipLabel,
                            color = GlassTokens.VioletHighlight,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(GlassSpacing.xs)) {
                    Text(
                        text = stringResource(R.string.google_picker_heading),
                        style = GlassTypography.sheetTitle,
                        color = GlassTokens.TextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.google_picker_subtitle),
                        style = GlassTypography.body,
                        color = GlassTokens.TextSecondary,
                    )
                }

                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = GlassShapes.md,
                    tier = GlassTier.Subtle,
                    borderBrush = GlassTokens.SubtleBorderBrush,
                ) {
                    Text(
                        text = stringResource(R.string.google_picker_auth_note),
                        style = GlassTypography.cardSubtitle,
                        color = GlassTokens.TextSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }

                val pickerMotion = LocalGlassMotion.current
                AnimatedVisibility(
                    visible = errorMessage != null,
                    enter = fadeIn(pickerMotion.spec(GlassMotionSpecs.FastFloat)) +
                        expandVertically(animationSpec = pickerMotion.spec(GlassMotionSprings.standard())),
                    exit = fadeOut(pickerMotion.spec(GlassMotionSpecs.FastExitFloat)) +
                        shrinkVertically(animationSpec = pickerMotion.spec(GlassMotionSprings.standard())),
                ) {
                    if (errorMessage != null) {
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = GlassShapes.md,
                            tier = GlassTier.Standard,
                            containerColor = GlassTokens.FillErrorFallback,
                            borderBrush = GlassTokens.ErrorBorderBrush,
                        ) {
                            Text(
                                text = errorMessage,
                                style = GlassTypography.body,
                                color = GlassTokens.TextError,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }

                GlassButton(
                    onClick = onContinueWithGoogle,
                    enabled = !pickingAccount,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    AnimatedContent(
                        targetState = pickingAccount,
                        transitionSpec = {
                            fadeIn(pickerMotion.spec(GlassMotionSpecs.VeryFastFloat)) togetherWith
                                fadeOut(pickerMotion.spec(GlassMotionSpecs.FastExitFloat))
                        },
                        label = "googlePickerLoading",
                    ) { loading ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = GlassTokens.TextOnAccent,
                                )
                                Text(stringResource(R.string.google_picker_loading))
                            } else {
                                Icon(
                                    painter = painterResource(R.drawable.ic_google),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = Color.Unspecified,
                                )
                                Text(stringResource(R.string.google_picker_cta))
                            }
                        }
                    }
                }

                GlassOutlinedButton(
                    onClick = onWebAuthorizationFallback,
                    enabled = !pickingAccount,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.google_picker_web_fallback),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
