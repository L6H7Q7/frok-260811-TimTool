package top.sacz.timtool.hook.item.chat

import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.ComponentName
import android.content.pm.PackageManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import org.json.JSONArray
import org.json.JSONObject
import top.sacz.timtool.hook.base.BaseSwitchFunctionHookItem
import top.sacz.timtool.hook.core.annotation.HookItem
import top.sacz.timtool.hook.util.ToastTool
import top.sacz.timtool.hook.util.callMethod
import top.sacz.xphelper.util.ActivityTools
import top.sacz.xphelper.util.ConfigUtils
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.WeakHashMap

/** Open a tapped Ark share card in a selected installed app. */
@HookItem("辅助功能/聊天/小程序与分享卡片跳转App")
class MiniAppDirectJump : BaseSwitchFunctionHookItem() {

    private data class AppRule(
        val packages: String, val pattern: String, val resolveShortUrl: Boolean,
        val preferred: String = ""
    ) {
        // Only route an original web URL to the configured target, never to a fallback.
        fun directTarget(url: String): String? {
            if (preferred.isBlank() || preferred !in candidates()) return null
            val uri = runCatching { URI(url) }.getOrNull() ?: return null
            if (uri.scheme !in listOf("http", "https") || uri.rawUserInfo != null || uri.port != -1) return null
            val host = uri.host?.lowercase() ?: return null
            val bili = host == "b23.tv" || listOf("bilibili.com", "bilibili.tv", "bilibili.cn")
                .any { host == it || host.endsWith(".$it") }
            if (preferred in listOf("com.bilibili.app.in", "com.example.piliplus", "tv.danmaku.bili",
                    "tv.danmaku.bilibilihd", "com.bilibili.app.blue", "com.bstar.intl") && !bili) return null
            return preferred
        }

        fun candidates(): List<String> {
            val names = packages.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            return if (preferred in names) listOf(preferred) + (names - preferred) else names
        }
    }
    private val international = "com.bilibili.app.in"
    private data class TouchStart(val x: Float, val y: Float, val downTime: Long)

    private val config get() = ConfigUtils("MiniAppDirectJump")
    private val cardDataByView = WeakHashMap<View, String>()
    private val touchStarts = WeakHashMap<View, TouchStart>()

    private val oldBiliPackages =
        "tv.danmaku.bili,com.bilibili.app.in,tv.danmaku.bilibilihd,com.bilibili.app.blue"
    private val biliPackages =
        "com.example.piliplus,tv.danmaku.bili,com.bilibili.app.in,tv.danmaku.bilibilihd,com.bilibili.app.blue,com.bstar.intl"
    private val oldBiliPattern = "https?:\\\\?/\\\\?/((b23\\.tv)|([\\w.]*bilibili\\.com))[^\\\" ]*"
    private val biliPattern = "https?:\\\\?/\\\\?/((b23\\.tv)|([\\w.]*bilibili\\.(com|tv|cn)))[^\\\" ]*"

    private fun defaultRules() = listOf(
        AppRule(biliPackages, biliPattern, true, international),
        AppRule("com.xingin.xhs", "(?<=\\\"jumpUrl\\\":\\\")https?:\\\\?/\\\\?/[^\\\"]*", false),
        AppRule("com.coolapk.market", "(?<=\\\"jumpUrl\\\":\\\")https?:\\\\?/\\\\?/[^\\\"]*", false),
        AppRule("com.zhihu.android", "(?<=\\\"jumpUrl\\\":\\\")https?:\\\\?/\\\\?/[^\\\"]*", false)
    )

    private fun rules(): List<AppRule> {
        val stored = config.getString("rules", "")
        if (stored.isEmpty()) return defaultRules()
        val parsed = runCatching {
            val array = JSONArray(stored)
            (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                AppRule(item.getString("packages"), item.getString("pattern"), item.optBoolean("resolveShortUrl"),
                    item.optString("preferred", if (item.getString("packages") == biliPackages &&
                        item.getString("pattern") == biliPattern) international else ""))
            }
        }.getOrDefault(defaultRules())
        // Upgrade an unchanged saved v3 default without overwriting custom rules.
        val upgraded = parsed.map { rule ->
            when {
                rule.packages == oldBiliPackages && rule.pattern == oldBiliPattern ->
                    rule.copy(packages = biliPackages, pattern = biliPattern, preferred = international)
                else -> rule
            }
        }
        if (upgraded != parsed) saveRules(upgraded)
        return upgraded
    }

    private fun saveRules(rules: List<AppRule>) {
        val array = JSONArray()
        rules.forEach { rule ->
            array.put(JSONObject().put("packages", rule.packages).put("pattern", rule.pattern)
                .put("resolveShortUrl", rule.resolveShortUrl).put("preferred", rule.preferred))
        }
        config.put("rules", array.toString())
    }

    override fun getTip() = "轻点分享卡片直接跳转 App；点击此项选择首选应用及设置匹配规则"

