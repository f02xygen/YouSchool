package org.youschool.app.core.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom

enum class EschoolClientProfile(val title: String, val subtitle: String, val cliType: String) {
    ANDROID_APP(
        title = "Мобильное приложение Android",
        subtitle = "cliType: android · Pixel 8 (Android 14)",
        cliType = "android"
    ),
    WEB_CLIENT(
        title = "Веб-клиент (браузер)",
        subtitle = "cliType: web · Chrome Mobile (Android 14)",
        cliType = "web"
    )
}

sealed interface AuthPauseState {
    data object CaptchaRequired : AuthPauseState
    data object TemporarilyLocked : AuthPauseState
    data class CredentialsInvalid(val message: String) : AuthPauseState
}

class AuthManager internal constructor(private val prefs: SharedPreferences) {

    constructor(context: Context) : this(createPreferences(context))

    private val _clientProfile = MutableStateFlow(loadClientProfile())
    val clientProfile: StateFlow<EschoolClientProfile> = _clientProfile.asStateFlow()

    private val _wasAutoFallbackToWeb = MutableStateFlow(prefs.getBoolean(KEY_AUTO_FALLBACK_WEB, false))
    val wasAutoFallbackToWeb: StateFlow<Boolean> = _wasAutoFallbackToWeb.asStateFlow()

    private val _authPauseState = MutableStateFlow(loadAuthPauseState())
    val authPauseState: StateFlow<AuthPauseState?> = _authPauseState.asStateFlow()

    private val _deviceIdPreview = MutableStateFlow(maskDeviceId(getOrCreateDeviceId()))
    val deviceIdPreview: StateFlow<String> = _deviceIdPreview.asStateFlow()

    fun saveCredentials(login: String, rawPassword: String) {
        val passwordHash = sha256(rawPassword)
        prefs.edit()
            .putString(KEY_LOGIN, login)
            .putString(KEY_PASSWORD_HASH, passwordHash)
            .putBoolean(KEY_HAS_CREDENTIALS, true)
            .apply()
    }

    fun getLogin(): String? = prefs.getString(KEY_LOGIN, null)
    fun getPasswordHash(): String? = prefs.getString(KEY_PASSWORD_HASH, null)
    fun hasCredentials(): Boolean = prefs.getBoolean(KEY_HAS_CREDENTIALS, false)

    fun saveSession(sessionId: String, route: String?) {
        prefs.edit()
            .putString(KEY_SESSION_ID, sessionId)
            .putString(KEY_ROUTE, route ?: "")
            .putLong(KEY_SESSION_TIME, System.currentTimeMillis())
            .apply()
    }

    fun updateSessionCookies(sessionId: String?, route: String?) {
        val cleanSession = sessionId?.takeIf { it.isNotBlank() }
        val cleanRoute = route?.takeIf { it.isNotBlank() }
        if (cleanSession == null && cleanRoute == null) return

        val currentSession = getSessionId()
        val currentRoute = getRoute()
        if ((cleanSession == null || cleanSession == currentSession) &&
            (cleanRoute == null || cleanRoute == currentRoute)
        ) {
            return
        }

        prefs.edit().apply {
            if (cleanSession != null) {
                putString(KEY_SESSION_ID, cleanSession)
                putLong(KEY_SESSION_TIME, System.currentTimeMillis())
            }
            if (cleanRoute != null) {
                putString(KEY_ROUTE, cleanRoute)
            }
        }.apply()
    }

    fun getSessionId(): String? = prefs.getString(KEY_SESSION_ID, null)
    fun getRoute(): String? = prefs.getString(KEY_ROUTE, null)
    fun getSessionTimestamp(): Long = prefs.getLong(KEY_SESSION_TIME, 0L)

