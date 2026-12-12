package top.sacz.timtool.ui.coui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.itos.coui.effect.couiButtonFeedback
import androidx.compose.material3.Icon
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider
import com.itos.coui.layout.Group
import com.itos.coui.layout.Item
import com.itos.coui.layout.Scaffold
import com.itos.coui.shape.CouiShape
import com.itos.coui.switch.Switch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.theme.CouiTheme
import com.itos.coui.topappbar.TopAppBar
import top.sacz.timtool.BuildConfig
import top.sacz.timtool.R
import top.sacz.timtool.hook.HookEnv
import top.sacz.timtool.hook.core.HookItemLoader
import top.sacz.timtool.hook.item.chat.MessageBubblesRounded
import top.sacz.timtool.hook.item.chat.MessageRereading
import top.sacz.timtool.hook.item.chat.ShowMessageTime
import top.sacz.timtool.net.HttpClient
import top.sacz.timtool.net.entity.UpdateInfo
import top.sacz.timtool.ui.adapter.SettingUIItemManger
import top.sacz.timtool.ui.bean.Category
import top.sacz.timtool.ui.bean.ItemUI
import top.sacz.timtool.util.TimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun CouiSettingsTheme(content: @Composable () -> Unit) {
    CouiTheme(darkTheme = isSystemInDarkTheme(), content = content)
}

@Composable
internal fun CouiSettingsScreen(
    controller: SettingsController,
    onDismiss: () -> Unit
) {
    AnimatedContent(
        targetState = controller.page,
        transitionSpec = {
            if (controller.forward) {
                (slideInHorizontally(initialOffsetX = { it / 4 }) + fadeIn()) togetherWith
                        (slideOutHorizontally(targetOffsetX = { -it / 4 }) + fadeOut())
            } else {
                (slideInHorizontally(initialOffsetX = { -it / 4 }) + fadeIn()) togetherWith
                        (slideOutHorizontally(targetOffsetX = { it / 4 }) + fadeOut())
            }
        },
        label = "coui-settings"
    ) { page ->
        when (page) {
            SettingsPage.Root -> RootSettingsPage(controller, onDismiss)
            SettingsPage.UpdateLog -> UpdateLogSettingsPage(controller, onDismiss)
            is SettingsPage.CategoryPage -> CategorySettingsPage(controller, page, onDismiss)
            is SettingsPage.FeaturePage -> FeatureSettingsPage(controller, page, onDismiss)
        }
    }
}

