package com.hs117.mdeditor.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hs117.mdeditor.data.SettingsState
import com.hs117.mdeditor.data.SortMode
import com.hs117.mdeditor.data.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(settings: SettingsState, onBack: () -> Unit) {
    val prefs = settings.prefs

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            SettingsSection("外观") {
                LabeledDropdown(
                    label = "主题模式",
                    current = when (prefs.themeMode) {
                        ThemeMode.SYSTEM -> "跟随系统"
                        ThemeMode.LIGHT -> "浅色"
                        ThemeMode.DARK -> "深色"
                    },
                    options = listOf(
                        "跟随系统" to ThemeMode.SYSTEM,
                        "浅色" to ThemeMode.LIGHT,
                        "深色" to ThemeMode.DARK,
                    ),
                    onSelect = { settings.setThemeMode(it) },
                )
            }

            SettingsSection("编辑器") {
                FontSlider(
                    label = "编辑器字号",
                    value = prefs.editorFontSize,
                    onCommit = { settings.setEditorFontSize(it) },
                )
                SwitchRow(
                    label = "自动换行",
                    checked = prefs.wordWrap,
                    onChange = { settings.setWordWrap(it) },
                )
                SwitchRow(
                    label = "自动保存",
                    checked = prefs.autoSave,
                    onChange = { settings.setAutoSave(it) },
                )
                LabeledDropdown(
                    label = "文件排序",
                    current = when (prefs.sortMode) {
                        SortMode.NAME_ASC -> "名称 ↑"
                        SortMode.NAME_DESC -> "名称 ↓"
                        SortMode.TIME_DESC -> "修改时间 ↓"
                        SortMode.TIME_ASC -> "修改时间 ↑"
                    },
                    options = listOf(
                        "名称 ↑" to SortMode.NAME_ASC,
                        "名称 ↓" to SortMode.NAME_DESC,
                        "修改时间 ↓" to SortMode.TIME_DESC,
                        "修改时间 ↑" to SortMode.TIME_ASC,
                    ),
                    onSelect = { settings.setSortMode(it) },
                )
            }

            SettingsSection("预览") {
                FontSlider(
                    label = "预览字号",
                    value = prefs.previewFontSize,
                    onCommit = { settings.setPreviewFontSize(it) },
                )
            }

            SettingsSection("数据") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("最近文件", style = MaterialTheme.typography.bodyLarge)
                    TextButton(onClick = { settings.clearRecent() }) {
                        Text("清空（${prefs.recent.size} 条记录）")
                    }
                }
            }

            SettingsSection("关于") {
                Text("MD 编辑器 v1.0.0", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "基于 Kotlin + Jetpack Compose 的 Markdown 编辑器，支持文件管理、" +
                        "语法高亮编辑、实时预览、导出 HTML / PDF 等功能。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        content()
    }
}

@Composable
private fun <T> LabeledDropdown(
    label: String,
    current: String,
    options: List<Pair<String, T>>,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Column {
            TextButton(onClick = { expanded = true }) { Text(current) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { (name, value) ->
                    DropdownMenuItem(
                        text = { Text(name) },
                        leadingIcon = {
                            if (name == current) {
                                Icon(Icons.Default.Check, contentDescription = null)
                            }
                        },
                        onClick = {
                            onSelect(value)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FontSlider(label: String, value: Int, onCommit: (Int) -> Unit) {
    var local by remember(value) { mutableStateOf(value.toFloat()) }
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text("${local.toInt()} sp", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = local,
            onValueChange = { local = it },
            onValueChangeFinished = { onCommit(local.toInt()) },
            valueRange = 12f..24f,
            steps = 11,
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
