package vn.paymentalert.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import vn.paymentalert.engine.model.EntitlementSnapshot
import vn.paymentalert.engine.model.EntitlementState
import vn.paymentalert.engine.speech.AnnouncementFormatter
import vn.paymentalert.engine.speech.SpeechTemplateValidator

private val Context.appPreferencesDataStore by preferencesDataStore(name = "paymentalert_prefs")

data class AppPreferences(
    val onboardingCompleted: Boolean = false,
    val setupByAccount: Map<String, SetupStep> = emptyMap(),
    val notificationConsentUids: Set<String> = emptySet(),
    val enabledBankIds: Set<String> = emptySet(),
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val announcementTemplate: String = AnnouncementFormatter.DEFAULT_TEMPLATE,
    val privacyModeEnabled: Boolean = false,
    val darkThemeEnabled: Boolean = false,
    val announcementsPaused: Boolean = false,
    val announcementsPausedByUid: Map<String, Boolean> = emptyMap(),
    val entitlement: EntitlementSnapshot = EntitlementSnapshot(
        state = EntitlementState.TRIAL_ELIGIBLE,
        validUntilUtcMs = null,
        lastSyncedAtUtcMs = null,
    ),
    val entitlementOwnerUid: String? = null,
    val qrLabel: String = "",
    val qrAccountHint: String = "",
) {
    fun notificationConsentFor(uid: String?): Boolean = uid != null && uid in notificationConsentUids

    fun announcementsPausedFor(uid: String?): Boolean = announcementsPausedByUid[uid] ?: announcementsPaused

    fun entitlementFor(uid: String?): EntitlementSnapshot =
        if (uid != null && uid == entitlementOwnerUid) entitlement
        else EntitlementSnapshot(EntitlementState.ENTITLEMENT_UNKNOWN, null, null)
}

class PreferencesRepository(private val context: Context) {
    private object Keys {
        const val SETUP_PREFIX = "setup_step_"
        fun setupStep(uid: String) = stringPreferencesKey("$SETUP_PREFIX$uid")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val LEGACY_NOTIFICATION_CONSENT = booleanPreferencesKey("notification_consent_granted")
        val NOTIFICATION_CONSENT_UIDS = stringSetPreferencesKey("notification_consent_uids")
        val ENABLED_BANKS = stringSetPreferencesKey("enabled_bank_ids")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val ANNOUNCEMENT_TEMPLATE = stringPreferencesKey("announcement_template")
        val PRIVACY_MODE = booleanPreferencesKey("privacy_mode_enabled")
        val DARK_THEME = booleanPreferencesKey("dark_theme_enabled")
        val ANNOUNCEMENTS_PAUSED = booleanPreferencesKey("announcements_paused")
        const val PAUSE_PREFIX = "announcements_paused_uid_"
        val ENTITLEMENT_OWNER = stringPreferencesKey("entitlement_owner_uid")
        val ENTITLEMENT_STATE = stringPreferencesKey("entitlement_state")
        val ENTITLEMENT_VALID_UNTIL = longPreferencesKey("entitlement_valid_until")
        val ENTITLEMENT_TRIAL_STARTED_AT = longPreferencesKey("entitlement_trial_started_at")
        val ENTITLEMENT_SUBSCRIPTION_STARTED_AT = longPreferencesKey("entitlement_subscription_started_at")
        val ENTITLEMENT_LAST_SYNCED = longPreferencesKey("entitlement_last_synced")
        val ENTITLEMENT_MAX_TTL = longPreferencesKey("entitlement_max_ttl")
        val ENTITLEMENT_REVISION = longPreferencesKey("entitlement_revision")
        val ENTITLEMENT_REQUEST_ELAPSED = longPreferencesKey("entitlement_request_elapsed")
        val ENTITLEMENT_BOOT_COUNT = longPreferencesKey("entitlement_boot_count")
        val ENTITLEMENT_SESSION = stringPreferencesKey("entitlement_session")
        val QR_LABEL = stringPreferencesKey("qr_label")
        val QR_ACCOUNT_HINT = stringPreferencesKey("qr_account_hint")
    }

