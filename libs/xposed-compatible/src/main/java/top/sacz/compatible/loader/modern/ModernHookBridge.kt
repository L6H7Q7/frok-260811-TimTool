package top.sacz.compatible.loader.modern

import android.util.Log
import io.github.libxposed.api.XposedInterface
import top.sacz.compatible.loader.hookapi.IHookBridge
import top.sacz.compatible.loader.hookapi.IHookCallback
import top.sacz.compatible.loader.hookapi.IHookParam
import top.sacz.compatible.loader.hookapi.Unhook
import java.lang.reflect.Constructor
import java.lang.reflect.Executable
import java.lang.reflect.Member
import java.lang.reflect.Method

/**
 * libxposed(API 101) 实现。
 */
internal class ModernHookBridge(private val base: XposedInterface) : IHookBridge {

    override fun hookMethod(member: Member, callback: IHookCallback, priority: Int): Unhook {
        val handle =
            base.hook(member as Executable).setPriority(priority).intercept(ModernHooker(callback))
        return Unhook { handle.unhook() }
    }

    // 使用显式类让 R8 的保留规则覆盖 intercept，避免框架回调在合成 Lambda 中被裁剪。
    private class ModernHooker(private val callback: IHookCallback) : XposedInterface.Hooker {
        override fun intercept(chain: XposedInterface.Chain): Any? {
            val param = ModernHookParam(chain)
            callback.beforeHookedMember(param)

            if (!param.skipOriginal) {
                try {
                    param.setResult(chain.proceed(param.args))
                } catch (t: Throwable) {
                    param.setThrowable(t)
                }
            }

            callback.afterHookedMember(param)

            param.getThrowable()?.let { throw it }
            return param.getResult()
        }
    }

    override fun invokeOriginalMethod(member: Member?, thisObject: Any?, args: Array<Any?>): Any? {
        val type = XposedInterface.Invoker.Type.ORIGIN
        return when (member) {
            is Method -> base.getInvoker(member).setType(type).invoke(thisObject, *args)
            is Constructor<*> -> base.getInvoker(member).setType(type).newInstance(*args)
            else -> throw IllegalArgumentException("Unsupported member: $member")
        }
    }

    override fun log(message: String) {
        base.log(Log.INFO, "XposedCompat", message)
    }

    override fun log(tr: Throwable) {
        val msg = tr.message ?: tr.javaClass.simpleName
        base.log(Log.ERROR, "XposedCompat", msg, tr)
    }

    private class ModernHookParam(chain: XposedInterface.Chain) : IHookParam {
        override val member: Member = chain.executable
        override val thisObject: Any? = chain.thisObject
        override var args: Array<Any?> = chain.args.toTypedArray()

        var skipOriginal = false
            private set
        private var resultValue: Any? = null
        private var throwableValue: Throwable? = null

        override fun getResult(): Any? = resultValue

        override fun setResult(result: Any?) {
            resultValue = result
            throwableValue = null
            skipOriginal = true
        }

        override fun getThrowable(): Throwable? = throwableValue

        override fun setThrowable(t: Throwable) {
            throwableValue = t
            resultValue = null
            skipOriginal = true
        }

        private var extras: MutableMap<String, Any?>? = null

        override fun getObjectExtra(key: String): Any? = extras?.get(key)

        override fun setObjectExtra(key: String, value: Any?) {
            val values = extras ?: HashMap<String, Any?>().also { extras = it }
            values[key] = value
        }
    }
}
