package top.sacz.timtool.ui.coui

import android.content.Context
import android.util.Log
import android.view.View
import android.view.View.MeasureSpec
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner

/**
 * Dialog 的窗口不是 ComponentActivity，ComposeView 需要手动补齐
 * Lifecycle / SavedState / ViewModelStore 三个 owner。
 *
 * ComposeView 在 Compose 1.13 是 final，所以用 FrameLayout 包裹，
 * owner 挂在父布局上，ComposeView 会沿 View 树向上查找。
 *
 * ViewTree*Owner 的 setter 通过反射调用：编译期 classpath 中
 * androidx.lifecycle 与 org.jetbrains.androidx.lifecycle 存在重复包，
 * 直接 import 会解析失败，但运行时类仍然存在于 APK 中。
 *
 * owner 设置失败会直接抛异常，由 CouiSettingsEntry 回退到旧设置页，
 * 避免 ComposeView 在 attach 后才异步崩溃。
 */
internal class CouiComposeHost(context: Context) : FrameLayout(context),
    LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val composeView = ComposeView(context)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry
    override val viewModelStore: ViewModelStore = ViewModelStore()

    init {
        savedStateRegistryController.performRestore(null)
        val ownersReady =
            setOwnerTag("androidx.lifecycle.ViewTreeLifecycleOwner", LifecycleOwner::class.java) &&
                    setOwnerTag(
                        "androidx.savedstate.ViewTreeSavedStateRegistryOwner",
                        SavedStateRegistryOwner::class.java
                    ) &&
                    setOwnerTag(
                        "androidx.lifecycle.ViewTreeViewModelStoreOwner",
                        ViewModelStoreOwner::class.java
                    )
        check(ownersReady) { "ViewTree owners unavailable, fallback to legacy settings" }
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        addView(
            composeView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )
    }

    fun setContent(content: @Composable () -> Unit) {
        composeView.setContent(content)
    }

    private fun setOwnerTag(ownerClassName: String, ownerInterface: Class<*>): Boolean {
        return runCatching {
            val ownerClass = Class.forName(ownerClassName)
            ownerClass.getMethod("set", View::class.java, ownerInterface)
                .invoke(null, this, this)
        }.onFailure {
            Log.e("CouiSettings", "Unable to set $ownerClassName", it)
        }.isSuccess
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // Dialog 的父布局可能给 UNSPECIFIED；COUI Scaffold 要求有界宽高。
        val width = MeasureSpec.getSize(widthMeasureSpec)
            .takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val height = MeasureSpec.getSize(heightMeasureSpec)
            .takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
        )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
    }

    override fun onDetachedFromWindow() {
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        super.onDetachedFromWindow()
    }
}
