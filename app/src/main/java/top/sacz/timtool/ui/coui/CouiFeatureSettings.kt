package top.sacz.timtool.ui.coui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itos.coui.layout.CouiPageColors
import com.itos.coui.layout.CouiPageDefaults
import com.itos.coui.layout.Divider
import com.itos.coui.layout.Group
import com.itos.coui.layout.Item
import com.itos.coui.slider.Slider
import com.itos.coui.switch.Switch
import com.itos.coui.text.CouiTextKind
import com.itos.coui.text.Text
import com.itos.coui.textfield.TextField
import com.itos.coui.theme.CouiTheme
import androidx.compose.material3.Text as MaterialText
import top.sacz.timtool.R
import top.sacz.timtool.hook.item.chat.MessageBubblesRounded
import top.sacz.timtool.hook.item.chat.ShowMessageTime
import top.sacz.timtool.hook.item.chat.rereading.MessageRereadingConfig
import top.sacz.timtool.hook.util.ToastTool
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val CouiErrorColor = Color(0xFFD93025)

@Composable
private fun SliderSetting(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    colors: CouiPageColors
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                kind = CouiTextKind.ItemTitle,
                color = colors.title,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueText,
                kind = CouiTextKind.ItemValue,
                color = colors.summary
            )
        }
        Spacer(Modifier.height(4.dp))
        Slider(
            modifier = Modifier.fillMaxWidth(),
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            steps = steps
        )
    }
}

@Composable
internal fun MessageRereadingSettings() {
    val colors = CouiPageDefaults.themeColors()
    var size by remember { mutableFloatStateOf(MessageRereadingConfig.getSize()) }
    var doubleClick by remember { mutableStateOf(MessageRereadingConfig.isDoubleClickMode()) }
    val latestSize by rememberUpdatedState(size)
    DisposableEffect(Unit) {
        onDispose { MessageRereadingConfig.setSize(latestSize) }
    }

    Group(title = "复读设置", colors = colors) {
        SliderSetting(
            title = stringResource(R.string.repeat_icon_size),
            valueText = "${size.roundToInt()} dp",
            value = size,
            valueRange = 1f..100f,
            steps = 98,
            onValueChange = { size = it },
            onValueChangeFinished = { MessageRereadingConfig.setSize(size) },
            colors = colors
        )
        Divider()
        Item(
            title = {
                Text(
                    text = stringResource(R.string.double_click_repeat),
                    kind = CouiTextKind.ItemTitle,
                    color = colors.title
                )
            },
            summary = {
                Text(
                    text = "连续点击两次 +1 按钮才会触发复读",
                    kind = CouiTextKind.ItemSummary,
                    color = colors.summary
                )
            },
            trailing = {
                Switch(
                    checked = doubleClick,
                    onCheckedChange = {
                        doubleClick = it
                        MessageRereadingConfig.setDoubleClickMode(it)
                    }
                )
            }
        )
    }
}

@Composable
internal fun ShowMessageTimeSettings(item: ShowMessageTime) {
    val colors = CouiPageDefaults.themeColors()
    val dark = CouiTheme.isDark
    var format by remember { mutableStateOf(item.format) }
    var size by remember { mutableIntStateOf(item.size) }
    var colorful by remember { mutableStateOf(item.colorful) }
    var colorHex by remember { mutableStateOf(item.colorHex) }
    var formatValid by remember {
        mutableStateOf(runCatching { SimpleDateFormat(item.format, Locale.CHINA) }.isSuccess)
    }
    var colorValid by remember {
        mutableStateOf(
            colorHex.isBlank() ||
                    runCatching { android.graphics.Color.parseColor(colorHex) }.isSuccess
        )
    }
    val latestFormat by rememberUpdatedState(format)
    val latestSize by rememberUpdatedState(size)
    val latestColorful by rememberUpdatedState(colorful)
    val latestColorHex by rememberUpdatedState(colorHex)
    DisposableEffect(Unit) {
        onDispose {
            if (runCatching { SimpleDateFormat(latestFormat, Locale.CHINA) }.isSuccess) {
                item.format = latestFormat
            }
            item.size = latestSize
            item.colorful = latestColorful
            if (latestColorHex.isBlank() ||
                runCatching { android.graphics.Color.parseColor(latestColorHex) }.isSuccess
            ) {
                item.colorHex = latestColorHex.trim()
            }
        }
    }

    val previewTime = remember(format, formatValid) {
        val pattern = if (formatValid) format else "HH:mm:ss"
        runCatching { SimpleDateFormat(pattern, Locale.CHINA).format(Date()) }
            .getOrDefault("12:34:56")
    }
    val infiniteTransition = rememberInfiniteTransition(label = "timeColorPreview")
    val hue by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "timeColorHue"
    )
    val previewColor = when {
        colorful -> Color(
            android.graphics.Color.HSVToColor(
                floatArrayOf(
                    hue,
                    if (dark) 0.85f else 1f,
                    if (dark) 1f else 0.75f
                )
            )
        )
        colorValid && colorHex.isNotBlank() -> runCatching {
            Color(android.graphics.Color.parseColor(colorHex))
        }.getOrDefault(colors.title)
        else -> colors.title
    }

    Group(title = "效果预览", colors = colors) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            MaterialText(
                text = previewTime,
                color = previewColor,
                fontSize = size.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }

    Group(title = "时间显示", colors = colors) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text(
                text = stringResource(R.string.time_format),
                kind = CouiTextKind.ItemTitle,
                color = colors.title
            )
            Spacer(Modifier.height(4.dp))
            TextField(
                value = format,
                onValueChange = { newFormat ->
                    format = newFormat
                    formatValid =
                        runCatching { SimpleDateFormat(newFormat, Locale.CHINA) }.isSuccess
                    if (formatValid) item.format = newFormat
                },
                placeholder = "HH:mm:ss",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
            )
            if (!formatValid) {
                Text(
                    text = "时间格式无效，例如：HH:mm:ss",
                    kind = CouiTextKind.ItemSummary,
                    color = CouiErrorColor
                )
            }
        }
        Divider()
        SliderSetting(
            title = stringResource(R.string.time_size),
            valueText = "${size}dp",
            value = size.toFloat(),
            valueRange = 1f..48f,
            steps = 46,
            onValueChange = { size = it.roundToInt() },
            onValueChangeFinished = { item.size = size },
            colors = colors
        )
    }

    Group(title = "颜色", colors = colors) {
        Item(
            title = {
                Text(
                    text = stringResource(R.string.time_colorful),
                    kind = CouiTextKind.ItemTitle,
                    color = colors.title
                )
            },
            summary = {
                Text(
                    text = "颜色随时间循环变化",
                    kind = CouiTextKind.ItemSummary,
                    color = colors.summary
                )
            },
            trailing = {
                Switch(
                    checked = colorful,
                    onCheckedChange = {
                        colorful = it
                        item.colorful = it
                    }
                )
            }
        )
        if (!colorful) {
            Divider()
            Item(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.time_color),
                            kind = CouiTextKind.ItemTitle,
                            color = colors.title
                        )
                        if (!colorValid) {
                            Text(
                                text = "颜色格式无效",
                                kind = CouiTextKind.ItemSummary,
                                color = CouiErrorColor
                            )
                        }
                    }
                },
                summary = {
                    Text(
                        text = stringResource(R.string.time_color_hint),
                        kind = CouiTextKind.ItemSummary,
                        color = colors.summary
                    )
                },
                trailing = {
                    TextField(
                        value = colorHex,
                        onValueChange = { newValue ->
                            colorHex = newValue
                            val parsed = newValue.isBlank() || runCatching {
                                android.graphics.Color.parseColor(newValue)
                            }.isSuccess
                            colorValid = parsed
                            if (parsed) item.colorHex = newValue.trim()
                        },
                        modifier = Modifier.width(136.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        textStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp
                        ),
                        placeholder = "#RRGGBB"
                    )
                }
            )
        }
    }
}