    override fun getOnClickListener() = View.OnClickListener { view -> showSettings(view) }

    private fun showSettings(view: View) {
        val ctx = view.context
        val density = ctx.resources.displayMetrics.density
        val padding = (16 * density).toInt()
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding, padding, padding)
        }
        data class RuleEditor(val root: LinearLayout, val packages: EditText, val pattern: EditText, val shortUrl: CheckBox,
                              var preferred: String)
        val editors = mutableListOf<RuleEditor>()

        fun addEditor(rule: AppRule) {
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            val packages = EditText(ctx).apply {
                hint = "应用包名，多个用英文逗号分隔"
                setSingleLine(true)
                setText(rule.packages)
            }
            val pattern = EditText(ctx).apply {
                hint = "从卡片 JSON 匹配链接的正则表达式"
                setText(rule.pattern)
            }
            val shortUrl = CheckBox(ctx).apply {
                text = "常规跳转时展开短链接（首选应用直接接收原链接）"
                isChecked = rule.resolveShortUrl
            }
            val editor = RuleEditor(row, packages, pattern, shortUrl, rule.preferred)
            val pm = ctx.packageManager
            fun installed(name: String) = runCatching {
                pm.getApplicationInfo(name, 0).takeIf { it.enabled }
            }.getOrNull()
            val picker = Button(ctx).apply { isAllCaps = false }
            fun refreshPicker() {
                val name = editor.preferred
                val app = if (name.isBlank()) null else installed(name)
                val label = when {
                    name.isBlank() -> "自动选择（按包名顺序）"
                    app == null -> "$name（不可用，自动回退）"
                    name == international -> "${app.loadLabel(pm)}（国际版）"
                    else -> app.loadLabel(pm)
                }
                picker.text = "首选应用：$label  ▾"
            }
            refreshPicker()
            picker.setOnClickListener {
                val names = rule.copy(packages = packages.text.toString(), preferred = "").candidates()
                val apps = names.mapNotNull { installed(it) }
                val labels = listOf("自动选择（按包名顺序）") + apps.map {
                    val suffix = if (it.packageName == international) "（国际版）" else ""
                    "${it.loadLabel(pm)}$suffix\n${it.packageName}"
                }
                val adapter = object : ArrayAdapter<String>(ctx,
                    android.R.layout.simple_list_item_single_choice, labels) {
                    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                        val item = super.getView(position, convertView, parent) as TextView
                        val icon = apps.getOrNull(position - 1)?.loadIcon(pm)
                        icon?.setBounds(0, 0, padding * 2, padding * 2)
                        item.setCompoundDrawablesRelative(icon, null, null, null)
                        item.compoundDrawablePadding = padding
                        item.isSingleLine = false
                        item.maxLines = 3
                        return item
                    }
                }
                val checked = apps.indexOfFirst { it.packageName == editor.preferred } + 1
                AlertDialog.Builder(ctx)
                    .setTitle(if (apps.isEmpty()) "未找到已安装的候选应用" else "选择首选应用")
                    .setSingleChoiceItems(adapter, checked) { dialog, index ->
                        editor.preferred = apps.getOrNull(index - 1)?.packageName.orEmpty()
                        refreshPicker()
                        dialog.dismiss()
                    }
                    .setNegativeButton("取消", null).show()
            }
            val remove = Button(ctx).apply {
                text = "删除这条规则"
                setOnClickListener {
                    container.removeView(row)
                    editors.remove(editor)
                }
            }
            row.addView(picker)
            row.addView(packages)
            row.addView(pattern)
            row.addView(shortUrl)
            row.addView(remove)
            container.addView(row)
            editors.add(editor)
        }

        rules().forEach(::addEditor)
        val add = Button(ctx).apply {
            text = "添加规则"
            setOnClickListener { addEditor(AppRule("", "", false)) }
        }
        container.addView(add)
        val scroll = ScrollView(ctx).apply { addView(container) }
        AlertDialog.Builder(ctx).setTitle("卡片跳转 App")
            .setView(scroll)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存") { _, _ ->
                val updated = editors.map {
                    val rule = AppRule(it.packages.text.toString().trim(), it.pattern.text.toString().trim(), it.shortUrl.isChecked)
                    rule.copy(preferred = it.preferred.takeIf { name -> name in rule.candidates() }.orEmpty())
                }.filter { it.packages.isNotEmpty() && it.pattern.isNotEmpty() }
                if (updated.any { runCatching { Regex(it.pattern) }.isFailure }) {
                    ToastTool.show("正则表达式无效，配置未保存")
                } else {
                    saveRules(updated)
                    ToastTool.show("跳转配置已保存")
                }
            }.show()
    }

    override fun loadHook(loader: ClassLoader) {
        val componentClass = loader.loadClass(
            "com.tencent.mobileqq.aio.msglist.holder.component.ark.AIOArkContentComponent"
        )
        val arkViewClass = loader.loadClass(
            "com.tencent.mobileqq.aio.msglist.holder.component.ark.view.ArkAppView"
        )
        val arkViewField = componentClass.getDeclaredField("H").apply { isAccessible = true }
        val bindCard = componentClass.declaredMethods.first {
            it.name == "C2" && it.parameterTypes.size == 4
        }
        hookAfter(bindCard) { param ->
            val cardView = arkViewField.get(param.thisObject) as? View ?: return@hookAfter
            val element = param.args[1]
            val data = runCatching {
                element.callMethod<Any>("getArkElement").callMethod<String>("getBytesData")
            }.getOrNull()
            cardDataByView.remove(cardView)
            if (!data.isNullOrBlank()) cardDataByView[cardView] = data
        }
        hookBefore(arkViewClass.getDeclaredMethod(
            "onTouch", View::class.java, MotionEvent::class.java
        )) { param ->
            val cardView = param.thisObject as View
            val event = param.args[1] as MotionEvent
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> touchStarts[cardView] = TouchStart(event.x, event.y, event.downTime)
                MotionEvent.ACTION_MOVE -> {
                    val start = touchStarts[cardView] ?: return@hookBefore
                    val slop = ViewConfiguration.get(cardView.context).scaledTouchSlop
                    if (kotlin.math.abs(event.x - start.x) > slop ||
                        kotlin.math.abs(event.y - start.y) > slop
                    ) touchStarts.remove(cardView)
                }
                MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> touchStarts.remove(cardView)
                MotionEvent.ACTION_UP -> {
                    val start = touchStarts.remove(cardView) ?: return@hookBefore
                    val slop = ViewConfiguration.get(cardView.context).scaledTouchSlop
                    if (event.downTime != start.downTime ||
                        kotlin.math.abs(event.x - start.x) > slop ||
                        kotlin.math.abs(event.y - start.y) > slop ||
                        event.eventTime - start.downTime >= ViewConfiguration.getLongPressTimeout()
                    ) return@hookBefore
                    val data = cardDataByView[cardView] ?: return@hookBefore
                    val matches = matchingRules(data)
                    if (matches.isEmpty()) return@hookBefore
                    val activity = ActivityTools.getTopActivity() ?: return@hookBefore
                    openCard(activity, matches)
                    param.result = true
                }
            }
        }
    }

    private fun matchingRules(data: String): List<Pair<AppRule, String>> = rules().mapNotNull { rule ->
            val result = runCatching { Regex(rule.pattern).find(data) }.getOrNull() ?: return@mapNotNull null
            val url = result.value.replace("\\/", "/").replace("&amp;", "&")
            if (!url.startsWith("http://") && !url.startsWith("https://")) return@mapNotNull null
            rule to url
        }

    private fun openCard(activity: Activity, matched: List<Pair<AppRule, String>>) {
        // Preserve rule priority. A failed hand-off uses the existing ordered path.
        val (first, original) = matched.first()
        val target = first.directTarget(original)
        if (target != null && openPreferred(activity, original, target)) return
        Thread {
            val candidates = matched.map { (rule, url) ->
                val resolved = if (rule.resolveShortUrl && Uri.parse(url).host == "b23.tv") {
                    runCatching { resolveUrl(url) }.getOrDefault(url)
                } else url
                resolved to rule.candidates()
            }
            activity.runOnUiThread {
                if (candidates.none { (url, packages) -> launchApp(activity, url, packages) }) {
                    ToastTool.show("没有已安装的应用可以打开此链接")
                }
            }
        }.start()
    }

    private fun openPreferred(activity: Activity, url: String, target: String): Boolean {
        if (activity.isFinishing || activity.isDestroyed) return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(target)
            val info = activity.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo ?: return false
            if (info.packageName != target || !info.exported || !info.enabled) return false
            intent.component = ComponentName(target, info.name)
            // A foreground tap authorizes one immutable launch of this exact component and URL.
            val flags = PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
            val launch = PendingIntent.getActivity(activity, 0, intent, flags) ?: return false
            launch.send()
            true
        } catch (_: PendingIntent.CanceledException) {
            false
        } catch (_: RuntimeException) {
            false
        }
    }

    private fun resolveUrl(url: String): String {
        var current = url
        repeat(3) {
            val connection = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 3000
                readTimeout = 3000
            }
            val next = try {
                if (connection.responseCode in 300..399) connection.getHeaderField("Location") else null
            } catch (_: Exception) {
                null
            } finally {
                connection.disconnect()
            }
            if (next.isNullOrBlank()) return current
            current = runCatching { URL(URL(current), next).toString() }.getOrDefault(current)
            if (!current.startsWith("https://") && !current.startsWith("http://")) return url
        }
        return current
    }

    private fun launchApp(activity: Activity, url: String, packages: List<String>): Boolean {
        for (packageName in packages) {
            try {
                activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply { setPackage(packageName) })
                return true
            } catch (_: ActivityNotFoundException) {
                // Try the next configured app.
            } catch (_: SecurityException) {
                // The app does not expose an activity for this URL.
            }
        }
        return false
    }
}
