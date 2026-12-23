@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.hs117.mdeditor.ui.files

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hs117.mdeditor.data.FileManager
import com.hs117.mdeditor.data.SettingsState
import com.hs117.mdeditor.data.SortMode
import com.hs117.mdeditor.ui.components.ConfirmDialog
import com.hs117.mdeditor.ui.components.InputDialog
import com.hs117.mdeditor.util.Export
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** 搜索模式：按文件名 / 按文件内容（全局递归） */
private enum class SearchMode { BY_NAME, BY_CONTENT }

@Composable
fun FileListScreen(
    settings: SettingsState,
    onOpenEditor: (File?) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val home = remember { FileManager.homeDir(context) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf(0) }
    var currentDir by remember { mutableStateOf(home) }
    var refreshKey by remember { mutableStateOf(0) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var createMenuExpanded by remember { mutableStateOf(false) }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    var searchMode by remember { mutableStateOf(SearchMode.BY_NAME) }

    var createDialogType by remember { mutableStateOf<String?>(null) } // "file" / "folder"
    var renameTarget by remember { mutableStateOf<File?>(null) }
    var deleteTarget by remember { mutableStateOf<File?>(null) }
    var moveTarget by remember { mutableStateOf<File?>(null) }
    var exportTarget by remember { mutableStateOf<File?>(null) }

    // 输入防抖 300ms 后再生效
    LaunchedEffect(searchQuery) {
        delay(300)
        debouncedQuery = searchQuery
    }

    fun refresh() {
        refreshKey++
    }

    fun notify(message: String) {
        scope.launch { snackbar.showSnackbar(message) }
    }

    fun openFile(file: File) {
        settings.addRecent(file.absolutePath)
        onOpenEditor(file)
    }

    fun enterOrOpen(file: File) {
        if (file.isDirectory) currentDir = file else openFile(file)
    }

    val sortMode = settings.prefs.sortMode
    val query = if (searchVisible) debouncedQuery else ""
    val files = remember(currentDir, query, searchMode, sortMode, refreshKey) {
        if (searchMode == SearchMode.BY_CONTENT && query.isNotBlank())
            FileManager.searchRecursive(home, query)
        else
            FileManager.listFiles(currentDir, sortMode, query.ifBlank { null })
    }
    val favoritePaths = remember(refreshKey) { settings.prefs.favorites.toHashSet() }
    val recentFiles = remember(refreshKey) {
        settings.prefs.recent.map { File(it) }.filter { it.exists() }
    }
    val favoriteFiles = remember(refreshKey) {
        settings.prefs.favorites.map { File(it) }.filter { it.exists() }
    }

    // 最近列表中已丢失的文件，静默清理记录
    LaunchedEffect(refreshKey) {
        settings.prefs.recent.filter { !File(it).exists() }.forEach { settings.removeRecent(it) }
    }

    // ---- 导出与分享 ----
    val doExportHtml: (File) -> Unit = { f ->
        scope.launch {
            val out = withContext(Dispatchers.IO) { Export.exportHtml(f, FileManager.readText(f)) }
            if (out == null) {
                snackbar.showSnackbar("导出失败")
            } else {
                val result = snackbar.showSnackbar(
                    message = "已导出：${out.absolutePath}",
                    actionLabel = "分享",
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) Export.shareFile(context, out)
            }
        }
    }
    val doShareHtml: (File) -> Unit = { f ->
        scope.launch {
            val out = withContext(Dispatchers.IO) { Export.exportHtml(f, FileManager.readText(f)) }
            if (out != null) Export.shareFile(context, out) else snackbar.showSnackbar("导出失败，无法分享")
        }
    }
    val doShareText: (File) -> Unit = { f ->
        Export.shareText(context, FileManager.readText(f))
    }
    val doPrintPdf: (File) -> Unit = { f ->
        Export.printPdf(context, f, FileManager.readText(f))
    }

    fun fileMenu(file: File): List<Pair<String, () -> Unit>> {
        val actions = mutableListOf(
            "打开" to { enterOrOpen(file) },
            "重命名" to { renameTarget = file },
            "移动" to { moveTarget = file },
            "删除" to { deleteTarget = file },
        )
        if (FileManager.isMarkdown(file.name)) actions.add("导出" to { exportTarget = file })
        return actions
    }

    fun recentMenu(file: File): List<Pair<String, () -> Unit>> = listOf(
        "打开" to { enterOrOpen(file) },
        "从最近移除" to {
            settings.removeRecent(file.absolutePath)
            refresh()
            notify("已从最近移除")
        },
    )

    fun favoriteMenu(file: File): List<Pair<String, () -> Unit>> = listOf(
        "打开" to { enterOrOpen(file) },
        "取消收藏" to {
            settings.toggleFavorite(file.absolutePath)
            refresh()
        },
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("MD 编辑器") },
                    navigationIcon = {
                        if (currentDir != home) {
                            IconButton(onClick = { currentDir = currentDir.parentFile ?: home }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回上级")
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            searchVisible = !searchVisible
                            if (!searchVisible) searchQuery = ""
                        }) {
                            Icon(
                                if (searchVisible) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = "搜索",
                            )
                        }
                        Box {
                            IconButton(onClick = { sortMenuExpanded = true }) {
                                Icon(Icons.Filled.Sort, contentDescription = "排序")
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false },
                            ) {
                                listOf(
                                    "名称 ↑" to SortMode.NAME_ASC,
                                    "名称 ↓" to SortMode.NAME_DESC,
                                    "修改时间 ↓" to SortMode.TIME_DESC,
                                    "修改时间 ↑" to SortMode.TIME_ASC,
                                ).forEach { (label, mode) ->
                                    DropdownMenuItem(
                                        text = { Text(label) },
                                        trailingIcon = {
                                            if (mode == sortMode) Icon(Icons.Filled.Check, contentDescription = null)
                                        },
                                        onClick = {
                                            settings.setSortMode(mode)
                                            refresh()
                                            sortMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Filled.Settings, contentDescription = "设置")
                        }
                    },
                )
                if (searchVisible) {
                    SearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        mode = searchMode,
                        onModeChange = { searchMode = it },
                    )
                }
            }
        },
        floatingActionButton = {
            if (tab == 0) {
                Box {
                    FloatingActionButton(onClick = { createMenuExpanded = true }) {
                        Icon(Icons.Filled.Add, contentDescription = "新建")
                    }
                    DropdownMenu(
                        expanded = createMenuExpanded,
                        onDismissRequest = { createMenuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("新建文件") },
                            onClick = {
                                createMenuExpanded = false
                                createDialogType = "file"
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("新建文件夹") },
                            onClick = {
                                createMenuExpanded = false
                                createDialogType = "folder"
                            },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            TabRow(selectedTabIndex = tab) {
                listOf("文件", "最近", "收藏").forEachIndexed { index, title ->
                    Tab(
                        selected = tab == index,
                        onClick = { tab = index },
                        text = { Text(title) },
                    )
                }
            }
            when (tab) {
                0 -> if (files.isEmpty()) {
                    EmptyPlaceholder(
                        if (query.isNotBlank()) "未找到匹配的文件" else "暂无文件，点击右下角 + 新建"
                    )
                } else {
                    LazyColumn {
                        itemsIndexed(files) { index, file ->
                            FileRow(
                                index = index + 1,
                                file = file,
                                isFavorite = file.absolutePath in favoritePaths,
                                onClick = { enterOrOpen(file) },
                                onToggleFavorite = {
                                    settings.toggleFavorite(file.absolutePath)
                                    refresh()
                                },
                                menuActions = fileMenu(file),
                            )
                        }
                    }
                }

                1 -> if (recentFiles.isEmpty()) {
                    EmptyPlaceholder("暂无最近打开的文件")
                } else {
                    LazyColumn {
                        itemsIndexed(recentFiles) { index, file ->
                            FileRow(
                                index = index + 1,
                                file = file,
                                isFavorite = file.absolutePath in favoritePaths,
                                onClick = { enterOrOpen(file) },
                                onToggleFavorite = {
                                    settings.toggleFavorite(file.absolutePath)
                                    refresh()
                                },
                                menuActions = recentMenu(file),
                            )
                        }
                    }
                }

                2 -> if (favoriteFiles.isEmpty()) {
                    EmptyPlaceholder("暂无收藏的文件")
                } else {
                    LazyColumn {
                        itemsIndexed(favoriteFiles) { index, file ->
                            FileRow(
                                index = index + 1,
                                file = file,
                                isFavorite = true,
                                onClick = { enterOrOpen(file) },
                                onToggleFavorite = {
                                    settings.toggleFavorite(file.absolutePath)
                                    refresh()
                                },
                                menuActions = favoriteMenu(file),
                            )
                        }
                    }
                }
            }
        }
    }

    // ---- 弹窗 ----

    // 新建文件 / 新建文件夹
    createDialogType?.let { type ->
        val creatingFile = type == "file"
        InputDialog(
            title = if (creatingFile) "新建文件" else "新建文件夹",
            label = "名称",
            onConfirm = { name ->
                if (name.isBlank()) return@InputDialog false
                if (creatingFile) {
                    val created = FileManager.createFile(currentDir, name)
                    if (created == null) {
                        false
                    } else {
                        refresh()
                        notify("已创建 ${created.name}")
                        openFile(created)
                        true
                    }
                } else {
                    val created = FileManager.createFolder(currentDir, name)
                    if (created == null) {
                        false
                    } else {
                        refresh()
                        notify("已创建文件夹 ${created.name}")
                        true
                    }
                }
            },
            onDismiss = { createDialogType = null },
        )
    }

    // 重命名
    renameTarget?.let { target ->
        InputDialog(
            title = "重命名",
            label = "新名称",
            initial = target.name,
            onConfirm = { name ->
                if (name.isBlank()) return@InputDialog false
                val renamed = FileManager.rename(target, name)
                if (renamed == null) {
                    false
                } else {
                    refresh()
                    notify("已重命名为 ${renamed.name}")
                    true
                }
            },
            onDismiss = { renameTarget = null },
        )
    }

    // 删除（不可恢复）
    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "删除",
            message = "确定删除「${target.name}」吗？删除后不可恢复。",
            confirmText = "删除",
            danger = true,
            onConfirm = {
                val ok = FileManager.delete(target)
                refresh()
                notify(if (ok) "已删除 ${target.name}" else "删除失败")
            },
            onDismiss = { deleteTarget = null },
        )
    }

    // 移动：列出 homeDir 下所有文件夹供选择
    moveTarget?.let { target ->
        val dirs = remember(target, refreshKey) {
            collectFolders(home).filter { it != target && it != target.parentFile }
        }
        AlertDialog(
            onDismissRequest = { moveTarget = null },
            title = { Text("移动「${target.name}」") },
            text = {
                if (dirs.isEmpty()) {
                    Text("暂无可移动到的文件夹")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        items(dirs) { dir ->
                            val display = dir.absolutePath
                                .removePrefix(home.absolutePath + File.separator)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val moved = FileManager.move(target, dir)
                                        refresh()
                                        notify(if (moved != null) "已移动到 $display" else "移动失败")
                                        moveTarget = null
                                    }
                                    .padding(horizontal = 8.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Filled.Folder,
                                    contentDescription = null,
                                    modifier = Modifier.padding(end = 12.dp),
                                )
                                Text(display)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveTarget = null }) { Text("取消") }
            },
        )
    }

    // 导出与分享
    exportTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { exportTarget = null },
            title = { Text("导出与分享") },
            text = {
                Column {
                    Text(
                        target.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    listOf(
                        "导出 HTML" to { doExportHtml(target) },
                        "分享 HTML" to { doShareHtml(target) },
                        "分享文本" to { doShareText(target) },
                        "打印 PDF" to { doPrintPdf(target) },
                    ).forEach { (label, action) ->
                        TextButton(
                            onClick = {
                                exportTarget = null
                                action()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(label) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { exportTarget = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    mode: SearchMode,
    onModeChange: (SearchMode) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(if (mode == SearchMode.BY_NAME) "搜索文件名" else "搜索文件内容") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = {
                onModeChange(
                    if (mode == SearchMode.BY_NAME) SearchMode.BY_CONTENT else SearchMode.BY_NAME
                )
            },
        ) { Text(if (mode == SearchMode.BY_NAME) "按名称" else "按内容") }
    }
}

@Composable
private fun FileRow(
    index: Int,
    file: File,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    menuActions: List<Pair<String, () -> Unit>>,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = { menuExpanded = true })
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$index",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(32.dp),
        )
        Icon(
            imageVector = if (file.isDirectory) Icons.Filled.Folder else Icons.Filled.Description,
            contentDescription = null,
            tint = if (file.isDirectory) MaterialTheme.colorScheme.secondary
            else MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(end = 12.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = file.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (file.isDirectory) "文件夹 · ${FileManager.formatTime(file.lastModified())}"
                else "${FileManager.formatSize(file.length())} · ${FileManager.formatTime(file.lastModified())}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        IconButton(onClick = onToggleFavorite) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = "收藏",
                tint = if (isFavorite) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "更多操作")
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                menuActions.forEach { (label, action) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            menuExpanded = false
                            action()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyPlaceholder(message: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 逐层用 FileManager.listFiles 递归收集 root 下所有子文件夹（广度优先） */
private fun collectFolders(root: File): List<File> {
    val result = mutableListOf<File>()
    val queue = ArrayDeque<File>()
    queue.add(root)
    while (queue.isNotEmpty()) {
        val dir = queue.removeFirst()
        FileManager.listFiles(dir, SortMode.NAME_ASC).forEach { child ->
            if (child.isDirectory) {
                result.add(child)
                queue.add(child)
            }
        }
    }
    return result
}
