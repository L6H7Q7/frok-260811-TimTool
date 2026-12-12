package top.sacz.compatible.loader.legacy

import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import top.sacz.compatible.loader.hookapi.IHookBridge
import top.sacz.compatible.loader.hookapi.IHookCallback
import top.sacz.compatible.loader.hookapi.IHookParam
import top.sacz.compatible.loader.hookapi.Unhook
import java.lang.reflect.Member

/**
 * de.robv 实现，用于 legacy(API 89) 与 API 100 降级场景。
 */
internal class LegacyHookBridge : IHookBridge {

    override fun hookMethod(member: Member, callback: IHookCallback, priority: Int): Unhook {
        val unhook = XposedBridge.hookMethod(member, object : XC_MethodHook(priority) {
            override fun beforeHookedMethod(param: MethodHookParam) {
                callback.beforeHookedMember(LegacyHookParam(param))
            }

            override fun afterHookedMethod(param: MethodHookParam) {
                callback.afterHookedMember(LegacyHookParam(param))
            }
        })
        return Unhook { unhook.unhook() }
    }

    override fun invokeOriginalMethod(member: Member?, thisObject: Any?, args: Array<Any?>): Any? {
        return XposedBridge.invokeOriginalMethod(member, thisObject, args)
    }

    override fun log(message: String) {
        XposedBridge.log(message)
    }

    override fun log(tr: Throwable) {
        XposedBridge.log(tr)
    }

    private class LegacyHookParam(private val param: XC_MethodHook.MethodHookParam) : IHookParam {
        override val member: Member get() = param.method
        override val thisObject: Any? get() = param.thisObject
        override var args: Array<Any?>
            get() = param.args
            set(value) {
                param.args = value
            }

        override fun getResult(): Any? = param.result
        override fun setResult(result: Any?) {
            param.setResult(result)
        }

        override fun getThrowable(): Throwable? = param.throwable
        override fun setThrowable(t: Throwable) {
            param.setThrowable(t)
        }

        override fun getObjectExtra(key: String): Any? = param.getObjectExtra(key)
        override fun setObjectExtra(key: String, value: Any?) {
            param.setObjectExtra(key, value)
        }
    }
}
