package top.sacz.timtool.ui.coui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import top.sacz.timtool.ui.bean.Category
import top.sacz.timtool.ui.bean.ItemUI

internal sealed interface SettingsPage {
    data object Root : SettingsPage
    data object UpdateLog : SettingsPage
    data class CategoryPage(val parentTitle: String, val category: Category) : SettingsPage
    data class FeaturePage(
        val parentTitle: String,
        val category: Category,
        val item: ItemUI,
        val returnToRoot: Boolean = false
    ) : SettingsPage
}

internal class SettingsController {
    var page by mutableStateOf<SettingsPage>(SettingsPage.Root)
        private set

    var forward by mutableStateOf(true)
        private set

    /** 搜索框内容提升到 Controller，进出功能页后仍能保留搜索结果。 */
    var searchQuery by mutableStateOf("")

    fun openCategory(parentTitle: String, category: Category) {
        forward = true
        page = SettingsPage.CategoryPage(parentTitle, category)
    }

    fun openFeature(
        parentTitle: String,
        category: Category,
        item: ItemUI,
        returnToRoot: Boolean = false
    ) {
        forward = true
        page = SettingsPage.FeaturePage(parentTitle, category, item, returnToRoot)
    }

    fun openUpdateLog() {
        forward = true
        page = SettingsPage.UpdateLog
    }

    /**
     * 返回上一页；返回 true 表示当前已经在根页面，调用方可以关闭全屏设置页。
     */
    fun back(): Boolean {
        return when (val current = page) {
            SettingsPage.Root -> true
            SettingsPage.UpdateLog -> {
                forward = false
                page = SettingsPage.Root
                false
            }
            is SettingsPage.FeaturePage -> {
                forward = false
                page = if (current.returnToRoot) {
                    SettingsPage.Root
                } else {
                    SettingsPage.CategoryPage(current.parentTitle, current.category)
                }
                false
            }
            is SettingsPage.CategoryPage -> {
                forward = false
                page = SettingsPage.Root
                false
            }
        }
    }
}
