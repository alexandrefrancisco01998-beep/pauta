package com.ap.pautaa.grid

import android.app.Activity
import android.content.Intent
import android.util.Log
import android.view.View
import androidx.fragment.app.FragmentActivity
import com.google.android.material.snackbar.Snackbar
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallState
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

class AppUpdateHelper(private val activity: Activity) {

    private val appUpdateManager: AppUpdateManager =
        AppUpdateManagerFactory.create(activity)

    private val updateType = AppUpdateType.FLEXIBLE

    private val installStateUpdatedListener =
        InstallStateUpdatedListener { state ->
            handleInstallState(state)
        }

    init {
        appUpdateManager.registerListener(installStateUpdatedListener)
    }

    fun checkForUpdates() {
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { appUpdateInfo ->

                if (appUpdateInfo.updateAvailability()
                    == UpdateAvailability.UPDATE_AVAILABLE
                    && appUpdateInfo.isUpdateTypeAllowed(updateType)
                ) {
                    showUpdateDialog()
                }

            }.addOnFailureListener {
                Log.e(TAG, "Erro ao verificar atualização", it)
            }
    }

    private fun showUpdateDialog() {

        if (activity.isFinishing || activity.isDestroyed) {
            Log.w(TAG, "Activity inválida. Abortando Dialog.")
            return
        }

        val fragmentActivity = activity as? FragmentActivity ?: return

        val dialog = UpdateDialog {
            startFlexibleUpdate()
        }

        dialog.isCancelable = false

        dialog.show(
            fragmentActivity.supportFragmentManager,
            "UpdateDialog"
        )
    }

    private fun startFlexibleUpdate() {
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { appUpdateInfo ->

                if (appUpdateInfo.updateAvailability()
                    == UpdateAvailability.UPDATE_AVAILABLE
                    && appUpdateInfo.isUpdateTypeAllowed(updateType)
                ) {
                    try {
                        appUpdateManager.startUpdateFlowForResult(
                            appUpdateInfo,
                            activity,
                            AppUpdateOptions.newBuilder(updateType).build(),
                            REQUEST_CODE_UPDATE
                        )
                    } catch (e: Exception) {
                        Log.e(TAG, "Erro ao iniciar fluxo", e)
                    }
                }
            }
    }

    private fun handleInstallState(state: InstallState) {
        when (state.installStatus()) {

            InstallStatus.DOWNLOADED -> {
                showCompletedUpdate()
            }

            InstallStatus.FAILED -> {
                showSnackbar(
                    "Falha no download da atualização.",
                    Snackbar.LENGTH_LONG
                )
            }

            InstallStatus.INSTALLED -> {
                unregisterListener()
            }

            else -> {}
        }
    }

    private fun showCompletedUpdate() {

        if (activity.isFinishing || activity.isDestroyed) return

        val rootView =
            activity.findViewById<View>(android.R.id.content) ?: return

        Snackbar.make(
            rootView,
            "Atualização baixada. Reinicie para instalar.",
            Snackbar.LENGTH_INDEFINITE
        ).setAction("REINICIAR") {
            completeUpdate()
        }.show()
    }

    private fun completeUpdate() {
        appUpdateManager.completeUpdate()
    }

    fun onResume() {
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { appUpdateInfo ->

                if (appUpdateInfo.installStatus()
                    == InstallStatus.DOWNLOADED
                ) {
                    showCompletedUpdate()
                }

                if (appUpdateInfo.updateAvailability()
                    == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                ) {
                    startFlexibleUpdate()
                }
            }
    }

    fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        if (requestCode == REQUEST_CODE_UPDATE) {

            when (resultCode) {
                Activity.RESULT_CANCELED ->
                    Log.d(TAG, "Atualização cancelada")

                Activity.RESULT_OK ->
                    Log.d(TAG, "Atualização iniciada")
            }
        }
    }

    fun unregisterListener() {
        try {
            appUpdateManager.unregisterListener(
                installStateUpdatedListener
            )
        } catch (e: Exception) {
            Log.e(TAG, "Erro ao remover listener", e)
        }
    }

    private fun showSnackbar(
        message: String,
        duration: Int
    ) {
        if (activity.isFinishing || activity.isDestroyed) return
        val rootView =
            activity.findViewById<View>(android.R.id.content) ?: return
        Snackbar.make(rootView, message, duration).show()
    }

    companion object {
        private const val TAG = "AppUpdateHelper"
        const val REQUEST_CODE_UPDATE = 100
    }
}