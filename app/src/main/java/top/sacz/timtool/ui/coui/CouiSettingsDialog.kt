package top.sacz.timtool.ui.coui

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.KeyEvent
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import top.sacz.compatible.loader.xpcompat.XposedBridge
import top.sacz.timtool.R
import top.sacz.timtool.net.UpdateService
import top.sacz.timtool.ui.dialog.SettingDialog
import top.sacz.xphelper.util.ActivityTools

object CouiSettingsEntry {
    @JvmStatic
    fun show(context: Context) {
        XposedBridge.log("TimTool: open COUI settings, api=${Build.VERSION.SDK_INT}")
        try {
            val updateService = UpdateService()
            if (updateService.hasUpdate()) {
                updateService.showUpdateDialog()
                if (updateService.isForceUpdate()) {
                    return
                }
            }
            CouiSettingsDialog.show(context)
        } catch (throwable: Throwable) {
            XposedBridge.log(throwable)
            runCatching { SettingDialog().show(context) }
                .onFailure { XposedBridge.log(it) }
        }
    }
}

internal object CouiSettingsDialog {
    fun show(context: Context) {
        val activity = context as? Activity ?: ActivityTools.getTopActivity()
        ?: throw IllegalStateException("No activity for COUI settings")

        val controller = SettingsController()
        val dialog = Dialog(activity, R.style.Theme_TimTool_FullScreenDialog)
        val composeHost = CouiComposeHost(dialog.context).apply {
            setContent {
                CouiSettingsTheme {
                    CouiSettingsScreen(
                        controller = controller,
                        onDismiss = { dialog.dismiss() }
                    )
                }
            }
        }
        dialog.setContentView(composeHost)
        dialog.setCanceledOnTouchOutside(false)
        dialog.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                if (controller.back()) {
                    dialog.dismiss()
                }
                true
            } else {
                false
            }
        }
        dialog.setOnShowListener {
            val window = dialog.window ?: return@setOnShowListener
            window.setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT
            )
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = Color.TRANSPARENT
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val dark = (activity.resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            WindowInsetsControllerCompat(window, composeHost).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
        dialog.show()
    }
}
