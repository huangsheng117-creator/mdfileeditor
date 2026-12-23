package com.hs117.mdeditor.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hs117.mdeditor.data.FileManager
import com.hs117.mdeditor.data.SettingsState
import com.hs117.mdeditor.ui.components.ConfirmDialog
import com.hs117.mdeditor.ui.components.InputDialog
import com.hs117.mdeditor.util.Export
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private var modeHintShown = false

private enum class EditorMode { EDIT, SPLIT, PREVIEW }

private data class Snapshot(val text: String, val sel: Int)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(filePath: String?, settings: SettingsState, onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current

    // 路径无效（导入失败或文件已被移动）：明确提示，不再显示空白编辑器
    if (filePath != null && !File(filePath).exists()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text("文件不存在或无法读取")
            Text(filePath)
            TextButton(onClick = onBack) { Text("返回") }
        }
        return
    }

    val prefs = settings.prefs
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val loadedFile = remember(filePath) { filePath?.let { File(it).takeIf(File::exists) } }
    var currentFile by remember { mutableStateOf(loadedFile) }
    var textState by remember(filePath) {
        mutableStateOf(TextFieldValue(loadedFile?.let { FileManager.readText(it) } ?: ""))
    }
    var lastSavedText by remember { mutableStateOf(textState.text) }
    var autoSaveTime by remember { mutableStateOf<String?>(null) }
    var mode by remember { mutableStateOf(EditorMode.EDIT) }

    var showUnsavedDialog by remember { mutableStateOf(false) }
    var showSaveAs by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var menuNeedsFile by remember { mutableStateOf(false) } // 记录点菜单时是否已保存

    // 撤销/重做（快照 + 防抖入栈）
    val undoStack = remember { androidx.compose.runtime.mutableStateListOf<Snapshot>() }
    val redoStack = remember { androidx.compose.runtime.mutableStateListOf<Snapshot>() }
    var pushedText by remember { mutableStateOf(textState.text) }
    LaunchedEffect(textState.text) {
        delay(500)
        if (textState.text != pushedText) {
            undoStack.add(Snapshot(pushedText, textState.selection.start))
            if (undoStack.size > 100) undoStack.removeAt(0)
            redoStack.clear()
            pushedText = textState.text
        }
    }

    // 打开文件记入最近
    LaunchedEffect(loadedFile) { loadedFile?.let { settings.addRecent(it.absolutePath) } }

    // 模式图标已合并为一个循环切换按钮，首次进入时提示用法
    LaunchedEffect(Unit) {
        if (!modeHintShown) {
            modeHintShown = true
            snackbar.showSnackbar("点击右上角图标切换 编辑 / 分屏 / 预览")
        }
    }

    // 自动保存（防抖 1.2s）
    LaunchedEffect(textState.text, currentFile) {
        val f = currentFile ?: return@LaunchedEffect
        if (prefs.autoSave && textState.text != lastSavedText) {
            delay(1200)
            FileManager.writeText(f, textState.text)
            lastSavedText = textState.text
            autoSaveTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        }
    }

    fun saveTo(file: File) {
        FileManager.writeText(file, textState.text)
        currentFile = file
        lastSavedText = textState.text
        settings.addRecent(file.absolutePath)
    }

    val tryBack = {
        if (textState.text != lastSavedText) showUnsavedDialog = true else onBack()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = tryBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    },
                    title = {
                        Text(
                            currentFile?.name ?: "未命名文档",
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        IconButton(onClick = {
                            val f = currentFile
                            if (f != null) {
                                saveTo(f)
                                scope.launchResult("已保存") { snackbar }
                            } else {
                                showSaveAs = true
                            }
                        }) {
                            Icon(Icons.Default.Save, contentDescription = "保存",
                                tint = if (textState.text == lastSavedText)
                                    MaterialTheme.colorScheme.outline
                                else MaterialTheme.colorScheme.primary)
                        }
                        // 模式切换：单个图标循环 编辑 → 分屏 → 预览，给文件名腾出空间
                        IconButton(onClick = {
                            mode = when (mode) {
                                EditorMode.EDIT -> EditorMode.SPLIT
                                EditorMode.SPLIT -> EditorMode.PREVIEW
                                EditorMode.PREVIEW -> EditorMode.EDIT
                            }
                        }) {
                            val (icon, label) = when (mode) {
                                EditorMode.EDIT -> Icons.Default.Edit to "编辑"
                                EditorMode.SPLIT -> Icons.Default.VerticalSplit to "分屏"
                                EditorMode.PREVIEW -> Icons.Default.Visibility to "预览"
                            }
                            Icon(
                                icon,
                                contentDescription = "切换模式（当前：$label）",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { menuNeedsFile = currentFile == null; showMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "更多")
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            val needFile = menuNeedsFile
                            DropdownMenuItem(
                                text = { Text(if (needFile) "导出 HTML（先保存）" else "导出 HTML") },
                                enabled = !needFile,
                                onClick = {
                                    showMenu = false
                                    val f = currentFile ?: return@DropdownMenuItem
                                    val out = Export.exportHtml(f, textState.text)
                                    scope.launchResult(
                                        if (out != null) "已导出：${out.absolutePath}" else "导出失败"
                                    ) { snackbar }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (needFile) "分享 HTML（先保存）" else "分享 HTML") },
                                enabled = !needFile,
                                onClick = {
                                    showMenu = false
                                    val f = currentFile ?: return@DropdownMenuItem
                                    val out = Export.exportHtml(f, textState.text)
                                    if (out != null) Export.shareFile(context, out)
                                    else scope.launchResult("导出失败") { snackbar }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("分享文本") },
                                onClick = {
                                    showMenu = false
                                    Export.shareText(context, textState.text)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (needFile) "打印 PDF（先保存）" else "打印 PDF") },
                                enabled = !needFile,
                                onClick = {
                                    showMenu = false
                                    val f = currentFile ?: return@DropdownMenuItem
                                    Export.printPdf(context, f, textState.text)
                                },
                            )
                            val favPath = currentFile?.absolutePath
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (favPath != null && favPath in prefs.favorites) "取消收藏"
                                        else "收藏"
                                    )
                                },
                                enabled = favPath != null,
                                leadingIcon = {
                                    Icon(
                                        if (favPath != null && favPath in prefs.favorites)
                                            Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    favPath?.let { settings.toggleFavorite(it) }
                                },
                            )
                        }
                    },
                )
                FormatToolbar(
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    onUndo = {
                        val snap = undoStack.removeAt(undoStack.lastIndex)
                        redoStack.add(Snapshot(textState.text, textState.selection.start))
                        textState = TextFieldValue(snap.text, TextRange(snap.sel.coerceIn(0, snap.text.length)))
                        pushedText = snap.text
                    },
                    onRedo = {
                        val snap = redoStack.removeAt(redoStack.lastIndex)
                        undoStack.add(Snapshot(textState.text, textState.selection.start))
                        textState = TextFieldValue(snap.text, TextRange(snap.sel.coerceIn(0, snap.text.length)))
                        pushedText = snap.text
                    },
                    onAction = { action ->
                        textState = when (action) {
                            is FormatAction.Wrap -> wrapSelection(textState, action.prefix, action.suffix, action.placeholder)
                            is FormatAction.LinePrefix -> linePrefix(textState, action.prefix)
                            is FormatAction.Insert -> insertSnippet(textState, action.snippet)
                        }
                    },
                )
            }
        },
        bottomBar = { BottomInfoBar(textState, currentFile, lastSavedText, autoSaveTime) },
    ) { padding ->
        val mdColors = MarkdownColors(
            heading = MaterialTheme.colorScheme.primary,
            bold = MaterialTheme.colorScheme.primary,
            italic = MaterialTheme.colorScheme.secondary,
            strikethrough = MaterialTheme.colorScheme.error,
            codeText = MaterialTheme.colorScheme.primary,
            codeBackground = MaterialTheme.colorScheme.surfaceVariant,
            quote = MaterialTheme.colorScheme.onSurfaceVariant,
            listMarker = MaterialTheme.colorScheme.primary,
            link = MaterialTheme.colorScheme.primary,
        )
        val editor: @Composable (Modifier) -> Unit = { m ->
            BasicTextField(
                value = textState,
                onValueChange = {
                    textState = it
                },
                modifier = m.verticalScroll(rememberScrollState()),
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = prefs.editorFontSize.sp,
                    lineHeight = (prefs.editorFontSize * 1.6f).sp,
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                visualTransformation = MarkdownTransformation(mdColors),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { inner ->
                    if (prefs.wordWrap) {
                        inner()
                    } else {
                        // 关闭自动换行时给予无限宽度，让文本单行展开
                        Row(Modifier.horizontalScroll(rememberScrollState())) { inner() }
                    }
                },
            )
        }
        val content: @Composable (Modifier) -> Unit = when (mode) {
            EditorMode.EDIT -> editor
            EditorMode.PREVIEW -> { m -> MarkdownPreview(textState.text, prefs.previewFontSize, m) }
            EditorMode.SPLIT -> { m ->
                Row(m) {
                    editor(Modifier.weight(1f).padding(top = 8.dp))
                    Surface(
                        Modifier.width(1.dp).fillMaxHeight(),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    ) {}
                    MarkdownPreview(textState.text, prefs.previewFontSize, Modifier.weight(1f))
                }
            }
        }
        androidx.compose.foundation.layout.Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            content(Modifier.fillMaxSize().padding(horizontal = 12.dp))
        }
    }

    if (showUnsavedDialog) {
        ConfirmDialog(
            title = "未保存的修改",
            message = "文档有未保存的修改，确定丢弃并退出吗？",
            confirmText = "丢弃并退出",
            danger = true,
            onConfirm = { showUnsavedDialog = false; onBack() },
            onDismiss = { showUnsavedDialog = false },
        )
    }
    if (showSaveAs) {
        InputDialog(
            title = "保存文档",
            label = "文件名",
            initial = "",
            confirmText = "保存",
            onConfirm = { name ->
                if (name.isBlank()) return@InputDialog false
                val file = File(FileManager.homeDir(context), FileManager.ensureMdExtension(name))
                if (file.exists()) return@InputDialog false
                saveTo(file)
                scope.launchResult("已保存：${file.name}") { snackbar }
                true
            },
            onDismiss = { showSaveAs = false },
        )
    }
}