    val preferencesFlow: Flow<AppPreferences> = context.appPreferencesDataStore.data.map { prefs ->
        val stateName = prefs[Keys.ENTITLEMENT_STATE] ?: EntitlementState.TRIAL_ELIGIBLE.name
        val parsedState = runCatching { EntitlementState.valueOf(stateName) }
            .getOrDefault(EntitlementState.ENTITLEMENT_UNKNOWN)
        AppPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            setupByAccount = prefs.asMap().mapNotNull { (key, value) ->
                if (!key.name.startsWith(Keys.SETUP_PREFIX) || value !is String) return@mapNotNull null
                SetupStep.entries.firstOrNull { it.name == value }?.let { key.name.removePrefix(Keys.SETUP_PREFIX) to it }
            }.toMap(),
            notificationConsentUids = prefs[Keys.NOTIFICATION_CONSENT_UIDS].orEmpty(),
            enabledBankIds = prefs[Keys.ENABLED_BANKS] ?: emptySet(),
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.6f, 1.8f),
            speechPitch = (prefs[Keys.SPEECH_PITCH] ?: 1.0f).coerceIn(0.7f, 1.5f),
            announcementTemplate = SpeechTemplateValidator.safeStored(prefs[Keys.ANNOUNCEMENT_TEMPLATE].orEmpty()),
            privacyModeEnabled = prefs[Keys.PRIVACY_MODE] ?: false,
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: false,
            announcementsPaused = prefs[Keys.ANNOUNCEMENTS_PAUSED] ?: false,
            announcementsPausedByUid = prefs.asMap().mapNotNull { (key, value) ->
                if (key.name.startsWith(Keys.PAUSE_PREFIX) && value is Boolean) {
                    key.name.removePrefix(Keys.PAUSE_PREFIX) to value
                } else null
            }.toMap(),
            entitlement = EntitlementSnapshot(
                state = parsedState,
                validUntilUtcMs = prefs[Keys.ENTITLEMENT_VALID_UNTIL],
                lastSyncedAtUtcMs = prefs[Keys.ENTITLEMENT_LAST_SYNCED],
                maxOfflineCacheTtlMs = prefs[Keys.ENTITLEMENT_MAX_TTL]
                    ?: EntitlementSnapshot.DEFAULT_MAX_OFFLINE_CACHE_TTL_MS,
                revision = prefs[Keys.ENTITLEMENT_REVISION],
                ownerUid = prefs[Keys.ENTITLEMENT_OWNER],
                requestElapsedMs = prefs[Keys.ENTITLEMENT_REQUEST_ELAPSED],
                bootCount = prefs[Keys.ENTITLEMENT_BOOT_COUNT]?.toInt(),
                cacheSessionKey = prefs[Keys.ENTITLEMENT_SESSION],
                trialStartedAtUtcMs = prefs[Keys.ENTITLEMENT_TRIAL_STARTED_AT],
                subscriptionStartedAtUtcMs = prefs[Keys.ENTITLEMENT_SUBSCRIPTION_STARTED_AT],
            ),
            entitlementOwnerUid = prefs[Keys.ENTITLEMENT_OWNER],
            qrLabel = prefs[Keys.QR_LABEL].orEmpty(),
            qrAccountHint = prefs[Keys.QR_ACCOUNT_HINT].orEmpty(),
        )
    }

    suspend fun advanceSetup(uid: String, expected: SetupStep) {
        context.appPreferencesDataStore.edit { prefs ->
            val key = Keys.setupStep(uid)
            if (prefs[key] == expected.name) prefs[key] = expected.next().name
        }
    }

    suspend fun setNotificationConsent(uid: String, granted: Boolean, startSetup: Boolean) {
        context.appPreferencesDataStore.edit { prefs ->
            val grantedUids = prefs[Keys.NOTIFICATION_CONSENT_UIDS].orEmpty()
            prefs[Keys.NOTIFICATION_CONSENT_UIDS] = if (granted) grantedUids + uid else grantedUids - uid
            prefs.remove(Keys.LEGACY_NOTIFICATION_CONSENT)
            if (startSetup) {
                prefs[Keys.ONBOARDING_COMPLETED] = true
                prefs[Keys.setupStep(uid)] = if (granted) SetupStep.TRIAL.name else SetupStep.COMPLETE.name
            }
        }
    }

    suspend fun toggleBank(bankId: String, enabled: Boolean) {
        context.appPreferencesDataStore.edit { prefs ->
            val current = prefs[Keys.ENABLED_BANKS]?.toMutableSet() ?: mutableSetOf()
            if (enabled) current.add(bankId) else current.remove(bankId)
            prefs[Keys.ENABLED_BANKS] = current
        }
    }

    suspend fun updateSpeechSettings(rate: Float, pitch: Float, template: String) {
        val validated = requireNotNull(SpeechTemplateValidator.validated(template))
        context.appPreferencesDataStore.edit {
            it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.8f)
            it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.7f, 1.5f)
            it[Keys.ANNOUNCEMENT_TEMPLATE] = validated
        }
    }

    suspend fun setPrivacyMode(enabled: Boolean) {
        context.appPreferencesDataStore.edit { it[Keys.PRIVACY_MODE] = enabled }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.appPreferencesDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setAnnouncementsPaused(uid: String, paused: Boolean) {
        context.appPreferencesDataStore.edit { it[booleanPreferencesKey("${Keys.PAUSE_PREFIX}$uid")] = paused }
    }

    suspend fun updateEntitlementCache(uid: String, snapshot: EntitlementSnapshot, isCurrent: () -> Boolean) {
        context.appPreferencesDataStore.edit {
            if (!isCurrent()) return@edit
            it[Keys.ENTITLEMENT_OWNER] = uid
            it[Keys.ENTITLEMENT_STATE] = snapshot.state.name
            if (snapshot.validUntilUtcMs != null) it[Keys.ENTITLEMENT_VALID_UNTIL] = snapshot.validUntilUtcMs!!
            else it.remove(Keys.ENTITLEMENT_VALID_UNTIL)
            snapshot.trialStartedAtUtcMs?.let { start -> it[Keys.ENTITLEMENT_TRIAL_STARTED_AT] = start }
                ?: it.remove(Keys.ENTITLEMENT_TRIAL_STARTED_AT)
            snapshot.subscriptionStartedAtUtcMs?.let { start -> it[Keys.ENTITLEMENT_SUBSCRIPTION_STARTED_AT] = start }
                ?: it.remove(Keys.ENTITLEMENT_SUBSCRIPTION_STARTED_AT)
            if (snapshot.lastSyncedAtUtcMs != null) it[Keys.ENTITLEMENT_LAST_SYNCED] = snapshot.lastSyncedAtUtcMs!!
            else it.remove(Keys.ENTITLEMENT_LAST_SYNCED)
            it[Keys.ENTITLEMENT_MAX_TTL] = snapshot.maxOfflineCacheTtlMs
            snapshot.revision?.let { revision -> it[Keys.ENTITLEMENT_REVISION] = revision }
                ?: it.remove(Keys.ENTITLEMENT_REVISION)
            snapshot.requestElapsedMs?.let { elapsed -> it[Keys.ENTITLEMENT_REQUEST_ELAPSED] = elapsed }
                ?: it.remove(Keys.ENTITLEMENT_REQUEST_ELAPSED)
            snapshot.bootCount?.let { boot -> it[Keys.ENTITLEMENT_BOOT_COUNT] = boot.toLong() }
                ?: it.remove(Keys.ENTITLEMENT_BOOT_COUNT)
            snapshot.cacheSessionKey?.let { key -> it[Keys.ENTITLEMENT_SESSION] = key }
                ?: it.remove(Keys.ENTITLEMENT_SESSION)
        }
    }

    suspend fun clearEntitlementCache(uid: String) {
        context.appPreferencesDataStore.edit {
            if (it[Keys.ENTITLEMENT_OWNER] != uid) return@edit
            // Discard offline access while retaining the last confirmed revision and denial.
            it.remove(Keys.ENTITLEMENT_REQUEST_ELAPSED)
            it.remove(Keys.ENTITLEMENT_BOOT_COUNT)
            it.remove(Keys.ENTITLEMENT_TRIAL_STARTED_AT)
            it.remove(Keys.ENTITLEMENT_SUBSCRIPTION_STARTED_AT)
        }
    }

    suspend fun updateQrConfig(label: String, accountHint: String) {
        context.appPreferencesDataStore.edit {
            it[Keys.QR_LABEL] = label.trim().take(80)
            it[Keys.QR_ACCOUNT_HINT] = accountHint.trim().take(40)
        }
    }

    suspend fun clearAll() {
        context.appPreferencesDataStore.edit { it.clear() }
    }
}
