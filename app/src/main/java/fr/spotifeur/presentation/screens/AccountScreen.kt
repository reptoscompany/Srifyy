@file:Suppress("LocalContextGetResourceValueCall") // A language change recreates the activity.

package fr.spotifeur.presentation.screens

import android.accounts.AccountManager
import android.app.Activity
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalAutofillManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.spotifeur.AccountUi
import fr.spotifeur.R
import fr.spotifeur.SpotifeurModel
import fr.spotifeur.data.auth.GoogleAccountStore
import fr.spotifeur.data.auth.NativeGoogleAuth
import fr.spotifeur.data.auth.NativeGoogleAuthOutcome
import fr.spotifeur.data.auth.resolveGooglePickerMode
import fr.spotifeur.data.auth.shouldClearUnlinkedGoogleIdentityOnCancel
import kotlinx.coroutines.launch
import fr.spotifeur.ui.glass.GlassBackdrop
import fr.spotifeur.ui.glass.GlassButton
import fr.spotifeur.ui.glass.GlassCircleIconButton
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassMotionSprings
import fr.spotifeur.ui.glass.GlassOutlinedButton
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassSpacing
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTextField
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.GlassTonalButton
import fr.spotifeur.ui.glass.GlassTypography
import fr.spotifeur.ui.glass.LocalGlassMotion
import fr.spotifeur.ui.theme.GoogleSansRounded
import fr.spotifeur.ui.theme.SpotifeurStatusBarStyle

private enum class AuthEntryMode {
    LANDING,
    SPOTIFY,
    YOUTUBE_MUSIC,
}

