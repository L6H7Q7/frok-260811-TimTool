package top.sacz.compatible.loader.hookapi

import java.lang.reflect.Member

/**
 * 跨框架 hook 参数。de.robv 与 libxposed 都映射到这个接口。
 */
interface IHookParam {
    val member: Member
    val thisObject: Any?
    var args: Array<Any?>

    fun getResult(): Any?
    fun setResult(result: Any?)
    fun getThrowable(): Throwable?
    fun setThrowable(t: Throwable)
    fun hasThrowable(): Boolean = getThrowable() != null

    fun getObjectExtra(key: String): Any?
    fun setObjectExtra(key: String, value: Any?)
}

/**
 * 单个 hook 回调：before 在原始方法调用前，after 在调用后。
 */
interface IHookCallback {
    fun beforeHookedMember(param: IHookParam)
    fun afterHookedMember(param: IHookParam)
}

fun interface Unhook {
    fun unhook()
}

/**
 * hook 抽象层。legacy 用 de.robv 实现，modern 用 libxposed 实现。
 */
interface IHookBridge {
    fun hookMethod(member: Member, callback: IHookCallback, priority: Int): Unhook
    fun invokeOriginalMethod(member: Member?, thisObject: Any?, args: Array<Any?>): Any?
    fun log(message: String)
    fun log(tr: Throwable)
}

internal object HookBridgeManager {
    lateinit var bridge: IHookBridge
}
