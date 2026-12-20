package top.sacz.timtool.hook.core

import top.sacz.timtool.hook.base.BaseSwitchFunctionHookItem
import top.sacz.timtool.hook.core.factory.HookItemFactory
import top.sacz.xphelper.util.ConfigUtils

class HookItemLoader {


    /**
     * 加载配置到对象
     */
    fun loadConfig() {
        val store = ConfigUtils("item_config")
        val visibleItems = HookItemFactory.getAllSwitchFunctionItemList()
            .filter { it.path.startsWith("辅助功能/") }
        val forcePadPath = "辅助功能/实验性/强制平板模式"
        val debugLogPath = "辅助功能/实验性/调试日志"
        val forcePadMigrationKey = "force_pad_default_off_v1"

        // v3 首次运行时统一开启所有界面功能，但“强制平板模式”和“调试日志”默认关闭。
        if (!store.getBoolean("all_visible_enabled_v3", false)) {
            visibleItems.forEach { it.isEnabled = it.path != forcePadPath && it.path != debugLogPath }
            saveConfig()
            store.put("all_visible_enabled_v3", true)
            store.put(forcePadMigrationKey, true)
            return
        }

        val config = store.getObject<Map<String, Boolean>>("item_config").orEmpty()
        visibleItems.forEach { item ->
            item.isEnabled = if (item.path == forcePadPath) {
                // 一次性迁移：旧版首次运行会把强制平板模式自动打开，统一改为默认关闭。
                if (store.getBoolean(forcePadMigrationKey, false)) {
                    config[item.path] ?: false
                } else {
                    false
                }
            } else if (item.path == debugLogPath) {
                config[item.path] ?: false
            } else {
                config[item.path] ?: true
            }
        }
        if (!store.getBoolean(forcePadMigrationKey, false)) {
            store.put(forcePadMigrationKey, true)
            saveConfig()
        }
    }

    /**
     * 加载并判断哪些需要加载
     */
    fun loadHookItem() {
        //加载前进行一次api分配
        ApiProcessor.processor()
        //开始判断哪些需要加载
        val allHookItems = HookItemFactory.getAllItemList()
        allHookItems.forEach { hookItem ->
            if (hookItem is BaseSwitchFunctionHookItem && hookItem.isEnabled) {
                hookItem.startLoad()
            } else {
                hookItem.startLoad()
            }
        }
    }

    fun saveConfig() {
        val config = HashMap<String, Boolean>()
        val allHookItems = HookItemFactory.getAllSwitchFunctionItemList()
        allHookItems.forEach { hookItem ->
            config[hookItem.path] = hookItem.isEnabled
        }
        ConfigUtils("item_config").put("item_config", config)
    }
}