@Composable
fun AccountScreen(
    model: SpotifeurModel,
    account: AccountUi,
    startWithSpotify: Boolean = false,
    onDismissSpotify: (() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember {
        mutableStateOf(
            if (startWithSpotify || account.working || account.codeLength != null || account.error != null) {
                AuthEntryMode.SPOTIFY
            } else {
                AuthEntryMode.LANDING
            }
        )
    }
    var youtubeBusy by remember { mutableStateOf(false) }
    var youtubeStatus by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var youtubeInitialAccount by remember { mutableStateOf<GoogleAccountChoice?>(null) }
    var hadYouTubeSessionBeforeAuth by remember { mutableStateOf(false) }
    var youtubePickedGoogleIdentity by remember { mutableStateOf(false) }
    var spotifyGoogle by remember { mutableStateOf(false) }
    var spotifyGoogleFailed by remember { mutableStateOf(false) }

    val systemAccountChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        youtubeBusy = false
        val chosen = parseAccountChooserResult(
            resultCode = result.resultCode,
            accountName = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME),
            accountType = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_TYPE),
        )
        if (chosen != null) {
            youtubeInitialAccount = chosen
            mode = AuthEntryMode.YOUTUBE_MUSIC
        } else if (result.resultCode != Activity.RESULT_CANCELED) {
            youtubeInitialAccount = null
            mode = AuthEntryMode.YOUTUBE_MUSIC
        }
    }

    LaunchedEffect(startWithSpotify, account.working, account.codeLength, account.error) {
        if (startWithSpotify || account.working || account.codeLength != null || account.error != null) {
            mode = AuthEntryMode.SPOTIFY
        }
    }

    if (mode == AuthEntryMode.YOUTUBE_MUSIC) {
        GoogleSignInContent(
            model = model,
            initialAccount = youtubeInitialAccount,
            isSwitchingAccount = hadYouTubeSessionBeforeAuth,
            startWithWebAuthorization = true,
            autoLaunchPicker = false,
            onFinished = {
                youtubePickedGoogleIdentity = false
                mode = AuthEntryMode.LANDING
            },
            onClose = {
                if (youtubePickedGoogleIdentity && shouldClearUnlinkedGoogleIdentityOnCancel(
                        hadExistingYouTubeSession = hadYouTubeSessionBeforeAuth,
                        isYouTubeCurrentlySignedIn = model.youTubeAccount.value != null,
                    )
                ) {
                    GoogleAccountStore.clear()
                    scope.launch { NativeGoogleAuth.signOut(ctx) }
                }
                youtubePickedGoogleIdentity = false
                mode = AuthEntryMode.LANDING
            },
        )
        return
    }

    if (spotifyGoogle) {
        SpotifyGoogleSignIn(
            onSigned = { code, idToken ->
                spotifyGoogle = false
                spotifyGoogleFailed = false
                model.connectSpotifyGoogle(code, idToken, SPOTIFY_GOOGLE_REDIRECT)
            },
            onFailed = {
                spotifyGoogle = false
                spotifyGoogleFailed = true
            },
            onClose = { spotifyGoogle = false },
        )
        return
    }

    SpotifeurStatusBarStyle(
        color = Color.Transparent,
        useDarkIcons = false,
        navigationColor = Color.Transparent,
        useDarkNavigationIcons = false,
    )

    if (mode == AuthEntryMode.SPOTIFY) {
        BackHandler(enabled = !account.working) {
            if (onDismissSpotify != null) onDismissSpotify() else mode = AuthEntryMode.LANDING
        }
    }

    GlassBackdrop(modifier = Modifier.fillMaxSize()) {
        val motion = LocalGlassMotion.current
        BoxWithConstraints(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    fadeIn(motion.spec(GlassMotionSpecs.StandardFloat)) togetherWith
                        fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat))
                },
                label = "authEntryMode",
            ) { currentMode ->
            Column(
                Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (currentMode) {
                    AuthEntryMode.LANDING -> {
                        Spacer(Modifier.height(36.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            GlassSurface(
                                modifier = Modifier.size(64.dp),
                                shape = CircleShape,
                                tier = GlassTier.Accent,
                                borderBrush = GlassTokens.VioletBorderBrush,
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Image(
                                        painter = painterResource(R.drawable.srifyy_launcher_symbol),
                                        contentDescription = stringResource(R.string.app_name),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape),
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.app_name),
                                fontFamily = GoogleSansRounded,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 54.sp,
                                lineHeight = 58.sp,
                                letterSpacing = (-1.5).sp,
                                color = GlassTokens.VioletHighlight,
                            )
                            Text(
                                text = stringResource(R.string.login_hero_subtitle),
                                style = GlassTypography.sheetTitle,
                                color = GlassTokens.TextSecondary,
                            )
                        }

                        Spacer(Modifier.weight(1f))

                        GlassSurface(
                            shape = GlassShapes.xl,
                            tier = GlassTier.Elevated,
                            borderBrush = GlassTokens.SpotlightBorderBrush,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                GlassButton(
                                    onClick = {
                                        model.clearAccountError()
                                        youtubeStatus = null
                                        mode = AuthEntryMode.SPOTIFY
                                    },
                                    enabled = !youtubeBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_source_spotify),
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.login_continue_spotify),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                GlassTonalButton(
                                    onClick = {
                                        if (youtubeBusy) return@GlassTonalButton
                                        model.clearAccountError()
                                        youtubeStatus = null
                                        youtubeBusy = true
                                        hadYouTubeSessionBeforeAuth = model.youTubeAccount.value != null
                                        val pickerMode = resolveGooglePickerMode(
                                            isSwitchingAccount = hadYouTubeSessionBeforeAuth,
                                            hasActiveYouTubeSession = hadYouTubeSessionBeforeAuth,
                                        )
                                        scope.launch {
                                            var launchedChooser = false
                                            try {
                                                when (val outcome = NativeGoogleAuth.signIn(ctx, pickerMode)) {
                                                    is NativeGoogleAuthOutcome.Success -> {
                                                        youtubePickedGoogleIdentity = true
                                                        youtubeInitialAccount = GoogleAccountChoice(
                                                            email = outcome.session.email,
                                                            displayName = outcome.session.displayName,
                                                            photoUrl = outcome.session.photoUrl,
                                                            fromCredentialManager = true,
                                                        )
                                                        mode = AuthEntryMode.YOUTUBE_MUSIC
                                                    }
                                                    NativeGoogleAuthOutcome.Cancelled -> Unit
                                                    NativeGoogleAuthOutcome.Offline,
                                                    is NativeGoogleAuthOutcome.TokenValidationFailed -> {
                                                        NativeGoogleAuth.formatOutcomeMessage(ctx, outcome)?.let {
                                                            youtubeStatus = it to true
                                                        }
                                                    }
                                                    else -> {
                                                        // Fall back to Android's official Google account chooser before direct YouTube Music web authorization.
                                                        val chooserLaunch = runCatching {
                                                            systemAccountChooserLauncher.launch(createGoogleAccountChooserIntent())
                                                        }
                                                        if (chooserLaunch.isSuccess) {
                                                            launchedChooser = true
                                                        } else {
                                                            youtubeInitialAccount = null
                                                            mode = AuthEntryMode.YOUTUBE_MUSIC
                                                        }
                                                    }
                                                }
                                            } finally {
                                                if (!launchedChooser) {
                                                    youtubeBusy = false
                                                }
                                            }
                                        }
                                    },
                                    enabled = !youtubeBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(56.dp),
                                ) {
                                    if (youtubeBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = GlassTokens.VioletHighlight,
                                        )
                                        Text(
                                            text = stringResource(R.string.youtube_connecting),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    } else {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_source_youtube_music),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                            tint = GlassTokens.VioletHighlight,
                                        )
                                        Text(
                                            text = stringResource(R.string.login_continue_youtube),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                val landingMotion = LocalGlassMotion.current
                                AnimatedVisibility(
                                    visible = youtubeStatus != null,
                                    enter = fadeIn(landingMotion.spec(GlassMotionSpecs.FastFloat)) +
                                        expandVertically(animationSpec = landingMotion.spec(GlassMotionSprings.standard())),
                                    exit = fadeOut(landingMotion.spec(GlassMotionSpecs.FastExitFloat)) +
                                        shrinkVertically(animationSpec = landingMotion.spec(GlassMotionSprings.standard())),
                                ) {
                                    youtubeStatus?.let { (messageText, isError) ->
                                        GlassSurface(
                                            shape = GlassShapes.sm,
                                            tier = GlassTier.Subtle,
                                            containerColor = if (isError) GlassTokens.FillErrorFallback else GlassTokens.FillSubtleFallback,
                                            borderBrush = if (isError) GlassTokens.ErrorBorderBrush else GlassTokens.SubtleBorderBrush,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = messageText,
                                                modifier = Modifier.padding(12.dp),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isError) GlassTokens.TextError else GlassTokens.TextSecondary,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        TextButton(
                            onClick = model::continueWithoutAccount,
                            enabled = !youtubeBusy,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            Text(
                                text = ctx.getString(R.string.continue_without_account),
                                style = MaterialTheme.typography.titleSmall,
                                color = GlassTokens.TextSecondary,
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    AuthEntryMode.YOUTUBE_MUSIC -> Unit
                    AuthEntryMode.SPOTIFY -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.sm),
                        ) {
                            GlassCircleIconButton(
                                onClick = {
                                    if (!account.working) {
                                        if (onDismissSpotify != null) onDismissSpotify() else mode = AuthEntryMode.LANDING
                                    }
                                },
                                enabled = !account.working,
                                contentDescription = stringResource(R.string.common_back),
                                size = 40.dp,
                                tier = GlassTier.Subtle,
                                borderBrush = GlassTokens.SpecularBorderBrush,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(20.dp))
                            }
                            Text(
                                text = stringResource(R.string.app_name),
                                fontFamily = GoogleSansRounded,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                color = GlassTokens.VioletHighlight,
                            )
                        }

                        Spacer(Modifier.weight(1f))

                        GlassSurface(
                            shape = GlassShapes.xl,
                            tier = GlassTier.Elevated,
                            borderBrush = GlassTokens.SpotlightBorderBrush,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(20.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(painterResource(R.drawable.ic_source_spotify), null, Modifier.size(24.dp), tint = GlassTokens.VioletHighlight)
                                    Text(
                                        stringResource(R.string.search_source_spotify),
                                        Modifier.padding(start = 10.dp).weight(1f),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = GlassTokens.TextPrimary,
                                        fontFamily = GoogleSansRounded,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    GlassSurface(
                                        shape = CircleShape,
                                        tier = GlassTier.Accent,
                                        borderBrush = GlassTokens.VioletBorderBrush,
                                    ) {
                                        Text(
                                            ctx.getString(R.string.login_optional),
                                            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = GlassTokens.VioletHighlight,
                                        )
                                    }
                                }
                                SignInForm(account, model, spotifyGoogleFailed) {
                                    spotifyGoogleFailed = false
                                    spotifyGoogle = true
                                }
                            }
                        }

                        if (account.codeLength == null) {
                            GlassTonalButton(
                                onClick = {
                                    if (onDismissSpotify != null) onDismissSpotify() else model.continueWithoutAccount()
                                },
                                enabled = !account.working,
                                modifier = Modifier.fillMaxWidth().height(54.dp),
                            ) {
                                Text(
                                    if (onDismissSpotify != null) stringResource(R.string.common_cancel)
                                    else ctx.getString(R.string.continue_without_account),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
            }
        }
    }
}

internal data class SpotifySignInFormState(
    val username: String = "",
    val password: String = "",
    val passwordMode: Boolean = false,
    val code: String = "",
) {
    fun cancel(): SpotifySignInFormState = copy(password = "", code = "")

    fun switchMode(usePassword: Boolean): SpotifySignInFormState =
        copy(passwordMode = usePassword, password = "")

    /**
     * Switches from password login to email-code login, clearing any entered password and returning
     * whether [username] already looks like an email address ready to trigger email-code sign-in.
     */
    fun switchToEmailCodeFallback(): Pair<SpotifySignInFormState, Boolean> {
        val next = copy(passwordMode = false, password = "")
        val hasEmail = username.trim().contains('@')
        return next to hasEmail
    }

    /** Preserves password when auth fails, and clears sensitive inputs when auth completes cleanly. */
    fun reconcileAuthProgress(
        wasWorking: Boolean,
        nowWorking: Boolean,
        error: String?,
        hasCodePrompt: Boolean,
    ): SpotifySignInFormState =
        if (wasWorking && !nowWorking && error == null && !hasCodePrompt) copy(password = "", code = "")
        else this
}

@Composable
private fun SignInForm(account: AccountUi, model: SpotifeurModel, googleFailed: Boolean, onGoogle: () -> Unit) {
    val ctx = LocalContext.current
    val focus = LocalFocusManager.current
    val autofill = LocalAutofillManager.current
    var form by remember { mutableStateOf(SpotifySignInFormState()) }
    var wasWorking by remember { mutableStateOf(account.working) }
    val working = account.working

    LaunchedEffect(account.working, account.error, account.codeLength) {
        form = form.reconcileAuthProgress(wasWorking, account.working, account.error, account.codeLength != null)
        wasWorking = account.working
    }
    DisposableEffect(Unit) {
        onDispose { form = form.cancel() }
    }

    Column(Modifier.fillMaxWidth()) {
        run {
            val codeLength = account.codeLength
            when {
                codeLength != null -> {
                    Text(
                        account.codeEmail?.let { ctx.getString(R.string.code_prompt_email, it) }
                            ?: ctx.getString(R.string.code_prompt),
                        Modifier.padding(top = 16.dp, bottom = 10.dp),
                        color = GlassTokens.TextSecondary,
                    )
                    GlassTextField(
                        value = form.code,
                        onValueChange = { value -> form = form.copy(code = value.filter { it in '0'..'9' }.take(codeLength)) },
                        label = ctx.getString(R.string.code_label),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = GlassShapes.md,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    GlassButton(
                        onClick = {
                            autofill?.cancel()
                            focus.clearFocus()
                            model.submitCode(form.code)
                            form = form.copy(code = "")
                        },
                        enabled = form.code.length == codeLength,
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(54.dp),
                    ) { Text(ctx.getString(R.string.code_confirm)) }
                    TextButton(onClick = {
                        form = form.cancel()
                        model.disconnectSpotify()
                    }) { Text(ctx.getString(R.string.action_cancel), color = GlassTokens.TextSecondary) }
                }
                else -> {
                    Spacer(Modifier.height(16.dp))
                    GlassTextField(
                        value = form.username,
                        onValueChange = { form = form.copy(username = it) },
                        label = if (form.passwordMode) ctx.getString(R.string.login_user) else ctx.getString(R.string.login_email),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        enabled = !working,
                        singleLine = true,
                        shape = GlassShapes.md,
                        modifier = Modifier.fillMaxWidth().semantics {
                            contentType = ContentType.Username + ContentType.EmailAddress
                        },
                    )
                    if (form.passwordMode) GlassTextField(
                        value = form.password,
                        onValueChange = { form = form.copy(password = it) },
                        label = ctx.getString(R.string.login_password),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        enabled = !working,
                        singleLine = true,
                        shape = GlassShapes.md,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).semantics {
                            contentType = ContentType.Password
                        },
                    )
                    val signInMotion = LocalGlassMotion.current
                    GlassButton(
                        onClick = {
                            if (!form.passwordMode) autofill?.cancel()
                            focus.clearFocus()
                            if (form.passwordMode) model.connectSpotify(form.username, form.password)
                            else model.connectSpotifyEmail(form.username)
                        },
                        enabled = !working && form.username.isNotBlank() && (!form.passwordMode || form.password.isNotEmpty()),
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(54.dp),
                    ) {
                        AnimatedContent(
                            targetState = Triple(account.working, form.passwordMode, Unit),
                            transitionSpec = {
                                fadeIn(signInMotion.spec(GlassMotionSpecs.VeryFastFloat)) togetherWith
                                    fadeOut(signInMotion.spec(GlassMotionSpecs.FastExitFloat))
                            },
                            label = "spotifyAuthButtonLabel",
                        ) { (isWorking, isPasswordMode, _) ->
                            Text(when {
                                isWorking -> ctx.getString(R.string.login_connecting)
                                isPasswordMode -> ctx.getString(R.string.login_with_password)
                                else -> ctx.getString(R.string.login_with_code)
                            })
                        }
                    }
                    GlassOutlinedButton(
                        onClick = onGoogle,
                        enabled = !working,
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(54.dp),
                    ) {
                        Icon(painterResource(R.drawable.ic_google), null, Modifier.size(20.dp), tint = Color.Unspecified)
                        Text(ctx.getString(R.string.login_with_google), Modifier.padding(start = 6.dp))
                    }
                    TextButton(
                        onClick = {
                            form = form.switchMode(!form.passwordMode)
                            model.clearAccountError()
                        },
                        enabled = !working,
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp),
                    ) {
                        Text(
                            if (form.passwordMode) ctx.getString(R.string.login_use_code) else ctx.getString(R.string.login_use_password),
                            color = GlassTokens.VioletHighlight,
                        )
                    }
                    AnimatedVisibility(
                        visible = account.working,
                        enter = fadeIn(signInMotion.spec(GlassMotionSpecs.FastFloat)),
                        exit = fadeOut(signInMotion.spec(GlassMotionSpecs.FastExitFloat)),
                    ) {
                        TextButton(onClick = {
                            form = form.cancel()
                            model.disconnectSpotify()
                        }) { Text(ctx.getString(R.string.action_cancel), color = GlassTokens.TextSecondary) }
                    }
                    val authErrorMessage = account.error ?: ctx.getString(R.string.spotify_google_failed).takeIf { googleFailed && !working }
                    AnimatedVisibility(
                        visible = authErrorMessage != null,
                        enter = fadeIn(signInMotion.spec(GlassMotionSpecs.FastFloat)) +
                            expandVertically(animationSpec = signInMotion.spec(GlassMotionSprings.standard())),
                        exit = fadeOut(signInMotion.spec(GlassMotionSpecs.FastExitFloat)) +
                            shrinkVertically(animationSpec = signInMotion.spec(GlassMotionSprings.standard())),
                    ) {
                        if (authErrorMessage != null) {
                            GlassSurface(
                                shape = GlassShapes.sm,
                                tier = GlassTier.Subtle,
                                containerColor = GlassTokens.FillErrorFallback,
                                borderBrush = GlassTokens.ErrorBorderBrush,
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            ) {
                                Text(
                                    authErrorMessage,
                                    Modifier.padding(12.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GlassTokens.TextError,
                                )
                            }
                        }
                    }
                    if (account.offerEmailCodeFallback && form.passwordMode && !working) {
                        GlassTonalButton(
                            onClick = {
                                val (nextForm, hasEmail) = form.switchToEmailCodeFallback()
                                form = nextForm
                                model.clearAccountError()
                                if (hasEmail) model.connectSpotifyEmail(nextForm.username)
                            },
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(48.dp),
                        ) {
                            Text(ctx.getString(R.string.login_switch_to_email_code))
                        }
                    }
                }
            }
        }
    }
}
