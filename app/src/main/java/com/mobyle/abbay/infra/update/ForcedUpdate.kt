package com.mobyle.abbay.infra.update

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Blocks the app while it is older than the minimum version. Play's full-screen update is offered first; when Play
 * can't run it (a build not installed from Play, or Play has no newer version yet) the update button opens the store
 * page instead. Leaving Play's screen without updating only brings back the blocking dialog.
 *
 * Must be created before the activity starts, since it registers for an activity result.
 */
class ForcedUpdate(
    private val activity: ComponentActivity,
    private val requiredUpdateCheck: RequiredUpdateCheck,
) : DefaultLifecycleObserver {
    private val appUpdateManager by lazy { AppUpdateManagerFactory.create(activity) }
    private val updateLauncher = activity.registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) {}

    private val _isRequired = MutableStateFlow(false)
    val isRequired: StateFlow<Boolean> = _isRequired.asStateFlow()

    fun check() {
        activity.lifecycle.addObserver(this)
        activity.lifecycleScope.launch {
            if (requiredUpdateCheck.isUpdateRequired()) {
                _isRequired.value = true
                update(fallBackToStore = false)
            }
        }
    }

    /** Called from the blocking dialog's button. */
    fun update() = update(fallBackToStore = true)

    // An update interrupted by leaving the app must be resumed, or Play leaves it half installed.
    override fun onResume(owner: LifecycleOwner) {
        if (!_isRequired.value) return
        appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
            if (info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) {
                startImmediateUpdate(info)
            }
        }
    }

    private fun update(fallBackToStore: Boolean) {
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { info ->
                if (info.canUpdateImmediately()) {
                    startImmediateUpdate(info)
                } else if (fallBackToStore) {
                    openStorePage()
                }
            }
            .addOnFailureListener { if (fallBackToStore) openStorePage() }
    }

    private fun AppUpdateInfo.canUpdateImmediately() =
        updateAvailability() in UPDATABLE && isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)

    private fun startImmediateUpdate(info: AppUpdateInfo) {
        appUpdateManager.startUpdateFlowForResult(
            info,
            updateLauncher,
            AppUpdateOptions.defaultOptions(AppUpdateType.IMMEDIATE),
        )
    }

    private fun openStorePage() {
        val packageName = activity.packageName
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")))
        } catch (_: ActivityNotFoundException) {
            activity.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName"))
            )
        }
    }

    private companion object {
        val UPDATABLE = setOf(
            UpdateAvailability.UPDATE_AVAILABLE,
            UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS,
        )
    }
}
