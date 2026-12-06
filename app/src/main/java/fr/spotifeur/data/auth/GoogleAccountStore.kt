package fr.spotifeur.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class GoogleAccountSession(
    val subject: String,
    val email: String,
    val displayName: String? = null,
    val photoUrl: String? = null,
    val idToken: String,
    val issuedAtEpochSec: Long = 0L,
    val expiresAtEpochSec: Long = 0L,
    val signedInAtMs: Long = 0L,
) {
    fun isCredentialExpired(nowEpochSec: Long = System.currentTimeMillis() / 1000L): Boolean =
        expiresAtEpochSec > 0L && nowEpochSec >= expiresAtEpochSec

    val preferredLabel: String
        get() = displayName?.takeIf(String::isNotBlank) ?: email

    companion object {
        internal fun encodeJson(session: GoogleAccountSession): String = JSONObject()
            .put("subject", session.subject)
            .put("email", session.email)
            .put("displayName", session.displayName.orEmpty())
            .put("photoUrl", session.photoUrl.orEmpty())
            .put("idToken", session.idToken)
            .put("issuedAtEpochSec", session.issuedAtEpochSec)
            .put("expiresAtEpochSec", session.expiresAtEpochSec)
            .put("signedInAtMs", session.signedInAtMs)
            .toString()

        internal fun decodeJson(raw: String): GoogleAccountSession? = runCatching {
            val json = JSONObject(raw)
            val subject = json.optString("subject").trim()
            val email = json.optString("email").trim()
            val idToken = json.optString("idToken").trim()
            if (subject.isEmpty() || email.isEmpty() || idToken.isEmpty()) return null
            GoogleAccountSession(
                subject = subject,
                email = email,
                displayName = json.optString("displayName").takeIf(String::isNotBlank),
                photoUrl = json.optString("photoUrl").takeIf(String::isNotBlank),
                idToken = idToken,
                issuedAtEpochSec = json.optLong("issuedAtEpochSec", 0L),
                expiresAtEpochSec = json.optLong("expiresAtEpochSec", 0L),
                signedInAtMs = json.optLong("signedInAtMs", 0L),
            )
        }.getOrNull()
    }
}

/**
 * Android Keystore-backed encrypted persistence for the signed-in Google Identity session
 * obtained via Credential Manager. Kept strictly separate from YouTube Music web cookies.
 */
object GoogleAccountStore {
    private var app: Context? = null
    private val mutableSession = MutableStateFlow<GoogleAccountSession?>(null)
    val session: StateFlow<GoogleAccountSession?> = mutableSession.asStateFlow()

    val signedIn: Boolean get() = mutableSession.value != null
    val hasPreviouslyAuthorized: Boolean
        get() = preferences?.getBoolean(KEY_PREVIOUSLY_AUTHORIZED, false) == true

    fun currentSession(): GoogleAccountSession? = mutableSession.value

    fun hasValidSession(nowEpochSec: Long = System.currentTimeMillis() / 1000L): Boolean =
        mutableSession.value?.let { !it.isCredentialExpired(nowEpochSec) } == true

    fun init(context: Context) {
        if (app != null) return
        app = context.applicationContext
        mutableSession.value = runCatching { load() }.getOrNull()
    }

    internal fun save(session: GoogleAccountSession) {
        write(session)
        preferences?.edit { putBoolean(KEY_PREVIOUSLY_AUTHORIZED, true) }
        mutableSession.value = session
    }

    fun clear() {
        mutableSession.value = null
        preferences?.edit {
            remove(KEY_ENCRYPTED_SESSION)
            putBoolean(KEY_PREVIOUSLY_AUTHORIZED, false)
        }
        runCatching { keyStore().deleteEntry(KEY_ALIAS) }
    }

    private val preferences get() = app?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun load(): GoogleAccountSession? {
        val blob = preferences?.getString(KEY_ENCRYPTED_SESSION, null) ?: return null
        val key = keyStore().getKey(KEY_ALIAS, null) as? SecretKey ?: return null
        val bytes = Base64.decode(blob, Base64.NO_WRAP)
        if (bytes.size <= IV_SIZE) return null
        val clear = Cipher.getInstance(CIPHER).run {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes.copyOfRange(0, IV_SIZE)))
            doFinal(bytes, IV_SIZE, bytes.size - IV_SIZE)
        }
        val text = clear.decodeToString()
        clear.fill(0)
        return GoogleAccountSession.decodeJson(text)
    }

    private fun write(session: GoogleAccountSession) {
        val key = keyStore().getKey(KEY_ALIAS, null) as? SecretKey ?: KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore",
        ).apply {
            init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
        }.generateKey()

        val clear = GoogleAccountSession.encodeJson(session).encodeToByteArray()
        val blob = Cipher.getInstance(CIPHER).run {
            init(Cipher.ENCRYPT_MODE, key)
            check(iv.size == IV_SIZE)
            try {
                iv + doFinal(clear)
            } finally {
                clear.fill(0)
            }
        }
        preferences?.edit {
            putString(KEY_ENCRYPTED_SESSION, Base64.encodeToString(blob, Base64.NO_WRAP))
        }
    }

    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private const val PREFS_NAME = "google_identity_account"
    private const val KEY_ALIAS = "spotifeur-google-identity"
    private const val KEY_ENCRYPTED_SESSION = "session_blob"
    private const val KEY_PREVIOUSLY_AUTHORIZED = "previously_authorized"
    private const val CIPHER = "AES/GCM/NoPadding"
    private const val IV_SIZE = 12
}
