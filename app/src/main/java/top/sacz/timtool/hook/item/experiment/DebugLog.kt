package top.sacz.timtool.hook.item.experiment

import top.sacz.timtool.hook.HookEnv
import top.sacz.timtool.hook.base.BaseSwitchFunctionHookItem
import top.sacz.timtool.hook.core.annotation.HookItem
import top.sacz.timtool.hook.util.CrashLogger

/** Optional debug logging switch (off by default). */
@HookItem("辅助功能/实验性/调试日志")
class DebugLog : BaseSwitchFunctionHookItem() {
    override fun getTip(): String = "开启后记录调试事件和崩溃堆栈到 Download/qq_debug_*.txt / qq_crash_*.txt，重启后生效"

    override fun isLoadedByDefault(): Boolean = false

    override fun loadHook(loader: ClassLoader) {
        val app = HookEnv.getHostAppContext() ?: return
        CrashLogger.install(app) { isEnabled }
        // 记录图库长按/分享面板阶段，便于以后定位类似问题。
        runCatching {
            val morePart = loader.loadClass("com.tencent.qqnt.aio.gallery.part.NTAIOLayerMorePart")
            val longClick = morePart.getDeclaredMethod("onItemLongClick", Int::class.javaPrimitiveType)
            hookBefore(longClick) { CrashLogger.logEvent("gallery onItemLongClick enter") }
            hookAfter(longClick) { CrashLogger.logEvent("gallery onItemLongClick exit") }
        }
        runCatching {
            val shareV2 = loader.loadClass("com.tencent.mobileqq.widget.share.ShareActionSheetV2")
            val r = shareV2.getDeclaredMethod("R")
            hookBefore(r) { CrashLogger.logEvent("ShareActionSheetV2.R enter") }
            hookAfter(r) { CrashLogger.logEvent("ShareActionSheetV2.R exit") }
        }
    }
}
