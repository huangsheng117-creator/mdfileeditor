package com.hs117.mdeditor.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

data class MarkdownColors(
    val heading: Color,
    val bold: Color,
    val italic: Color,
    val strikethrough: Color,
    val codeText: Color,
    val codeBackground: Color,
    val quote: Color,
    val listMarker: Color,
    val link: Color,
)

/**
 * 编辑器内的 Markdown 语法高亮。
 * 健壮性优先：不完整语法不渲染、不崩溃，整体包 runCatching 兜底。
 */
class MarkdownTransformation(private val colors: MarkdownColors) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val highlighted = runCatching { highlight(text.text) }.getOrDefault(text)
        return TransformedText(highlighted, OffsetMapping.Identity)
    }

    private fun highlight(src: String): AnnotatedString = buildAnnotatedString {
        append(src)
        val s = this

        fun mark(style: SpanStyle, range: IntRange) = s.add(style, range)

        // 1. 围栏代码块（容忍未闭合）
        Regex("```[^\\n]*\\n[\\s\\S]*?(?:```|$)").findAll(src).forEach {
            mark(SpanStyle(fontFamily = FontFamily.Monospace, background = colors.codeBackground), it.range)
        }
        // 2. 标题行
        Regex("(?m)^#{1,6} .*$").findAll(src).forEach {
            mark(SpanStyle(fontWeight = FontWeight.Bold, color = colors.heading), it.range)
        }
        // 3. 引用行
        Regex("(?m)^ {0,3}> ?.*$").findAll(src).forEach {
            mark(SpanStyle(color = colors.quote), it.range)
        }
        // 4. 分隔线
        Regex("(?m)^ {0,3}(?:(?:-[ \\t]*){3,}|(?:\\*[ \\t]*){3,})$").findAll(src).forEach {
            mark(SpanStyle(color = colors.quote), it.range)
        }
        // 5. 任务列表标记
        Regex("(?m)^(\\s*)([-*+] )(\\[[ xX]\\])").findAll(src).forEach { m ->
            m.groups[2]?.let { mark(SpanStyle(color = colors.listMarker), it.range) }
            m.groups[3]?.let {
                mark(SpanStyle(color = colors.bold, fontWeight = FontWeight.Bold), it.range)
            }
        }
        // 6. 列表行首标记（排除上面已覆盖的任务项也无妨，叠加无害）
        Regex("(?m)^(\\s*)(?:[-*+] |\\d{1,3}\\. )").findAll(src).forEach {
            mark(SpanStyle(color = colors.listMarker), it.range)
        }
        // 7. 粗体
        Regex("\\*\\*[^*\\n]+\\*\\*|__[^_\\n]+__").findAll(src).forEach {
            mark(SpanStyle(fontWeight = FontWeight.Bold, color = colors.bold), it.range)
        }
        // 8. 斜体
        Regex("(?<![\\w*])\\*[^*\\n]+\\*(?![\\w*])|(?<![\\w_])_[^_\\n]+_(?![\\w_])").findAll(src).forEach {
            mark(SpanStyle(fontStyle = FontStyle.Italic, color = colors.italic), it.range)
        }
        // 9. 删除线
        Regex("~~[^~\\n]+~~").findAll(src).forEach {
            mark(SpanStyle(color = colors.strikethrough), it.range)
            mark(
                SpanStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough),
                it.range,
            )
        }
        // 10. 行内代码（避开 ``` 区域内的内容无必要，叠加无害）
        Regex("`[^`\\n]+`").findAll(src).forEach {
            mark(
                SpanStyle(fontFamily = FontFamily.Monospace, color = colors.codeText, background = colors.codeBackground),
                it.range,
            )
        }
        // 11. 链接
        Regex("\\[[^\\]\\n]*\\]\\([^)\\n]+\\)").findAll(src).forEach {
            mark(SpanStyle(color = colors.link), it.range)
        }
    }

    // IntRange.last 为闭区间终点，addStyle 的 end 是开区间，需要 +1
    private fun androidx.compose.ui.text.AnnotatedString.Builder.add(style: SpanStyle, range: IntRange) =
        addStyle(style, range.first, range.last + 1)
}