@Composable
private fun RootSettingsPage(controller: SettingsController, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = CouiPageDefaults.themeColors()
    val groups = remember { SettingUIItemManger().parseHookItemAsUI() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${stringResource(R.string.module_name)} ${BuildConfig.VERSION_NAME}",
                            kind = CouiTextKind.TopBar,
                            textAlign = TextAlign.Center
                        )
                        val host = listOfNotNull(
                            HookEnv.getAppName(),
                            HookEnv.getVersionName()
                        ).joinToString(" ")
                        if (host.isNotBlank()) {
                            Text(
                                text = host,
                                kind = CouiTextKind.ItemSummary,
                                color = colors.summary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                },
                navigationIcon = { CouiBackButton(onClick = onDismiss) },
                actions = { Spacer(Modifier.size(48.dp)) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().consumeWindowInsets(padding),
            contentPadding = padding
        ) {
            groups.forEach { parent ->
                item(key = "coui-group-${parent.parentTitle}") {
                    Group(title = parent.parentTitle, colors = colors) {
                        parent.categoryList.forEachIndexed { index, category ->
                            CategoryRow(category, colors) {
                                controller.openCategory(parent.parentTitle, category)
                            }
                            if (index != parent.categoryList.lastIndex) Divider()
                        }
                    }
                }
            }
            item {
                Group(title = "关于", colors = colors) {
                    Item(
                        title = { Text(text = "更新日志", kind = CouiTextKind.ItemTitle, color = colors.title) },
                        onClick = { controller.openUpdateLog() }
                    )
                    Divider()
                    Item(
                        title = {
                            Text(text = "Telegram 频道", kind = CouiTextKind.ItemTitle, color = colors.title)
                        },
                        onClick = { openUrl(context, "https://t.me/timtool") }
                    )
                    Divider()
                    Item(
                        title = { Text(text = "GitHub", kind = CouiTextKind.ItemTitle, color = colors.title) },
                        onClick = { openUrl(context, "https://github.com/suzhelan/TimTool") }
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun UpdateLogSettingsPage(controller: SettingsController, onDismiss: () -> Unit) {
    val colors = CouiPageDefaults.themeColors()
    var logText by remember { mutableStateOf("加载中…") }
    LaunchedEffect(Unit) {
        logText = withContext(Dispatchers.IO) {
            runCatching {
                val response = HttpClient.updateApi.getUpdateLog(0).execute()
                val data = response.body()?.data
                if (data.isNullOrEmpty()) "暂无更新日志" else formatUpdateLog(data)
            }.getOrElse {
                "获取更新日志失败：${it.message ?: "网络错误"}"
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = "历史更新日志", kind = CouiTextKind.TopBar) },
                navigationIcon = {
                    CouiBackButton {
                        if (controller.back()) onDismiss()
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .consumeWindowInsets(padding)
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            SelectionContainer {
                Text(
                    text = logText,
                    kind = CouiTextKind.ItemTitle,
                    color = colors.title
                )
            }
        }
    }
}

private fun formatUpdateLog(updateInfoList: List<UpdateInfo>): String {
    val builder = StringBuilder()
    updateInfoList.forEach { updateInfo ->
        builder.append("v").append(updateInfo.versionName).append(" - ")
            .append(TimeUtils.formatTime(updateInfo.time)).append("\n")
        builder.append(updateInfo.updateLog).append("\n\n----------------\n\n")
    }
    return builder.toString()
}

@Composable
private fun CategoryRow(
    category: Category,
    colors: com.itos.coui.layout.CouiPageColors,
    onClick: () -> Unit
) {
    Item(
        title = { Text(text = category.title, kind = CouiTextKind.ItemTitle, color = colors.title) },
        summary = {
            Text(
                text = "${category.items.size} 项功能",
                kind = CouiTextKind.ItemSummary,
                color = colors.summary
            )
        },
        trailing = {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = CouiTheme.colorScheme.onSurface
            )
        },
        onClick = onClick
    )
}

@Composable
private fun CategorySettingsPage(
    controller: SettingsController,
    page: SettingsPage.CategoryPage,
    onDismiss: () -> Unit
) {
    val colors = CouiPageDefaults.themeColors()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = page.category.title, kind = CouiTextKind.TopBar) },
                navigationIcon = {
                    CouiBackButton {
                        if (controller.back()) onDismiss()
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().consumeWindowInsets(padding),
            contentPadding = padding
        ) {
            item {
                Group(title = page.parentTitle, colors = colors) {
                    page.category.items.forEachIndexed { index, itemUI ->
                        FeatureRow(controller, page, itemUI, colors)
                        if (index != page.category.items.lastIndex) Divider()
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun FeatureRow(
    controller: SettingsController,
    page: SettingsPage.CategoryPage,
    itemUI: ItemUI,
    colors: com.itos.coui.layout.CouiPageColors
) {
    val hookItem = itemUI.switchFunctionHookItem
    var checked by remember(hookItem) { mutableStateOf(hookItem.isEnabled) }
    val hasSettings = hookItem is MessageRereading ||
            hookItem is ShowMessageTime ||
            hookItem is MessageBubblesRounded

    val summaryContent: (@Composable () -> Unit)? = if (itemUI.desc.isNullOrBlank()) {
        null
    } else {
        { Text(text = itemUI.desc!!, kind = CouiTextKind.ItemSummary, color = colors.summary) }
    }
    val rowClick: (() -> Unit)? = if (hasSettings) {
        { controller.openFeature(page.parentTitle, page.category, itemUI) }
    } else {
        null
    }

    Item(
        title = { Text(text = itemUI.title, kind = CouiTextKind.ItemTitle, color = colors.title) },
        summary = summaryContent,
        trailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Switch(
                    checked = checked,
                    onCheckedChange = { enabled ->
                        checked = enabled
                        hookItem.isEnabled = enabled
                        hookItem.startLoad()
                        HookItemLoader().saveConfig()
                    }
                )
                if (hasSettings) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = CouiTheme.colorScheme.onSurface
                    )
                }
            }
        },
        onClick = rowClick
    )
}

@Composable
private fun FeatureSettingsPage(
    controller: SettingsController,
    page: SettingsPage.FeaturePage,
    onDismiss: () -> Unit
) {
    val item = page.item.switchFunctionHookItem

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = page.item.title, kind = CouiTextKind.TopBar) },
                navigationIcon = {
                    CouiBackButton {
                        if (controller.back()) onDismiss()
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .consumeWindowInsets(padding)
        ) {
            when (item) {
                is MessageRereading -> MessageRereadingSettings()
                is ShowMessageTime -> ShowMessageTimeSettings(item)
                is MessageBubblesRounded -> MessageBubblesRoundedSettings(item)
                else -> Unit
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun CouiBackButton(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CouiShape(24.dp, 2f))
            .couiButtonFeedback(CouiTheme.isDark, interaction, true)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "返回",
            modifier = Modifier.size(24.dp),
            tint = CouiTheme.colorScheme.onSurface
        )
    }
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }
}
