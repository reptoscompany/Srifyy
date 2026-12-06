package fr.spotifeur.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import fr.spotifeur.BuildConfig
import fr.spotifeur.R
import fr.spotifeur.data.NetworkMonitor
import fr.spotifeur.data.diagnostics.DiagnosticLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

internal enum class GoogleSignInMode {
    DEFAULT,
    SWITCH_ACCOUNT,
    SILENT_OR_REFRESH,
}

internal data class GoogleCredentialQueryParams(
    val filterByAuthorizedAccounts: Boolean,
    val autoSelectEnabled: Boolean,
)

internal sealed interface NativeGoogleAuthOutcome {
    data class Success(val session: GoogleAccountSession) : NativeGoogleAuthOutcome
    data object Cancelled : NativeGoogleAuthOutcome
    data object Offline : NativeGoogleAuthOutcome
    data object MissingConfig : NativeGoogleAuthOutcome
    data object NoGoogleAccount : NativeGoogleAuthOutcome
    data class TokenValidationFailed(val reason: GoogleTokenErrorReason) : NativeGoogleAuthOutcome
    data class DeveloperConfigurationError(val detail: String?) : NativeGoogleAuthOutcome
    data class Error(val detail: String?) : NativeGoogleAuthOutcome
}

/**
 * Official Android Credential Manager + Google Identity Services flow using GetGoogleIdOption.
 * Never opens an embedded WebView, password prompt, or cookie scraper.
 */
internal object NativeGoogleAuth {

    fun normalizeClientId(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() && !it.startsWith("YOUR_") }

    fun resolveInitialQueryParams(
        mode: GoogleSignInMode,
        hasPreviouslyAuthorized: Boolean,
    ): GoogleCredentialQueryParams = when {
        mode == GoogleSignInMode.SWITCH_ACCOUNT -> GoogleCredentialQueryParams(
            filterByAuthorizedAccounts = false,
            autoSelectEnabled = false,
        )
        mode == GoogleSignInMode.SILENT_OR_REFRESH || hasPreviouslyAuthorized -> GoogleCredentialQueryParams(
            filterByAuthorizedAccounts = true,
            autoSelectEnabled = true,
        )
        else -> GoogleCredentialQueryParams(
            filterByAuthorizedAccounts = false,
            autoSelectEnabled = false,
        )
    }

    fun buildGoogleIdRequest(
        webClientId: String,
        nonce: String,
        filterByAuthorizedAccounts: Boolean,
        autoSelectEnabled: Boolean,
    ): GetCredentialRequest {
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(filterByAuthorizedAccounts)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(autoSelectEnabled)
            .setNonce(nonce)
            .build()
        return GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()
    }

    fun classifyException(failure: Throwable): NativeGoogleAuthOutcome = when (failure) {
        is GoogleTokenValidationException -> if (failure.reason == GoogleTokenErrorReason.NETWORK_UNAVAILABLE) {
            NativeGoogleAuthOutcome.Offline
        } else {
            NativeGoogleAuthOutcome.TokenValidationFailed(failure.reason)
        }
        is GetCredentialCancellationException -> NativeGoogleAuthOutcome.Cancelled
        is NoCredentialException -> NativeGoogleAuthOutcome.NoGoogleAccount
        is GetCredentialProviderConfigurationException,
        is GetCredentialUnsupportedException, -> NativeGoogleAuthOutcome.Error("Google Credential Manager is unavailable on this device.")
        is GoogleIdTokenParsingException -> NativeGoogleAuthOutcome.TokenValidationFailed(GoogleTokenErrorReason.MALFORMED_TOKEN)
        is GetCredentialException -> {
            val message = failure.errorMessage?.toString()?.takeIf(String::isNotBlank)
            if (message != null && message.contains("28444")) {
                NativeGoogleAuthOutcome.DeveloperConfigurationError(message)
            } else {
                NativeGoogleAuthOutcome.Error(message)
            }
        }
        else -> NativeGoogleAuthOutcome.Error(null)
    }

    private fun logCredentialFailure(stage: String, failure: Throwable) {
        val credEx = failure as? GetCredentialException
        val message = credEx?.errorMessage?.toString() ?: failure.message
        val gmsStatus = message?.let { Regex("\\b(28444|\\d{4,5})\\b").find(it)?.groupValues?.get(1) }
        val summary = buildString {
            append("stage=").append(stage)
            append(" class=").append(failure.javaClass.name)
            credEx?.type?.let { append(" type=").append(it) }
            gmsStatus?.let { append(" status=").append(it) }
            message?.let { append(" msg=").append(it.take(160)) }
            failure.cause?.let { cause ->
                append(" cause=").append(cause.javaClass.name)
            }
        }
        DiagnosticLog.record("google-auth", summary)
        Log.e("SpotifeurGoogleAuth", summary, failure)
    }

