package top.sacz.compatible.hook

import android.content.pm.ApplicationInfo
import java.util.ServiceLoader

/** 由接入方在 META-INF/services 中注册一个具备公开无参构造器的实现。 */
interface HookModule {
    /** 仅 legacy 入口提供 Zygote 回调。 */
    fun initZygote(modulePath: String) {}

    fun shouldHook(packageName: String): Boolean = true

    /** 在桥接实现初始化前执行，此时还不能调用 XposedBridge。 */
    fun prepare() {}

    fun onPackageLoaded(param: LoadPackageParam)
}

class LoadPackageParam(
    val classLoader: ClassLoader,
    val appInfo: ApplicationInfo?,
    val packageName: String,
    val processName: String,
    val modulePath: String
)

// 使用模块自身的类加载器，避免从宿主进程的上下文类加载器查找实现。
internal val hookModule =
    ServiceLoader.load(HookModule::class.java, HookModule::class.java.classLoader).single()
