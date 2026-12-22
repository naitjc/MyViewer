@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.chen.myviewer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chen.myviewer.source.SourcePreference
import com.chen.myviewer.source.SourceRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONArray

@Composable
internal fun SourceSettingsScreen(repository: SourceRepository, sourceId: String, dismiss: () -> Unit) {
    var settings by remember { mutableStateOf<List<SourcePreference>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(sourceId) {
        try { settings = repository.settings(sourceId) }
        catch (exception: CancellationException) { throw exception }
        catch (exception: Exception) { error = exception.message }
        finally { loading = false }
    }
    fun update(setting: SourcePreference, value: Any) {
        val replacement = setting.copy(value = value)
        scope.launch {
            try {
                repository.setPreference(sourceId, replacement)
                settings = settings.map { if (it.key == setting.key) replacement else it }
                error = null
            } catch (exception: CancellationException) { throw exception }
            catch (exception: Exception) { error = exception.message }
        }
    }
    BackHandler(onBack = dismiss)
    Column(Modifier.fillMaxSize()) {
        DetailTopBar(
            title = "漫画源设置",
            backDescription = "返回",
            onBack = dismiss,
            actions = {
                TextButton(onClick = dismiss) { Text("完成") }
            }
        )
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            error?.let {
                StatusBanner(
                    message = it,
                    tone = BannerTone.Error,
                    actionLabel = "关闭提示",
                    onAction = { error = null },
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            when {
                loading -> Box(
                    Modifier.fillMaxWidth().heightIn(min = 200.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
                settings.isEmpty() && error == null -> Box(
                    Modifier.fillMaxWidth().heightIn(min = 320.dp)
                ) {
                    EmptyState(
                        "这个漫画源没有可调整的设置",
                        "返回后即可直接浏览漫画。",
                        Icons.Outlined.Tune
                    )
                }
                else -> Column(
                    Modifier.fillMaxWidth().padding(AppDimens.ScreenPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    settings.forEach { setting ->
                        AppCard(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                when (setting.kind) {
                                    "switch" -> SettingSwitchRow(
                                        title = setting.title,
                                        caption = null,
                                        checked = setting.value as Boolean,
                                        onCheckedChange = { update(setting, it) }
                                    )
                                    "text" -> {
                                        var value by remember(setting.key) { mutableStateOf(setting.value.toString()) }
                                        val changed = value != setting.value.toString()
                                        OutlinedTextField(
                                            value = value,
                                            onValueChange = { value = it },
                                            label = { Text(setting.title) },
                                            shape = RoundedCornerShape(AppDimens.SmallRadius),
                                            modifier = Modifier.fillMaxWidth(),
                                            singleLine = true
                                        )
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            if (!changed) {
                                                Icon(
                                                    Icons.Outlined.Check,
                                                    null,
                                                    Modifier.size(14.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    "已保存",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(Modifier.width(12.dp))
                                            }
                                            FilledTonalButton(
                                                onClick = { update(setting, value) },
                                                enabled = changed,
                                                shape = RoundedCornerShape(50),
                                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp)
                                            ) { Text("保存") }
                                        }
                                    }
                                    "select" -> {
                                        var expanded by remember { mutableStateOf(false) }
                                        Text(setting.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Box(Modifier.fillMaxWidth()) {
                                            OutlinedButton(
                                                onClick = { expanded = true },
                                                shape = RoundedCornerShape(AppDimens.SmallRadius),
                                                modifier = Modifier.fillMaxWidth(),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                                            ) {
                                                Text(
                                                    setting.choices.firstOrNull { it.second == setting.value }?.first ?: setting.value.toString(),
                                                    Modifier.weight(1f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Icon(Icons.Outlined.ArrowDropDown, null, Modifier.size(20.dp))
                                            }
                                            DropdownMenu(expanded, { expanded = false }) {
                                                setting.choices.forEach { (label, value) ->
                                                    DropdownMenuItem(
                                                        text = { Text(label) },
                                                        trailingIcon = {
                                                            if (setting.value == value) Icon(Icons.Outlined.Check, null, Modifier.size(18.dp))
                                                        },
                                                        onClick = { expanded = false; update(setting, value) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    "multi-select" -> {
                                        val selected = (setting.value as JSONArray).let { array -> List(array.length()) { array.getString(it) } }
                                        Text(setting.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            setting.choices.forEach { (label, value) ->
                                                val isSelected = value.toString() in selected
                                                FilterChip(
                                                    selected = isSelected,
                                                    onClick = {
                                                        val next = if (isSelected) selected - value.toString() else selected + value.toString()
                                                        update(setting, JSONArray(next))
                                                    },
                                                    label = { Text(label) },
                                                    leadingIcon = if (isSelected) ({ Icon(Icons.Outlined.Check, null, Modifier.size(16.dp)) }) else null,
                                                    shape = RoundedCornerShape(50),
                                                    colors = shelfChipColors(),
                                                    border = shelfChipBorder(isSelected)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
