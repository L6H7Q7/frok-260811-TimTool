package top.sacz.timtool.hook

import android.app.Application
import top.sacz.compatible.hook.HookModule
import top.sacz.compatible.hook.LoadPackageParam
import top.sacz.compatible.loader.xpcompat.XC_MethodHook
import top.sacz.compatible.loader.xpcompat.XposedBridge
import top.sacz.timtool.hook.common.CommonMethod
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 模块入口
 */
private val TIM_PACKAGE = HookEnv.TIM_PACKAGE
private val QQ_PACKAGE = HookEnv.QQ_PACKAGE

class InjectHook : HookModule {

    private val hookSteps = HookSteps()

    private val started = AtomicBoolean(false)

    /**
     * legacy 入口的 Zygote 回调
     */
    override fun initZygote(modulePath: String) {
        hookSteps.initZygote(modulePath)
    }

    override fun shouldHook(packageName: String): Boolean {
        return packageName == TIM_PACKAGE || packageName == QQ_PACKAGE
    }

    override fun onPackageLoaded(param: LoadPackageParam) {
        if (!started.compareAndSet(false, true)) return
        // modern 入口没有 Zygote 回调，模块路径由加载参数提供
        hookSteps.initZygote(param.modulePath)
        hookSteps.initHandleLoadPackage(param.packageName, param.processName)
        initHook(param)
    }

    /**
     * hook app context onCreate 方法 可以过掉大部分加固
     */
    private fun initHook(loadPackageParam: LoadPackageParam) {
        val onCreateContextMethod = CommonMethod.getContextCreateMethod(
            loadPackageParam.classLoader,
            loadPackageParam.appInfo
        ) ?: return
        XposedBridge.hookMethod(onCreateContextMethod, object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                val application = param.thisObject as Application
                //init env
                hookSteps.initContext(application)
                hookSteps.initHooks()
            }
        })
    }
}