    fun getOrCreateDeviceId(): String {
        val existing = prefs.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank() && existing.length == 32) {
            return existing
        }
        val created = generateRandomAlphanumeric(32)
        prefs.edit().putString(KEY_DEVICE_ID, created).apply()
        return created
    }

    fun getOrCreatePushToken(username: String): String {
        val normalized = username.trim().lowercase().ifBlank { "default" }
        val key = "$KEY_PUSH_TOKEN_PREFIX$normalized"
        val existing = prefs.getString(key, null)
        if (!existing.isNullOrBlank() && existing.length == 64) {
            return existing
        }
        val created = generateRandomAlphanumeric(64)
        prefs.edit().putString(key, created).apply()
        return created
    }

    fun regenerateDeviceIdentity() {
        val newDeviceId = generateRandomAlphanumeric(32)
        val editor = prefs.edit().putString(KEY_DEVICE_ID, newDeviceId)
        for (key in prefs.all.keys) {
            if (key.startsWith(KEY_PUSH_TOKEN_PREFIX)) {
                editor.remove(key)
            }
        }
        editor.apply()
        _deviceIdPreview.value = maskDeviceId(newDeviceId)
    }

    fun getClientProfile(): EschoolClientProfile = _clientProfile.value

    fun setClientProfile(profile: EschoolClientProfile, isAutoFallback: Boolean = false) {
        prefs.edit()
            .putString(KEY_CLIENT_PROFILE, profile.name)
            .putBoolean(KEY_AUTO_FALLBACK_WEB, isAutoFallback)
            .apply()
        _clientProfile.value = profile
        _wasAutoFallbackToWeb.value = isAutoFallback
    }

    fun getAuthPauseState(): AuthPauseState? = _authPauseState.value

    fun setAuthPauseState(state: AuthPauseState?) {
        if (state == null) {
            prefs.edit()
                .remove(KEY_PAUSE_TYPE)
                .remove(KEY_PAUSE_MESSAGE)
                .remove(KEY_PAUSE_NOTIFIED)
                .apply()
            _authPauseState.value = null
            return
        }

        val previous = _authPauseState.value
        val newType = when (state) {
            AuthPauseState.CaptchaRequired -> PAUSE_TYPE_CAPTCHA
            AuthPauseState.TemporarilyLocked -> PAUSE_TYPE_LOCKED
            is AuthPauseState.CredentialsInvalid -> PAUSE_TYPE_CREDENTIALS
        }
        val previousType = prefs.getString(KEY_PAUSE_TYPE, null)
        val resetNotified = (previous == null || previousType != newType)

        prefs.edit().apply {
            putString(KEY_PAUSE_TYPE, newType)
            if (state is AuthPauseState.CredentialsInvalid) {
                putString(KEY_PAUSE_MESSAGE, state.message)
            } else {
                remove(KEY_PAUSE_MESSAGE)
            }
            if (resetNotified) {
                putBoolean(KEY_PAUSE_NOTIFIED, false)
            }
        }.apply()

        _authPauseState.value = state
    }

    fun consumePauseNotificationPending(): Boolean {
        if (_authPauseState.value == null) return false
        if (prefs.getBoolean(KEY_PAUSE_NOTIFIED, false)) return false
        prefs.edit().putBoolean(KEY_PAUSE_NOTIFIED, true).apply()
        return true
    }

    fun saveUserInfo(userId: Long, prsId: Long, fullName: String, schoolName: String) {
        prefs.edit()
            .putLong(KEY_USER_ID, userId)
            .putLong(KEY_PRS_ID, prsId)
            .putString(KEY_FULL_NAME, fullName)
            .putString(KEY_SCHOOL_NAME, schoolName)
            .apply()
    }

    fun getUserId(): Long = prefs.getLong(KEY_USER_ID, -1L)
    fun getPrsId(): Long = prefs.getLong(KEY_PRS_ID, -1L)
    fun getFullName(): String = prefs.getString(KEY_FULL_NAME, "") ?: ""
    fun getSchoolName(): String = prefs.getString(KEY_SCHOOL_NAME, "") ?: ""

    fun clear() {
        prefs.edit()
            .remove(KEY_LOGIN)
            .remove(KEY_PASSWORD_HASH)
            .remove(KEY_HAS_CREDENTIALS)
            .remove(KEY_SESSION_ID)
            .remove(KEY_ROUTE)
            .remove(KEY_SESSION_TIME)
            .remove(KEY_USER_ID)
            .remove(KEY_PRS_ID)
            .remove(KEY_FULL_NAME)
            .remove(KEY_SCHOOL_NAME)
            .remove(KEY_PAUSE_TYPE)
            .remove(KEY_PAUSE_MESSAGE)
            .remove(KEY_PAUSE_NOTIFIED)
            .remove(KEY_AUTO_FALLBACK_WEB)
            .apply()
        _authPauseState.value = null
        _wasAutoFallbackToWeb.value = false
    }

    private fun loadClientProfile(): EschoolClientProfile {
        val raw = prefs.getString(KEY_CLIENT_PROFILE, EschoolClientProfile.ANDROID_APP.name)
        return try {
            EschoolClientProfile.valueOf(raw ?: EschoolClientProfile.ANDROID_APP.name)
        } catch (_: Exception) {
            EschoolClientProfile.ANDROID_APP
        }
    }

    private fun loadAuthPauseState(): AuthPauseState? {
        return when (prefs.getString(KEY_PAUSE_TYPE, null)) {
            PAUSE_TYPE_CAPTCHA -> AuthPauseState.CaptchaRequired
            PAUSE_TYPE_LOCKED -> AuthPauseState.TemporarilyLocked
            PAUSE_TYPE_CREDENTIALS -> AuthPauseState.CredentialsInvalid(
                prefs.getString(KEY_PAUSE_MESSAGE, "Неверный логин или пароль") ?: "Неверный логин или пароль"
            )
            else -> null
        }
    }

    companion object {
        private const val KEY_LOGIN = "key_login"
        private const val KEY_PASSWORD_HASH = "key_password_hash"
        private const val KEY_HAS_CREDENTIALS = "key_has_credentials"
        private const val KEY_SESSION_ID = "key_session_id"
        private const val KEY_ROUTE = "key_route"
        private const val KEY_SESSION_TIME = "key_session_time"
        private const val KEY_USER_ID = "key_user_id"
        private const val KEY_PRS_ID = "key_prs_id"
        private const val KEY_FULL_NAME = "key_full_name"
        private const val KEY_SCHOOL_NAME = "key_school_name"
        private const val KEY_DEVICE_ID = "key_device_id"
        private const val KEY_PUSH_TOKEN_PREFIX = "key_push_token_"
        private const val KEY_CLIENT_PROFILE = "key_client_profile"
        private const val KEY_AUTO_FALLBACK_WEB = "key_auto_fallback_web"
        private const val KEY_PAUSE_TYPE = "key_pause_type"
        private const val KEY_PAUSE_MESSAGE = "key_pause_message"
        private const val KEY_PAUSE_NOTIFIED = "key_pause_notified"

        private const val PAUSE_TYPE_CAPTCHA = "CAPTCHA"
        private const val PAUSE_TYPE_LOCKED = "LOCKED"
        private const val PAUSE_TYPE_CREDENTIALS = "CREDENTIALS"

        private val secureRandom = SecureRandom()
        private const val ALPHANUM = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"

        fun generateRandomAlphanumeric(length: Int): String {
            return buildString(length) {
                repeat(length) {
                    append(ALPHANUM[secureRandom.nextInt(ALPHANUM.length)])
                }
            }
        }

        fun maskDeviceId(deviceId: String): String {
            if (deviceId.length <= 8) return deviceId
            return "${deviceId.take(4)}••••••${deviceId.takeLast(4)}"
        }

        fun sha256(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }

        private fun createPreferences(context: Context): SharedPreferences {
            return try {
                val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
                EncryptedSharedPreferences.create(
                    "youschool_secure_auth",
                    masterKeyAlias,
                    context,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
            } catch (e: Exception) {
                context.getSharedPreferences("youschool_auth_fallback", Context.MODE_PRIVATE)
            }
        }
    }
}
