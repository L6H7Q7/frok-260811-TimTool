package top.sacz.compatible.loader.xpcompat

import top.sacz.compatible.loader.hookapi.HookBridgeManager
import top.sacz.compatible.loader.hookapi.IHookCallback
import top.sacz.compatible.loader.hookapi.IHookParam
import java.lang.reflect.Member

/**
 * de.robv 兼容的 XposedBridge，实际委托给 [HookBridgeManager]。
 */
object XposedBridge {

    @JvmStatic
    fun hookMethod(member: Member, callback: XC_MethodHook): XC_MethodHook.Unhook {
        val unhook = HookBridgeManager.bridge.hookMethod(
            member,
            object : IHookCallback {
                override fun beforeHookedMember(param: IHookParam) {
                    val wrapped = XC_MethodHook.MethodHookParam(param)
                    try {
                        callback.beforeHookedMethod(wrapped)
                    } catch (t: Throwable) {
                        log(t)
                    }
                    param.args = wrapped.args
                }

                override fun afterHookedMember(param: IHookParam) {
                    val wrapped = XC_MethodHook.MethodHookParam(param)
                    try {
                        callback.afterHookedMethod(wrapped)
                    } catch (t: Throwable) {
                        log(t)
                    }
                }
            },
            callback.priority
        )
        return XC_MethodHook.Unhook(unhook::unhook, callback)
    }

    @JvmStatic
    fun hookAllMethods(
        hookClass: Class<*>,
        methodName: String,
        callback: XC_MethodHook
    ): Set<XC_MethodHook.Unhook> {
        val unhooks = HashSet<XC_MethodHook.Unhook>()
        for (method in hookClass.declaredMethods) {
            if (method.name == methodName) {
                unhooks.add(hookMethod(method, callback))
            }
        }
        return unhooks
    }

    @JvmStatic
    fun hookAllConstructors(
        hookClass: Class<*>,
        callback: XC_MethodHook
    ): Set<XC_MethodHook.Unhook> {
        val unhooks = HashSet<XC_MethodHook.Unhook>()
        for (constructor in hookClass.declaredConstructors) {
            unhooks.add(hookMethod(constructor, callback))
        }
        return unhooks
    }

    @JvmStatic
    fun invokeOriginalMethod(member: Member?, thisObject: Any?, args: Array<Any?>): Any? {
        return HookBridgeManager.bridge.invokeOriginalMethod(member, thisObject, args)
    }

    @JvmStatic
    fun log(message: String) {
        HookBridgeManager.bridge.log(message)
    }

    @JvmStatic
    fun log(tr: Throwable) {
        HookBridgeManager.bridge.log(tr)
    }
}
