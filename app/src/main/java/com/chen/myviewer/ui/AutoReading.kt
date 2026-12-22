package com.chen.myviewer.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chen.myviewer.data.ReaderSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

internal class AutoReadingState {
    var running by mutableStateOf(false); private set
    fun start() { running = true }
    fun stop() { running = false }
}

@Composable
internal fun AutoReadingEffect(
    state: AutoReadingState,
    mode: String,
    settings: ReaderSettings,
    ready: () -> Boolean,
    nextPage: () -> Boolean = { false },
    scroll: suspend (Float) -> Boolean = { false },
    finished: () -> Unit,
    flush: () -> Unit,
) {
    val currentReady by rememberUpdatedState(ready)
    val currentNext by rememberUpdatedState(nextPage)
    val currentScroll by rememberUpdatedState(scroll)
    val currentFinished by rememberUpdatedState(finished)
    val currentFlush by rememberUpdatedState(flush)
    val density = LocalDensity.current.density
    LaunchedEffect(state.running, mode, settings.autoPageSeconds, settings.autoScrollSpeed) {
        if (!state.running) return@LaunchedEffect
        try {
            if (mode == "PAGE") {
                while (isActive && state.running) {
                    while (!currentReady() && state.running) delay(100)
                    if (!state.running) break
                    delay(settings.autoPageSeconds.coerceIn(2, 60) * 1000L)
                    if (!state.running) break
                    if (!currentReady()) continue
                    if (!currentNext()) { state.stop(); currentFinished(); break }
                    withFrameNanos { }
                }
            } else {
                var previous = withFrameNanos { it }
                while (isActive && state.running) {
                    val now = withFrameNanos { it }
                    val elapsed = ((now - previous) / 1_000_000_000f).coerceIn(0f, .05f)
                    previous = now
                    if (!state.running) break
                    if (!currentReady()) continue
                    val distance = elapsed * settings.autoScrollSpeed.coerceIn(1, 10) * 10f * density
                    if (!currentScroll(distance)) { state.stop(); currentFinished(); break }
                }
            }
        } finally { currentFlush() }
    }
}

@Composable
internal fun AutoReadingSettings(settings: ReaderSettings, mode: String, onChange: (ReaderSettings) -> Unit, onStart: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SheetHeader("自动阅读")
        if (mode == "PAGE") {
            Text("翻页间隔 · ${settings.autoPageSeconds} 秒／页", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            ReaderSlider(settings.autoPageSeconds.toFloat(), { onChange(settings.copy(autoPageSeconds = it.roundToInt())) }, range = 2f..60f, steps = 57, valueLabel = "${settings.autoPageSeconds} 秒")
        } else {
            Text("滚动速度 · ${settings.autoScrollSpeed} 档", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            ReaderSlider(settings.autoScrollSpeed.toFloat(), { onChange(settings.copy(autoScrollSpeed = it.roundToInt())) }, range = 1f..10f, steps = 8, valueLabel = "${settings.autoScrollSpeed} 档")
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("慢", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("快", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Surface(
            shape = RoundedCornerShape(AppDimens.SmallRadius),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Outlined.Info, null, Modifier.padding(top = 2.dp).size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        if (mode == "PAGE") "每隔设定时间翻到下一页，末页再次前进时自动退出并标记已读完。"
                        else "匀速向下阅读，到达底部后自动退出并标记已读完。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "触摸画面即可暂停，也可使用画面下方的暂停按钮。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Button(
            onClick = onStart,
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Icon(Icons.Outlined.PlayArrow, null, Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text("开始自动阅读", fontWeight = FontWeight.SemiBold)
        }
    }
}