// ---------- 底部信息栏 ----------

@Composable
private fun BottomInfoBar(
    textState: TextFieldValue,
    file: File?,
    lastSavedText: String,
    autoSaveTime: String?,
) {
    val text = textState.text
    val chars = text.length
    val words = Regex("[A-Za-z0-9\\u4e00-\\u9fa5]+").findAll(text).count()
    val lines = text.count { it == '\n' } + 1
    val selStart = textState.selection.start.coerceIn(0, chars)
    val before = text.substring(0, selStart)
    val ln = before.count { it == '\n' } + 1
    val col = selStart - before.lastIndexOf('\n')
    val status = when {
        file == null -> "未保存"
        text != lastSavedText -> "未保存修改"
        autoSaveTime != null -> "已自动保存 $autoSaveTime"
        else -> "已保存"
    }
    Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
        Text(
            text = "$chars 字符 · $words 词 · $lines 行    Ln $ln, Col $col    $status",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            maxLines = 1,
        )
    }
}

// ---------- 格式工具栏 ----------

private sealed interface FormatAction {
    data class Wrap(val prefix: String, val suffix: String, val placeholder: String) : FormatAction
    data class LinePrefix(val prefix: String) : FormatAction
    data class Insert(val snippet: String) : FormatAction
}

@Composable
private fun FormatToolbar(
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onAction: (FormatAction) -> Unit,
) {
    val iconTint = MaterialTheme.colorScheme.primary
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            IconButton(enabled = canUndo, onClick = onUndo) {
                Icon(Icons.Default.Undo, contentDescription = "撤销", tint = iconTint)
            }
            IconButton(enabled = canRedo, onClick = onRedo) {
                Icon(Icons.Default.Redo, contentDescription = "重做", tint = iconTint)
            }
            ToolbarText("H1") { onAction(FormatAction.LinePrefix("# ")) }
            ToolbarText("H2") { onAction(FormatAction.LinePrefix("## ")) }
            ToolbarText("H3") { onAction(FormatAction.LinePrefix("### ")) }
            IconButton(onClick = { onAction(FormatAction.Wrap("**", "**", "加粗文本")) }) {
                Icon(Icons.Default.FormatBold, contentDescription = "加粗", tint = iconTint)
            }
            IconButton(onClick = { onAction(FormatAction.Wrap("*", "*", "斜体文本")) }) {
                Icon(Icons.Default.FormatItalic, contentDescription = "斜体", tint = iconTint)
            }
            IconButton(onClick = { onAction(FormatAction.Wrap("~~", "~~", "删除文本")) }) {
                Icon(Icons.Default.FormatStrikethrough, contentDescription = "删除线", tint = iconTint)
            }
            IconButton(onClick = { onAction(FormatAction.LinePrefix("> ")) }) {
                Icon(Icons.Default.FormatQuote, contentDescription = "引用", tint = iconTint)
            }
            IconButton(onClick = { onAction(FormatAction.LinePrefix("- ")) }) {
                Icon(Icons.Default.FormatListBulleted, contentDescription = "列表", tint = iconTint)
            }
            IconButton(onClick = { onAction(FormatAction.LinePrefix("1. ")) }) {
                Icon(Icons.Default.FormatListNumbered, contentDescription = "有序列表", tint = iconTint)
            }
            IconButton(onClick = { onAction(FormatAction.LinePrefix("- [ ] ")) }) {
                Icon(Icons.Default.CheckBox, contentDescription = "任务列表", tint = iconTint)
            }
            IconButton(onClick = { onAction(FormatAction.Wrap("`", "`", "代码")) }) {
                Icon(Icons.Default.Code, contentDescription = "行内代码", tint = iconTint)
            }
            ToolbarText("代码块") { onAction(FormatAction.Insert("```\n\n```\n")) }
            IconButton(onClick = { onAction(FormatAction.Insert("[标题](https://)")) }) {
                Icon(Icons.Default.Link, contentDescription = "链接", tint = iconTint)
            }
            IconButton(onClick = { onAction(FormatAction.Insert("![图片描述](https://)")) }) {
                Icon(Icons.Default.Image, contentDescription = "图片", tint = iconTint)
            }
            IconButton(onClick = {
                onAction(FormatAction.Insert("| 列1 | 列2 |\n| --- | --- |\n| 内容 | 内容 |\n"))
            }) {
                Icon(Icons.Default.TableChart, contentDescription = "表格", tint = iconTint)
            }
            IconButton(onClick = { onAction(FormatAction.Insert("\n---\n")) }) {
                Icon(Icons.Default.HorizontalRule, contentDescription = "分隔线", tint = iconTint)
            }
        }
    }
}

