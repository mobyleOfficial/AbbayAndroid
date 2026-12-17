package com.mobyle.abbay.infra.update

import com.google.android.gms.tasks.Task
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import com.mobyle.abbay.BuildConfig
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import kotlin.coroutines.resume

/**
 * Tells whether this build is older than the minimum the Firebase console asks for (`min_version_code`). When the
 * fetch fails (offline, timeout) the last value fetched is used, so a phone that already learned it is too old stays
 * blocked; one that never fetched falls back to 0 and is let in.
 */
class RequiredUpdateCheck @Inject constructor() {
    suspend fun isUpdateRequired(): Boolean {
        val remoteConfig = FirebaseRemoteConfig.getInstance()
        remoteConfig.setConfigSettingsAsync(
            remoteConfigSettings {
                minimumFetchIntervalInSeconds = MINIMUM_FETCH_INTERVAL_SECONDS
                fetchTimeoutInSeconds = FETCH_TIMEOUT_SECONDS
            }
        ).awaitCompletion()
        remoteConfig.setDefaultsAsync(mapOf(MIN_VERSION_CODE_KEY to 0L)).awaitCompletion()
        remoteConfig.fetchAndActivate().awaitCompletion()
        return isBelowMinimum(BuildConfig.VERSION_CODE.toLong(), remoteConfig.getLong(MIN_VERSION_CODE_KEY))
    }

    companion object {
        const val MIN_VERSION_CODE_KEY = "min_version_code"
        private const val MINIMUM_FETCH_INTERVAL_SECONDS = 3600L
        private const val FETCH_TIMEOUT_SECONDS = 10L

        fun isBelowMinimum(installedVersionCode: Long, minimumVersionCode: Long) =
            installedVersionCode < minimumVersionCode
    }
}

/** Waits for the task to finish, successfully or not; callers read whatever state it left behind. */
private suspend fun Task<*>.awaitCompletion() = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { continuation.resume(Unit) }
}