@Composable
internal fun MessageBubblesRoundedSettings(item: MessageBubblesRounded) {
    val colors = CouiPageDefaults.themeColors()
    val dark = CouiTheme.isDark
    val labels = listOf(
        stringResource(R.string.me_daytime_bubble),
        stringResource(R.string.me_dark_bubble),
        stringResource(R.string.target_daytime_bubble),
        stringResource(R.string.target_dark_bubble)
    )
    var radii by remember { mutableIntStateOf(item.uiGetRadii()) }
    var hexColors by remember {
        mutableStateOf(labels.associateWith { String.format("#%08X", item.uiGetColor(it)) })
    }
    var invalidLabels by remember { mutableStateOf(emptySet<String>()) }
    val latestRadii by rememberUpdatedState(radii)
    DisposableEffect(Unit) {
        onDispose { item.uiSetRadii(latestRadii) }
    }

    val previewLabel = if (dark) labels[1] else labels[0]
    val previewColor = runCatching {
        Color(android.graphics.Color.parseColor(hexColors[previewLabel]))
    }.getOrElse {
        Color(item.uiGetColor(previewLabel))
    }

    Group(title = "气泡预览", colors = colors) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(radii.dp))
                        .background(previewColor)
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.message_bubbles_rounded_text),
                        kind = CouiTextKind.ItemTitle,
                        color = Color.White
                    )
                }
            }
        }
        SliderSetting(
            title = "圆角",
            valueText = "${radii}dp",
            value = radii.toFloat(),
            valueRange = 0f..50f,
            steps = 49,
            onValueChange = { radii = it.roundToInt() },
            onValueChangeFinished = { item.uiSetRadii(radii) },
            colors = colors
        )
    }

    Group(title = "颜色", colors = colors) {
        labels.forEachIndexed { index, label ->
            val value = hexColors[label].orEmpty()
            val valid = label !in invalidLabels
            Item(
                title = {
                    Column {
                        Text(text = label, kind = CouiTextKind.ItemTitle, color = colors.title)
                        if (!valid) {
                            Text(
                                text = "颜色格式无效",
                                kind = CouiTextKind.ItemSummary,
                                color = CouiErrorColor
                            )
                        }
                    }
                },
                trailing = {
                    TextField(
                        value = value,
                        onValueChange = { newValue ->
                            hexColors = hexColors + (label to newValue)
                            val parsed = runCatching {
                                android.graphics.Color.parseColor(newValue)
                            }.isSuccess
                            invalidLabels = if (parsed) {
                                invalidLabels - label
                            } else {
                                invalidLabels + label
                            }
                            if (parsed) item.uiSetColor(label, newValue)
                        },
                        modifier = Modifier.width(136.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        textStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp
                        ),
                        placeholder = "#RRGGBB"
                    )
                }
            )
            if (index != labels.lastIndex) Divider()
        }
    }

    Group(colors = colors) {
        Item(
            title = {
                Text(
                    text = "恢复默认颜色与圆角",
                    kind = CouiTextKind.ItemTitle,
                    color = colors.title
                )
            },
            onClick = {
                item.uiResetConfig()
                radii = 0
                hexColors = labels.associateWith {
                    String.format("#%08X", item.uiGetColor(it))
                }
                invalidLabels = emptySet()
                ToastTool.show("已恢复默认")
            }
        )
    }
}
