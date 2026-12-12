package top.sacz.timtool.ui

import top.sacz.xphelper.util.ConfigUtils

/**
 * 模块设置界面风格开关。默认使用旧版设置对话框，用户可手动切到 COUI 全屏界面。
 * 读写都发生在宿主进程内，和 HookItem 配置使用同一套 ConfigUtils。
 */
object SettingsUiConfig {
    private val config by lazy { ConfigUtils("settings_ui") }

    @JvmStatic
    fun isNewUiEnabled(): Boolean = config.getBoolean("new_ui", false)

    @JvmStatic
    fun setNewUiEnabled(enabled: Boolean) {
        config.put("new_ui", enabled)
    }
}
