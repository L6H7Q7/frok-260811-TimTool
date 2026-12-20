package top.sacz.timtool.hook.item.notification

import top.sacz.timtool.hook.base.BaseSwitchFunctionHookItem
import top.sacz.timtool.hook.core.annotation.HookItem
import top.sacz.xphelper.reflect.FieldUtils
import top.sacz.xphelper.reflect.Ignore
import top.sacz.xphelper.reflect.MethodUtils

/**
 * 屏蔽群聊 @全体成员 的系统通知。
 *
 * TIM 4.x 使用 QQNT 通知流程：新消息经 NotificationFacade 的 4 参入口
 * （AppRuntime, RecentContactInfo, NotificationCommonInfo, boolean）进入，
 * 再由 6 参方法构建并发送通知，两者都带着 RecentContactInfo。
 * RecentContactInfo.atType 的最低位即 @全体成员 标记（TroopNotificationProcessor
 * 用它决定通知内容是否拼接 [@全体成员] 前缀），因此在这两个方法执行前拦截即可。
 */
@HookItem("辅助功能/通知/屏蔽@全体成员通知")
class BlockAtAllNotification : BaseSwitchFunctionHookItem() {

    override fun getTip(): String = "群成员@全体成员时不再弹出系统通知，消息接收和未读计数不受影响"

    override fun loadHook(classLoader: ClassLoader) {
        val facadeClass = loadClassOrNull(classLoader, "com.tencent.qqnt.notification.NotificationFacade")
            ?: return
        val appRuntimeClass = loadClassOrNull(classLoader, "mqq.app.AppRuntime") ?: return
        val recentContactClass = loadClassOrNull(
            classLoader,
            "com.tencent.qqnt.kernel.nativeinterface.RecentContactInfo"
        ) ?: return
        val commonInfoClass = loadClassOrNull(
            classLoader,
            "com.tencent.qqnt.kernel.nativeinterface.NotificationCommonInfo"
        ) ?: return
        val booleanType = Boolean::class.javaPrimitiveType ?: return

        // 新消息通知入口，对应 TIM 4.1.0 的 NotificationFacade.I(...)
        val showMessageNotification = MethodUtils.create(facadeClass)
            .returnType(Void.TYPE)
            .params(appRuntimeClass, recentContactClass, commonInfoClass, booleanType)
            .firstOrNull()
        if (showMessageNotification != null) {
            hookBefore(showMessageNotification) { param ->
                if (isAtAllGroupMessage(param.args, recentContactClass)) {
                    param.result = null
                }
            }
        }

        // 实际构建并发送通知的方法，对应 TIM 4.1.0 的 NotificationFacade.H(...)
        val showBannerNotification = MethodUtils.create(facadeClass)
            .returnType(Boolean::class.javaPrimitiveType)
            .params(
                appRuntimeClass,
                recentContactClass,
                commonInfoClass,
                booleanType,
                Ignore::class.java,
                Ignore::class.java
            )
            .firstOrNull()
        if (showBannerNotification != null) {
            hookBefore(showBannerNotification) { param ->
                if (isAtAllGroupMessage(param.args, recentContactClass)) {
                    param.result = false
                }
            }
        }

        // 兜底：通知内容已经拼好 [@全体成员] 前缀时一并拦截，
        // 兼容入口方法签名不同的版本（对应 TIM 4.1.0 的 NotificationFacade.E(...)）
        val prepareNotification = MethodUtils.create(facadeClass)
            .returnType(Void.TYPE)
            .params(appRuntimeClass, Ignore::class.java, commonInfoClass)
            .firstOrNull()
        if (prepareNotification != null) {
            hookBefore(prepareNotification) { param ->
                val content = param.args.getOrNull(1)?.toString()
                if (content != null && content.contains("content=[@全体成员]")) {
                    param.result = null
                }
            }
        }
    }

    private fun loadClassOrNull(classLoader: ClassLoader, className: String): Class<*>? {
        return try {
            classLoader.loadClass(className)
        } catch (e: Throwable) {
            null
        }
    }

    /**
     * 群聊（chatType == 2）且 atType 最低位为 1 时表示有人 @全体成员。
     */
    private fun isAtAllGroupMessage(args: Array<Any?>, recentContactClass: Class<*>): Boolean {
        val recentContact = args.firstOrNull { recentContactClass.isInstance(it) } ?: return false
        return try {
            val chatType: Int =
                FieldUtils.getField(recentContact, "chatType", Int::class.javaPrimitiveType)
            val atType: Int =
                FieldUtils.getField(recentContact, "atType", Int::class.javaPrimitiveType)
            chatType == 2 && (atType and 1) != 0
        } catch (e: Throwable) {
            false
        }
    }
}