@Composable
private fun ToolbarText(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(label, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
    }
}

// ---------- 文本操作 ----------

private fun wrapSelection(
    state: TextFieldValue,
    prefix: String,
    suffix: String,
    placeholder: String,
): TextFieldValue {
    val t = state.text
    val sel = state.selection
    val a = minOf(sel.start, sel.end)
    val b = maxOf(sel.start, sel.end)
    return if (a != b) {
        TextFieldValue(
            t.substring(0, a) + prefix + t.substring(a, b) + suffix + t.substring(b),
            TextRange(a + prefix.length, b + prefix.length),
        )
    } else {
        val i = sel.start.coerceIn(0, t.length)
        TextFieldValue(
            t.substring(0, i) + prefix + placeholder + suffix + t.substring(i),
            TextRange(i + prefix.length, i + prefix.length + placeholder.length),
        )
    }
}

private fun linePrefix(state: TextFieldValue, prefix: String): TextFieldValue {
    val t = state.text
    val sel = state.selection
    val start = if (sel.start == 0) 0 else {
        val p = t.lastIndexOf('\n', sel.start - 1)
        if (p == -1) 0 else p + 1
    }
    val endNl = t.indexOf('\n', maxOf(sel.start, sel.end))
    val end = if (endNl == -1) t.length else endNl
    if (start > end) return state
    val block = t.substring(start, end)
    val newBlock = block.split('\n').joinToString("\n") { prefix + it }
    val new = t.substring(0, start) + newBlock + t.substring(end)
    return TextFieldValue(new, TextRange((start + newBlock.length).coerceIn(0, new.length)))
}

private fun insertSnippet(state: TextFieldValue, snippet: String): TextFieldValue {
    val t = state.text
    val sel = state.selection
    val a = minOf(sel.start, sel.end)
    val b = maxOf(sel.start, sel.end)
    val new = t.substring(0, a) + snippet + t.substring(b)
    return TextFieldValue(new, TextRange((a + snippet.length).coerceIn(0, new.length)))
}

// ---------- 协程小工具（避免在每个调用点写 scope.launch） ----------

private fun kotlinx.coroutines.CoroutineScope.launchResult(
    message: String,
    snackbar: () -> SnackbarHostState,
) {
    launch { snackbar().showSnackbar(message) }
}
