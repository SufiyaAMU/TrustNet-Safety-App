package com.safeguard.trustnet.utils

import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.safeguard.trustnet.R
import com.safeguard.trustnet.database.AppDatabase
import com.safeguard.trustnet.ui.theme.LoginActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Shared logout (used by Profile and Settings). Contacts / history / profile data are NOT deleted. */
object LogoutHelper {

    fun confirmAndLogout(activity: AppCompatActivity) {
        MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.logout_confirm_title)
            .setMessage(R.string.logout_confirm_message)
            .setPositiveButton(R.string.settings_logout) { _, _ -> performLogout(activity) }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun performLogout(activity: AppCompatActivity) {
        activity.lifecycleScope.launch(Dispatchers.IO) {
            try {
                AppDatabase.getInstance(activity).userProfileDao().logoutAll()
            } catch (e: Exception) {
                e.printStackTrace()
            }
            withContext(Dispatchers.Main) {
                AuthManager(activity).logout()
                SessionManager(activity).logout()
                val intent = Intent(activity, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                activity.startActivity(intent)
                activity.finish()
            }
        }
    }
}
