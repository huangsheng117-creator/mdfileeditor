package com.hs117.mdeditor.ui.editor

import android.text.method.LinkMovementMethod
import android.util.TypedValue
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import io.noties.markwon.Markwon
import io.noties.markwon.core.CorePlugin
import io.noties.markwon.ext.strikethrough.StrikethroughPlugin
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.ext.tasklist.TaskListPlugin
import io.noties.markwon.html.HtmlPlugin
import io.noties.markwon.image.ImagesPlugin
import io.noties.markwon.linkify.LinkifyPlugin

/** 预览前规范化：标题补空格；表格紧跟列表/段落或表格后紧跟普通行时补空行 */
private fun normalizeMarkdown(md: String): String {
    val lines = md.lines()
    val out = ArrayList<String>(lines.size + 8)
    var inFence = false
    var inTable = false
    for (i in lines.indices) {
        val line = lines[i]
        if (line.trimStart().startsWith("```")) {
            inFence = !inFence
            inTable = false
            out.add(line)
            continue
        }
        if (inFence) {
            out.add(line)
            continue
        }
        val isRow = line.contains('|')
        val isDelim = isDelimiterRow(line)
        // 表格首行紧跟列表/段落：补空行，否则会被当成上一行的续行
        if (!inTable && isRow && isDelimiterRow(lines.getOrNull(i + 1)) &&
            out.isNotEmpty() && out.last().isNotBlank() && !out.last().contains('|')
        ) {
            out.add("")
        }
        // 表格后紧跟普通行：补空行结束表格
        if (inTable && !isRow && line.isNotBlank()) out.add("")
        out.add(fixHeading(line))
        inTable = isDelim || (inTable && isRow)
    }
    return out.joinToString("\n")
}

private fun isDelimiterRow(line: String?): Boolean {
    val t = line?.trim() ?: return false
    return t.contains('|') && t.contains('-') && t.all { it == '|' || it == '-' || it == ':' || it == ' ' }
}

private fun fixHeading(line: String): String {
    val indent = line.takeWhile { it == ' ' }
    val rest = line.substring(indent.length)
    val hashes = rest.takeWhile { it == '#' }
    if (hashes.isEmpty() || hashes.length > 6) return line
    val after = rest.substring(hashes.length)
    if (after.isEmpty() || after[0].isWhitespace() || after[0] == '#') return line
    return "$indent$hashes $after"
}

/** Markwon 渲染的 Markdown 预览 */
@Composable
fun MarkdownPreview(markdown: String, fontSizeSp: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val textColor = MaterialTheme.colorScheme.onSurface
    val quoteColor = MaterialTheme.colorScheme.onSurfaceVariant

    val markwon = remember(context) {
        Markwon.builder(context)
            .usePlugin(CorePlugin.create())
            .usePlugin(TablePlugin.create(context))
            .usePlugin(TaskListPlugin.create(context))
            .usePlugin(StrikethroughPlugin.create())
            .usePlugin(HtmlPlugin.create())
            .usePlugin(ImagesPlugin.create())
            .usePlugin(LinkifyPlugin.create())
            .build()
    }

    // 仅在内容/字号变化时重渲染，避免每帧刷新
    var lastKey by remember { mutableStateOf<Pair<String, Int>?>(null) }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { ctx ->
            TextView(ctx).apply {
                movementMethod = LinkMovementMethod.getInstance()
                setTextColor(textColor.toArgb())
                setLinkTextColor(quoteColor.toArgb())
            }
        },
        update = { tv ->
            val key = markdown to fontSizeSp
            if (lastKey != key) {
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp.toFloat())
                markwon.setMarkdown(tv, normalizeMarkdown(markdown))
                lastKey = key
            }
        },
    )
}
