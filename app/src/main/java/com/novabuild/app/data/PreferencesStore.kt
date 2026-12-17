package com.novabuild.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.novabuild.app.model.AppLanguage
import com.novabuild.app.model.BorderPreset
import com.novabuild.app.model.BuildSettings
import com.novabuild.app.model.GitHubUser
import com.novabuild.app.model.NetlifyUser
import com.novabuild.app.model.NotificationSettings
import com.novabuild.app.model.ThemeMode
import com.novabuild.app.model.ThemeSettings
import com.novabuild.app.security.CryptoManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.novaPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "nova_build_prefs")

class PreferencesStore(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val BORDER_PRESET = stringPreferencesKey("border_preset")
        val CUSTOM_COLOR = longPreferencesKey("custom_color")
        val GLOW_INTENSITY = floatPreferencesKey("glow_intensity")
        val BORDER_OPACITY = floatPreferencesKey("border_opacity")
        val SHADOW_STRENGTH = floatPreferencesKey("shadow_strength")
        val GLOW_ENABLED = booleanPreferencesKey("glow_enabled")
        val FONT_SCALE = floatPreferencesKey("font_scale")

        val FLUTTER_CHANNEL = stringPreferencesKey("flutter_channel")
        val GRADLE_TASK = stringPreferencesKey("gradle_task")
        val JDK_VERSION = stringPreferencesKey("jdk_version")
        val CREATE_RELEASE_DEFAULT = booleanPreferencesKey("create_release_default")
        val AUTO_GENERATE_WORKFLOW = booleanPreferencesKey("auto_generate_workflow")
        val RELEASE_RETENTION = intPreferencesKey("release_retention")
        val SKIP_SENSITIVE = booleanPreferencesKey("skip_sensitive")
        val RUN_FLUTTER_TESTS = booleanPreferencesKey("run_flutter_tests")

        val NOTIF_ENABLED = booleanPreferencesKey("notif_enabled")
        val NOTIF_BUILD_STARTED = booleanPreferencesKey("notif_build_started")
        val NOTIF_BUILD_SUCCESS = booleanPreferencesKey("notif_build_success")
        val NOTIF_BUILD_FAILURE = booleanPreferencesKey("notif_build_failure")
        val NOTIF_NETLIFY = booleanPreferencesKey("notif_netlify")

        val ENCRYPTED_GH_TOKEN = stringPreferencesKey("enc_gh_token")
        val GH_USER_JSON = stringPreferencesKey("gh_user_json")
        val ENCRYPTED_NETLIFY_TOKEN = stringPreferencesKey("enc_netlify_token")
        val NETLIFY_USER_JSON = stringPreferencesKey("netlify_user_json")

        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_PIN_HASH = stringPreferencesKey("app_lock_pin_hash")
    }

    val languageFlow: Flow<AppLanguage> = context.novaPrefsDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[Keys.LANGUAGE])
    }

    val themeSettingsFlow: Flow<ThemeSettings> = context.novaPrefsDataStore.data.map { prefs ->
        ThemeSettings(
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            borderPreset = BorderPreset.fromKey(prefs[Keys.BORDER_PRESET]),
            customColorArgb = prefs[Keys.CUSTOM_COLOR] ?: 0xFFF59E0B,
            glowIntensity = prefs[Keys.GLOW_INTENSITY] ?: 0.78f,
            borderOpacity = prefs[Keys.BORDER_OPACITY] ?: 0.88f,
            shadowStrength = prefs[Keys.SHADOW_STRENGTH] ?: 0.70f,
            glowEnabled = prefs[Keys.GLOW_ENABLED] ?: true,
            fontScale = prefs[Keys.FONT_SCALE] ?: 1.0f
        )
    }

    val buildSettingsFlow: Flow<BuildSettings> = context.novaPrefsDataStore.data.map { prefs ->
        BuildSettings(
            flutterChannel = prefs[Keys.FLUTTER_CHANNEL] ?: "stable",
            gradleTask = prefs[Keys.GRADLE_TASK] ?: "assembleRelease",
            jdkVersion = prefs[Keys.JDK_VERSION] ?: "17",
            createReleaseByDefault = prefs[Keys.CREATE_RELEASE_DEFAULT] ?: true,
            autoGenerateWorkflow = prefs[Keys.AUTO_GENERATE_WORKFLOW] ?: true,
            releaseRetentionCount = prefs[Keys.RELEASE_RETENTION] ?: 10,
            skipSensitiveFiles = prefs[Keys.SKIP_SENSITIVE] ?: true,
            runFlutterTests = prefs[Keys.RUN_FLUTTER_TESTS] ?: false
        )
    }

    val notificationSettingsFlow: Flow<NotificationSettings> = context.novaPrefsDataStore.data.map { prefs ->
        NotificationSettings(
            enabled = prefs[Keys.NOTIF_ENABLED] ?: true,
            buildStarted = prefs[Keys.NOTIF_BUILD_STARTED] ?: true,
            buildSuccess = prefs[Keys.NOTIF_BUILD_SUCCESS] ?: true,
            buildFailure = prefs[Keys.NOTIF_BUILD_FAILURE] ?: true,
            netlifyDeploy = prefs[Keys.NOTIF_NETLIFY] ?: true
        )
    }

    val gitHubUserFlow: Flow<GitHubUser?> = context.novaPrefsDataStore.data.map { prefs ->
        val raw = prefs[Keys.GH_USER_JSON] ?: return@map null
        val encToken = prefs[Keys.ENCRYPTED_GH_TOKEN] ?: return@map null
        if (encToken.isBlank()) return@map null
        parseGitHubUser(raw)
    }

    val netlifyUserFlow: Flow<NetlifyUser?> = context.novaPrefsDataStore.data.map { prefs ->
        val raw = prefs[Keys.NETLIFY_USER_JSON] ?: return@map null
        val encToken = prefs[Keys.ENCRYPTED_NETLIFY_TOKEN] ?: return@map null
        if (encToken.isBlank()) return@map null
        parseNetlifyUser(raw)
    }

    val appLockEnabledFlow: Flow<Boolean> = context.novaPrefsDataStore.data.map { prefs ->
        (prefs[Keys.APP_LOCK_ENABLED] ?: false) && !(prefs[Keys.APP_LOCK_PIN_HASH].isNullOrBlank())
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.novaPrefsDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun saveThemeSettings(settings: ThemeSettings) {
        context.novaPrefsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = settings.themeMode.key
            prefs[Keys.BORDER_PRESET] = settings.borderPreset.key
            prefs[Keys.CUSTOM_COLOR] = settings.customColorArgb
            prefs[Keys.GLOW_INTENSITY] = settings.glowIntensity
            prefs[Keys.BORDER_OPACITY] = settings.borderOpacity
            prefs[Keys.SHADOW_STRENGTH] = settings.shadowStrength
            prefs[Keys.GLOW_ENABLED] = settings.glowEnabled
            prefs[Keys.FONT_SCALE] = settings.fontScale
        }
    }

    suspend fun saveBuildSettings(settings: BuildSettings) {
        context.novaPrefsDataStore.edit { prefs ->
            prefs[Keys.FLUTTER_CHANNEL] = settings.flutterChannel
            prefs[Keys.GRADLE_TASK] = settings.gradleTask
            prefs[Keys.JDK_VERSION] = settings.jdkVersion
            prefs[Keys.CREATE_RELEASE_DEFAULT] = settings.createReleaseByDefault
            prefs[Keys.AUTO_GENERATE_WORKFLOW] = settings.autoGenerateWorkflow
            prefs[Keys.RELEASE_RETENTION] = settings.releaseRetentionCount
            prefs[Keys.SKIP_SENSITIVE] = settings.skipSensitiveFiles
            prefs[Keys.RUN_FLUTTER_TESTS] = settings.runFlutterTests
        }
    }

    suspend fun saveNotificationSettings(settings: NotificationSettings) {
        context.novaPrefsDataStore.edit { prefs ->
            prefs[Keys.NOTIF_ENABLED] = settings.enabled
            prefs[Keys.NOTIF_BUILD_STARTED] = settings.buildStarted
            prefs[Keys.NOTIF_BUILD_SUCCESS] = settings.buildSuccess
            prefs[Keys.NOTIF_BUILD_FAILURE] = settings.buildFailure
            prefs[Keys.NOTIF_NETLIFY] = settings.netlifyDeploy
        }
    }

    suspend fun saveGitHubSession(token: String, user: GitHubUser) {
        val encrypted = CryptoManager.encrypt(token)
        context.novaPrefsDataStore.edit { prefs ->
            prefs[Keys.ENCRYPTED_GH_TOKEN] = encrypted
            prefs[Keys.GH_USER_JSON] = serializeGitHubUser(user)
        }
    }

    suspend fun getGitHubToken(): String {
        val enc = context.novaPrefsDataStore.data.first()[Keys.ENCRYPTED_GH_TOKEN].orEmpty()
        return CryptoManager.decrypt(enc)
    }

    suspend fun clearGitHubSession() {
        context.novaPrefsDataStore.edit { prefs ->
            prefs.remove(Keys.ENCRYPTED_GH_TOKEN)
            prefs.remove(Keys.GH_USER_JSON)
        }
    }

    suspend fun saveNetlifySession(token: String, user: NetlifyUser) {
        val encrypted = CryptoManager.encrypt(token)
        context.novaPrefsDataStore.edit { prefs ->
            prefs[Keys.ENCRYPTED_NETLIFY_TOKEN] = encrypted
            prefs[Keys.NETLIFY_USER_JSON] = serializeNetlifyUser(user)
        }
    }

    suspend fun getNetlifyToken(): String {
        val enc = context.novaPrefsDataStore.data.first()[Keys.ENCRYPTED_NETLIFY_TOKEN].orEmpty()
        return CryptoManager.decrypt(enc)
    }

    suspend fun clearNetlifySession() {
        context.novaPrefsDataStore.edit { prefs ->
            prefs.remove(Keys.ENCRYPTED_NETLIFY_TOKEN)
            prefs.remove(Keys.NETLIFY_USER_JSON)
        }
    }

    suspend fun setAppLockPin(pin: String?) {
        context.novaPrefsDataStore.edit { prefs ->
            if (pin.isNullOrBlank()) {
                prefs[Keys.APP_LOCK_ENABLED] = false
                prefs.remove(Keys.APP_LOCK_PIN_HASH)
            } else {
                prefs[Keys.APP_LOCK_ENABLED] = true
                prefs[Keys.APP_LOCK_PIN_HASH] = CryptoManager.sha256Hex(pin)
            }
        }
    }

    suspend fun verifyAppLockPin(pin: String): Boolean {
        val savedHash = context.novaPrefsDataStore.data.first()[Keys.APP_LOCK_PIN_HASH].orEmpty()
        return savedHash.isNotEmpty() && savedHash == CryptoManager.sha256Hex(pin)
    }

    suspend fun exportSettingsJson(): JSONObject {
        val prefs = context.novaPrefsDataStore.data.first()
        return JSONObject().apply {
            put("language", prefs[Keys.LANGUAGE] ?: AppLanguage.ARABIC.code)
            put("themeMode", prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.key)
            put("borderPreset", prefs[Keys.BORDER_PRESET] ?: BorderPreset.GOLD.key)
            put("customColorArgb", prefs[Keys.CUSTOM_COLOR] ?: 0xFFF59E0B)
            put("glowIntensity", (prefs[Keys.GLOW_INTENSITY] ?: 0.78f).toDouble())
            put("borderOpacity", (prefs[Keys.BORDER_OPACITY] ?: 0.88f).toDouble())
            put("shadowStrength", (prefs[Keys.SHADOW_STRENGTH] ?: 0.70f).toDouble())
            put("glowEnabled", prefs[Keys.GLOW_ENABLED] ?: true)
            put("fontScale", (prefs[Keys.FONT_SCALE] ?: 1.0f).toDouble())
            put("flutterChannel", prefs[Keys.FLUTTER_CHANNEL] ?: "stable")
            put("gradleTask", prefs[Keys.GRADLE_TASK] ?: "assembleRelease")
            put("jdkVersion", prefs[Keys.JDK_VERSION] ?: "17")
            put("createReleaseByDefault", prefs[Keys.CREATE_RELEASE_DEFAULT] ?: true)
            put("autoGenerateWorkflow", prefs[Keys.AUTO_GENERATE_WORKFLOW] ?: true)
            put("releaseRetentionCount", prefs[Keys.RELEASE_RETENTION] ?: 10)
            put("skipSensitiveFiles", prefs[Keys.SKIP_SENSITIVE] ?: true)
            put("runFlutterTests", prefs[Keys.RUN_FLUTTER_TESTS] ?: false)
            put("notifEnabled", prefs[Keys.NOTIF_ENABLED] ?: true)
            put("notifBuildStarted", prefs[Keys.NOTIF_BUILD_STARTED] ?: true)
            put("notifBuildSuccess", prefs[Keys.NOTIF_BUILD_SUCCESS] ?: true)
            put("notifBuildFailure", prefs[Keys.NOTIF_BUILD_FAILURE] ?: true)
            put("notifNetlify", prefs[Keys.NOTIF_NETLIFY] ?: true)
        }
    }

    suspend fun importSettingsJson(obj: JSONObject) {
        context.novaPrefsDataStore.edit { prefs ->
            obj.optString("language").takeIf { it.isNotBlank() }?.let { prefs[Keys.LANGUAGE] = it }
            obj.optString("themeMode").takeIf { it.isNotBlank() }?.let { prefs[Keys.THEME_MODE] = it }
            obj.optString("borderPreset").takeIf { it.isNotBlank() }?.let { prefs[Keys.BORDER_PRESET] = it }
            if (obj.has("customColorArgb")) prefs[Keys.CUSTOM_COLOR] = obj.optLong("customColorArgb", 0xFFF59E0B)
            if (obj.has("glowIntensity")) prefs[Keys.GLOW_INTENSITY] = obj.optDouble("glowIntensity", 0.78).toFloat()
            if (obj.has("borderOpacity")) prefs[Keys.BORDER_OPACITY] = obj.optDouble("borderOpacity", 0.88).toFloat()
            if (obj.has("shadowStrength")) prefs[Keys.SHADOW_STRENGTH] = obj.optDouble("shadowStrength", 0.70).toFloat()
            if (obj.has("glowEnabled")) prefs[Keys.GLOW_ENABLED] = obj.optBoolean("glowEnabled", true)
            if (obj.has("fontScale")) prefs[Keys.FONT_SCALE] = obj.optDouble("fontScale", 1.0).toFloat()
            obj.optString("flutterChannel").takeIf { it.isNotBlank() }?.let { prefs[Keys.FLUTTER_CHANNEL] = it }
            obj.optString("gradleTask").takeIf { it.isNotBlank() }?.let { prefs[Keys.GRADLE_TASK] = it }
            obj.optString("jdkVersion").takeIf { it.isNotBlank() }?.let { prefs[Keys.JDK_VERSION] = it }
            if (obj.has("createReleaseByDefault")) prefs[Keys.CREATE_RELEASE_DEFAULT] = obj.optBoolean("createReleaseByDefault", true)
            if (obj.has("autoGenerateWorkflow")) prefs[Keys.AUTO_GENERATE_WORKFLOW] = obj.optBoolean("autoGenerateWorkflow", true)
            if (obj.has("releaseRetentionCount")) prefs[Keys.RELEASE_RETENTION] = obj.optInt("releaseRetentionCount", 10)
            if (obj.has("skipSensitiveFiles")) prefs[Keys.SKIP_SENSITIVE] = obj.optBoolean("skipSensitiveFiles", true)
            if (obj.has("runFlutterTests")) prefs[Keys.RUN_FLUTTER_TESTS] = obj.optBoolean("runFlutterTests", false)
            if (obj.has("notifEnabled")) prefs[Keys.NOTIF_ENABLED] = obj.optBoolean("notifEnabled", true)
            if (obj.has("notifBuildStarted")) prefs[Keys.NOTIF_BUILD_STARTED] = obj.optBoolean("notifBuildStarted", true)
            if (obj.has("notifBuildSuccess")) prefs[Keys.NOTIF_BUILD_SUCCESS] = obj.optBoolean("notifBuildSuccess", true)
            if (obj.has("notifBuildFailure")) prefs[Keys.NOTIF_BUILD_FAILURE] = obj.optBoolean("notifBuildFailure", true)
            if (obj.has("notifNetlify")) prefs[Keys.NOTIF_NETLIFY] = obj.optBoolean("notifNetlify", true)
        }
    }

    private fun serializeGitHubUser(user: GitHubUser): String = JSONObject().apply {
        put("login", user.login)
        put("name", user.name)
        put("avatarUrl", user.avatarUrl)
        put("email", user.email)
        put("htmlUrl", user.htmlUrl)
        put("tokenType", user.tokenType)
        put("scopes", JSONArray(user.scopes))
        put("hasRepoScope", user.hasRepoScope)
        put("hasWorkflowScope", user.hasWorkflowScope)
    }.toString()

    private fun parseGitHubUser(raw: String): GitHubUser? = try {
        val obj = JSONObject(raw)
        val scopesArr = obj.optJSONArray("scopes") ?: JSONArray()
        val scopes = List(scopesArr.length()) { scopesArr.optString(it) }.filter { it.isNotBlank() }
        GitHubUser(
            login = obj.optString("login"),
            name = obj.optString("name"),
            avatarUrl = obj.optString("avatarUrl"),
            email = obj.optString("email"),
            htmlUrl = obj.optString("htmlUrl"),
            tokenType = obj.optString("tokenType", "PAT"),
            scopes = scopes,
            hasRepoScope = obj.optBoolean("hasRepoScope", false),
            hasWorkflowScope = obj.optBoolean("hasWorkflowScope", false)
        )
    } catch (_: Exception) {
        null
    }

    private fun serializeNetlifyUser(user: NetlifyUser): String = JSONObject().apply {
        put("id", user.id)
        put("fullName", user.fullName)
        put("email", user.email)
        put("avatarUrl", user.avatarUrl)
    }.toString()

    private fun parseNetlifyUser(raw: String): NetlifyUser? = try {
        val obj = JSONObject(raw)
        NetlifyUser(
            id = obj.optString("id"),
            fullName = obj.optString("fullName"),
            email = obj.optString("email"),
            avatarUrl = obj.optString("avatarUrl")
        )
    } catch (_: Exception) {
        null
    }
}
