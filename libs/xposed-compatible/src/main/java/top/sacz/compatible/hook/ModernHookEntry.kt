package top.sacz.compatible.hook

import android.content.pm.ApplicationInfo
import android.util.Log
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedInterfaceWrapper
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface
import top.sacz.compatible.loader.hookapi.HookBridgeManager
import top.sacz.compatible.loader.hookapi.IHookBridge
import top.sacz.compatible.loader.modern.ModernHookBridge
import top.sacz.compatible.loader.xpcompat.XposedBridge


/**
 * libxposed modern 入口，兼容 API 100 / 101。
 *
 * - API 100：框架用 (XposedInterface, ModuleLoadedParam) 构造器实例化，
 *   走 onPackageLoaded，hook 降级到真实 de.robv（API 100 仍提供 legacy 兼容层）。
 * - API 101：无参构造器 + onModuleLoaded/onPackageReady，hook 走 libxposed 的
 *   hook/Chain，业务代码通过 xpcompat 垫片调用。
 *
 * targetApiVersion=101；不需要 API 102 的热重载。
 */
class ModernHookEntry : XposedModule {

    private var processName: String = ""

    private val api100Base: XposedInterface?

    /**
     * API 100 入口。
     */
    @Suppress("unused")
    constructor(base: XposedInterface, param: XposedModuleInterface.ModuleLoadedParam) : super() {
        hookModule.prepare()
        api100Base = base
        val field = XposedInterfaceWrapper::class.java.getDeclaredField("mBase")
        field.isAccessible = true
        field.set(this, base)
        processName = param.processName
        installApi100Bridge()
        Log.i(TAG, "API100 constructed process=$processName")
    }

    /**
     * API 101 入口。
     */
    @Suppress("unused")
    constructor() : super() {
        api100Base = null
        Log.i(TAG, "API101 constructed")
    }

    override fun onModuleLoaded(param: XposedModuleInterface.ModuleLoadedParam) {
        processName = param.processName
        if (api100Base != null) {
            Log.i(TAG, "onModuleLoaded (API100 fallback) process=$processName")
            return
        }
        hookModule.prepare()
        HookBridgeManager.bridge = ModernHookBridge(this)
        Log.i(TAG, "onModuleLoaded process=$processName api=${getApiVersion()}")
    }

    /**
     * API 100 的包加载回调。
     */
    override fun onPackageLoaded(param: XposedModuleInterface.PackageLoadedParam) {
        val base = api100Base ?: return
        if (!param.isFirstPackage || !hookModule.shouldHook(param.packageName)) return

        try {
            val hostClassLoader = invokeNoArg(param, "getClassLoader") as ClassLoader
            val moduleInfo = invokeNoArg(base, "getApplicationInfo") as ApplicationInfo
            Log.i(
                TAG,
                "onPackageLoaded (API100 fallback) pkg=${param.packageName} process=$processName"
            )
            hookModule.onPackageLoaded(
                LoadPackageParam(
                    hostClassLoader, hostApplicationInfo(param), param.packageName,
                    processName, moduleInfo.sourceDir
                )
            )
        } catch (t: Throwable) {
            Log.e(TAG, "API100 fallback inject failed", t)
            XposedBridge.log(t)
        }
    }

    /**
     * API 101 的包就绪回调。
     */
    override fun onPackageReady(param: XposedModuleInterface.PackageReadyParam) {
        if (api100Base != null) return
        if (!param.isFirstPackage || !hookModule.shouldHook(param.packageName)) return

        Log.i(TAG, "onPackageReady pkg=${param.packageName} process=$processName")
        try {
            hookModule.onPackageLoaded(
                LoadPackageParam(
                    param.classLoader, param.applicationInfo, param.packageName,
                    processName, moduleApplicationInfo.sourceDir
                )
            )
        } catch (t: Throwable) {
            Log.e(TAG, "onPackageReady inject failed", t)
            XposedBridge.log(t)
        }
    }

    // R8 会将 Class.forName 常量折叠成直接类引用。只在 API 100 用模块类加载器加载 legacy。
    private fun installApi100Bridge() {
        try {
            val bridgeClass =
                javaClass.classLoader!!.loadClass("top.sacz.compatible.loader.legacy.LegacyHookBridge")
            HookBridgeManager.bridge =
                bridgeClass.getDeclaredConstructor().newInstance() as IHookBridge
            Log.i(TAG, "API100 legacy bridge installed")
        } catch (t: Throwable) {
            Log.e(TAG, "install API100 bridge failed", t)
        }
    }

    private fun hostApplicationInfo(param: XposedModuleInterface.PackageLoadedParam): ApplicationInfo? {
        return runCatching { param.applicationInfo }
            .getOrElse {
                runCatching {
                    invokeNoArg(
                        param,
                        "getApplicationInfo"
                    ) as? ApplicationInfo
                }.getOrNull()
            }
    }

    /**
     * API 100 的 getClassLoader/getApplicationInfo 在 API 102 编译期接口里不存在，
     * 只能反射运行时实现类。
     */
    private fun invokeNoArg(target: Any, methodName: String): Any? {
        var clazz: Class<*>? = target.javaClass
        while (clazz != null) {
            try {
                val method = clazz.getDeclaredMethod(methodName)
                method.isAccessible = true
                return method.invoke(target)
            } catch (_: NoSuchMethodException) {
                clazz = clazz.superclass
            }
        }
        for (method in target.javaClass.methods) {
            if (method.name == methodName && method.parameterCount == 0) {
                method.isAccessible = true
                return method.invoke(target)
            }
        }
        throw NoSuchMethodException("$methodName not found in ${target.javaClass.name}")
    }

    companion object {
        private const val TAG = "XposedCompat.Modern"
    }
}