    suspend fun signIn(
        context: Context,
        mode: GoogleSignInMode = GoogleSignInMode.DEFAULT,
        configuredWebClientId: String? = BuildConfig.GOOGLE_WEB_CLIENT_ID,
    ): NativeGoogleAuthOutcome {
        val webClientId = normalizeClientId(configuredWebClientId) ?: return NativeGoogleAuthOutcome.MissingConfig
        if (!NetworkMonitor.online.value) return NativeGoogleAuthOutcome.Offline

        val activityContext = findActivity(context) ?: context
        val credentialManager = CredentialManager.create(activityContext)
        val initial = resolveInitialQueryParams(mode, GoogleAccountStore.hasPreviouslyAuthorized)

        suspend fun attempt(params: GoogleCredentialQueryParams): NativeGoogleAuthOutcome {
            val nonce = UUID.randomUUID().toString()
            val request = buildGoogleIdRequest(
                webClientId = webClientId,
                nonce = nonce,
                filterByAuthorizedAccounts = params.filterByAuthorizedAccounts,
                autoSelectEnabled = params.autoSelectEnabled,
            )
            val response = credentialManager.getCredential(
                context = activityContext,
                request = request,
            )
            val credential = response.credential
            if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                DiagnosticLog.record("google-auth", "unexpected credential type=${credential.type}")
                return NativeGoogleAuthOutcome.Error(null)
            }
            val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val validated = withContext(Dispatchers.IO) {
                GoogleIdTokenValidator.validate(
                    idToken = googleCredential.idToken,
                    expectedAudience = webClientId,
                    expectedNonce = nonce,
                )
            }
            val session = GoogleAccountSession(
                subject = validated.subject,
                email = validated.email,
                displayName = validated.displayName ?: googleCredential.displayName?.takeIf(String::isNotBlank),
                photoUrl = validated.photoUrl ?: googleCredential.profilePictureUri?.toString()?.takeIf { it.startsWith("https://") },
                idToken = googleCredential.idToken,
                issuedAtEpochSec = validated.issuedAtEpochSec,
                expiresAtEpochSec = validated.expiresAtEpochSec,
                signedInAtMs = System.currentTimeMillis(),
            )
            GoogleAccountStore.save(session)
            return NativeGoogleAuthOutcome.Success(session)
        }

        return try {
            attempt(initial)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (noCredential: NoCredentialException) {
            if (initial.filterByAuthorizedAccounts && mode != GoogleSignInMode.SILENT_OR_REFRESH) {
                // Previously authorized token is unavailable or revoked; fall back to full account chooser.
                try {
                    attempt(
                        GoogleCredentialQueryParams(
                            filterByAuthorizedAccounts = false,
                            autoSelectEnabled = false,
                        ),
                    )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (fallbackFailure: Throwable) {
                    logCredentialFailure("fallback", fallbackFailure)
                    classifyException(fallbackFailure)
                }
            } else {
                DiagnosticLog.record("google-auth", "no Google account credential available")
                NativeGoogleAuthOutcome.NoGoogleAccount
            }
        } catch (failure: Throwable) {
            logCredentialFailure("initial", failure)
            classifyException(failure)
        }
    }

    /**
     * Silently refreshes an expired Google Identity session without prompting the user with an
     * interactive account chooser if Credential Manager cannot re-issue a token silently.
     */
    suspend fun refreshSessionSilently(
        context: Context,
        configuredWebClientId: String? = BuildConfig.GOOGLE_WEB_CLIENT_ID,
    ): NativeGoogleAuthOutcome {
        val current = GoogleAccountStore.currentSession() ?: return NativeGoogleAuthOutcome.NoGoogleAccount
        if (!current.isCredentialExpired()) return NativeGoogleAuthOutcome.Success(current)
        val activity = findActivity(context) ?: return NativeGoogleAuthOutcome.Error(null)
        return signIn(
            context = activity,
            mode = GoogleSignInMode.SILENT_OR_REFRESH,
            configuredWebClientId = configuredWebClientId,
        )
    }

    /** True when native Google Credential Manager couldn't pick an account and Android's system chooser should open instead. */
    fun shouldFallbackToSystemAccountChooser(outcome: NativeGoogleAuthOutcome): Boolean = when (outcome) {
        NativeGoogleAuthOutcome.MissingConfig,
        NativeGoogleAuthOutcome.NoGoogleAccount,
        is NativeGoogleAuthOutcome.DeveloperConfigurationError,
        is NativeGoogleAuthOutcome.Error -> true
        is NativeGoogleAuthOutcome.Success,
        NativeGoogleAuthOutcome.Cancelled,
        NativeGoogleAuthOutcome.Offline,
        is NativeGoogleAuthOutcome.TokenValidationFailed -> false
    }

    suspend fun signOut(context: Context) {
        GoogleAccountStore.clear()
        runCatching {
            CredentialManager.create(context.applicationContext)
                .clearCredentialState(ClearCredentialStateRequest())
        }
    }

    private tailrec fun findActivity(context: Context): Activity? = when (context) {
        is Activity -> context
        is ContextWrapper -> findActivity(context.baseContext)
        else -> null
    }

    fun formatOutcomeMessage(context: Context, outcome: NativeGoogleAuthOutcome): String? = when (outcome) {
        is NativeGoogleAuthOutcome.Success -> null
        NativeGoogleAuthOutcome.Cancelled -> context.getString(R.string.google_auth_cancelled)
        NativeGoogleAuthOutcome.Offline -> context.getString(R.string.google_auth_offline)
        NativeGoogleAuthOutcome.MissingConfig -> context.getString(R.string.google_auth_missing_config)
        NativeGoogleAuthOutcome.NoGoogleAccount -> context.getString(R.string.google_auth_no_accounts)
        is NativeGoogleAuthOutcome.TokenValidationFailed -> context.getString(R.string.google_auth_token_invalid)
        is NativeGoogleAuthOutcome.DeveloperConfigurationError -> context.getString(R.string.google_auth_developer_error)
        is NativeGoogleAuthOutcome.Error -> outcome.detail ?: context.getString(R.string.google_auth_failed)
    }
}
