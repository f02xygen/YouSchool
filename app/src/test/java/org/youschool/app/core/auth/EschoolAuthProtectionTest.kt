package org.youschool.app.core.auth

import android.content.SharedPreferences
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.youschool.app.core.network.EschoolApiClient

class EschoolAuthProtectionTest {

    private class InMemorySharedPreferences : SharedPreferences {
        private val data = mutableMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = data.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? = (data[key] as? String) ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            @Suppress("UNCHECKED_CAST")
            ((data[key] as? Set<String>)?.toMutableSet() ?: defValues)
        override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)

        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = mutableMapOf<String, Any?>()
            private val removals = mutableSetOf<String>()
            private var clearAll = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = values?.toSet()
            }
            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun remove(key: String?): SharedPreferences.Editor = apply {
                if (key != null) removals.add(key)
            }
            override fun clear(): SharedPreferences.Editor = apply { clearAll = true }
            override fun commit(): Boolean {
                apply()
                return true
            }
            override fun apply() {
                if (clearAll) data.clear()
                removals.forEach { data.remove(it) }
                pending.forEach { (k, v) -> if (v == null) data.remove(k) else data[k] = v }
            }
        }

        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    }

    @Test
    fun deviceIdAndPushTokenPersistAcrossCallsAndRegenerateCleanly() {
        val manager = AuthManager(InMemorySharedPreferences())
        val firstDeviceId = manager.getOrCreateDeviceId()
        val secondDeviceId = manager.getOrCreateDeviceId()
        assertEquals(32, firstDeviceId.length)
        assertEquals(firstDeviceId, secondDeviceId)

        val tokenA1 = manager.getOrCreatePushToken("UserOne")
        val tokenA2 = manager.getOrCreatePushToken(" userone ")
        val tokenB = manager.getOrCreatePushToken("UserTwo")
        assertEquals(64, tokenA1.length)
        assertEquals(tokenA1, tokenA2)
        assertNotEquals(tokenA1, tokenB)

        manager.regenerateDeviceIdentity()
        val regeneratedId = manager.getOrCreateDeviceId()
        val regeneratedTokenA = manager.getOrCreatePushToken("UserOne")
        assertNotEquals(firstDeviceId, regeneratedId)
        assertNotEquals(tokenA1, regeneratedTokenA)
    }

    @Test
    fun clientProfileDefaultsToAndroidAndBuildsConsistentDevicePayload() {
        val manager = AuthManager(InMemorySharedPreferences())
        assertEquals(EschoolClientProfile.ANDROID_APP, manager.getClientProfile())

        val androidJson = Json.parseToJsonElement(
            EschoolApiClient.buildDeviceJson(EschoolClientProfile.ANDROID_APP, "dev123", "push456")
        ).jsonObject
        assertEquals("android", androidJson["cliType"]?.jsonPrimitive?.content)
        assertEquals("Google", androidJson["deviceName"]?.jsonPrimitive?.content)
        assertEquals("Pixel 8", androidJson["deviceModel"]?.jsonPrimitive?.content)
        assertEquals("14", androidJson["cliOsVer"]?.jsonPrimitive?.content)

        val webJson = Json.parseToJsonElement(
            EschoolApiClient.buildDeviceJson(EschoolClientProfile.WEB_CLIENT, "dev123", "push456")
        ).jsonObject
        assertEquals("web", webJson["cliType"]?.jsonPrimitive?.content)
        assertEquals("Chrome", webJson["deviceName"]?.jsonPrimitive?.content)
    }

    @Test
    fun pauseNotificationFiresOncePerEpisodeAndResetsAfterRecovery() {
        val manager = AuthManager(InMemorySharedPreferences())
        assertNull(manager.getAuthPauseState())
        assertFalse(manager.consumePauseNotificationPending())

        manager.setAuthPauseState(AuthPauseState.CaptchaRequired)
        assertTrue(manager.consumePauseNotificationPending())
        assertFalse(manager.consumePauseNotificationPending())

        // Changing pause reason (e.g. Captcha -> TemporarilyLocked) triggers a fresh one-shot alert
        manager.setAuthPauseState(AuthPauseState.TemporarilyLocked)
        assertTrue(manager.consumePauseNotificationPending())
        assertFalse(manager.consumePauseNotificationPending())

        // Clearing pause resets everything
        manager.setAuthPauseState(null)
        assertNull(manager.getAuthPauseState())
        assertFalse(manager.consumePauseNotificationPending())
    }

    @Test
    fun loginFailureClassificationAndCookieParsing() {
        assertEquals(AuthPauseState.CaptchaRequired, EschoolApiClient.classifyLoginFailure("3"))
        assertEquals(AuthPauseState.TemporarilyLocked, EschoolApiClient.classifyLoginFailure("4"))
        assertTrue(EschoolApiClient.classifyLoginFailure("1") is AuthPauseState.CredentialsInvalid)
        assertNull(EschoolApiClient.classifyLoginFailure("5"))

        val (session, route) = EschoolApiClient.extractSessionCookies(
            listOf(
                "JSESSIONID=ABC123XYZ; Path=/ec-server; HttpOnly",
                "route=node42; Path=/ec-server"
            )
        )
        assertEquals("ABC123XYZ", session)
        assertEquals("node42", route)
    }
}
