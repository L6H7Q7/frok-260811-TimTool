package top.sacz.compatible.hook

import android.util.Log
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.IXposedHookZygoteInit
import top.sacz.compatible.loader.hookapi.HookBridgeManager
import top.sacz.compatible.loader.legacy.LegacyHookBridge
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam as LegacyLoadPackageParam


/**
 * legacy(API 89) 入口。
 *
 * 只有这条路径可以加载 de.robv 相关类；modern(API 101) 入口不能引用本类，
 * 否则 101 上会因 legacy 类不可用导致入口加载失败。
 */
class LegacyHookEntry : IXposedHookLoadPackage, IXposedHookZygoteInit {

    private var modulePath: String? = null

    override fun initZygote(startupParam: IXposedHookZygoteInit.StartupParam) {
        modulePath = startupParam.modulePath
        hookModule.initZygote(startupParam.modulePath)
        Log.i(TAG, "initZygote module=${startupParam.modulePath}")
    }

    override fun handleLoadPackage(param: LegacyLoadPackageParam) {
        if (!param.isFirstApplication || !hookModule.shouldHook(param.packageName)) return
        val path = modulePath ?: run {
            Log.w(TAG, "modulePath is null, skip")
            return
        }

        hookModule.prepare()
        HookBridgeManager.bridge = LegacyHookBridge()
        hookModule.onPackageLoaded(
            LoadPackageParam(
                param.classLoader,
                param.appInfo,
                param.packageName,
                param.processName,
                path
            )
        )
    }

    companion object {
        private const val TAG = "XposedCompat.Legacy"
    }
}
