package io.github.devsahinur.keyboard.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import io.github.devsahinur.keyboard.ime.KeyboardService

/** Is the keyboard turned on in system settings, and is it the keyboard in use? */
object KeyboardStatus {

    const val REPO_URL = "https://github.com/SahinurDEV/shobdik-keyboard"

    private fun id(context: Context) = ComponentName(context, KeyboardService::class.java)

    fun isEnabled(context: Context): Boolean {
        val imm = context.getSystemService(InputMethodManager::class.java)
        val me = id(context)
        return imm.enabledInputMethodList.any { it.component == me }
    }

    fun isSelected(context: Context): Boolean {
        val current = Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: return false
        return ComponentName.unflattenFromString(current) == id(context)
    }

    /** Opens Android's own keyboard list, where the user turns the keyboard on. */
    fun openEnableSettings(context: Context) {
        context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Shows Android's own keyboard chooser. */
    fun showPicker(context: Context) {
        context.getSystemService(InputMethodManager::class.java).showInputMethodPicker()
    }

    fun openUrl(context: Context, url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /** The app's Play Store page: in the Play Store app if there is one, else in the browser. */
    fun openStorePage(context: Context) {
        val id = context.packageName
        val app = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$id")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(app) }.isFailure) openUrl(context, "https://play.google.com/store/apps/details?id=$id")
    }
}
