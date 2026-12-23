package com.hs117.mdeditor.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import androidx.core.content.FileProvider
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.parser.Parser
import org.commonmark.renderer.html.HtmlRenderer
import java.io.File

object Export {

    // commonmark 0.13.0 无任务列表扩展，勾选框以文本形式渲染
    private val parser: Parser = Parser.builder()
        .extensions(listOf(TablesExtension.create(), StrikethroughExtension.create()))
        .build()

    private val renderer: HtmlRenderer = HtmlRenderer.builder()
        .extensions(listOf(TablesExtension.create(), StrikethroughExtension.create()))
        .build()

    fun markdownToBodyHtml(markdown: String): String =
        renderer.render(parser.parse(markdown))

    /** 生成带样式的完整 HTML（暗色/亮色自适应） */
    fun markdownToHtml(markdown: String, title: String = "文档"): String = """
        <!DOCTYPE html>
        <html lang="zh-CN">
        <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>${title.replace("<", "&lt;")}</title>
        <style>
          :root { color-scheme: light dark; }
          body {
            font-family: -apple-system, "Segoe UI", Roboto, "PingFang SC", "Microsoft YaHei", sans-serif;
            max-width: 820px; margin: 0 auto; padding: 24px 16px;
            line-height: 1.75; color: #1f2328; background: #ffffff;
          }
          @media (prefers-color-scheme: dark) {
            body { color: #e6e6e6; background: #0d1117; }
            a { color: #6cb6ff; }
            code { background: #1f2630; }
            pre { background: #1f2630; }
            table, th, td { border-color: #3a4149 !important; }
            blockquote { border-color: #3a4149; color: #9aa4b2; }
          }
          h1, h2 { border-bottom: 1px solid #d0d7de; padding-bottom: .3em; }
          h1, h2, h3, h4, h5, h6 { line-height: 1.3; margin-top: 1.5em; margin-bottom: .6em; font-weight: 600; }
          a { color: #0969da; text-decoration: none; }
          img { max-width: 100%; }
          code { background: #f0f1f3; border-radius: 4px; padding: .15em .35em; font-size: .9em;
                 font-family: "JetBrains Mono", Consolas, monospace; }
          pre { background: #f0f1f3; border-radius: 8px; padding: 14px; overflow-x: auto; }
          pre code { background: none; padding: 0; }
          blockquote { border-left: 4px solid #d0d7de; margin: 0; padding: 0 1em; color: #656d76; }
          table { border-collapse: collapse; width: 100%; margin: 1em 0; display: block; overflow-x: auto; }
          th, td { border: 1px solid #d0d7de; padding: 6px 12px; }
          th { background: #f6f8fa; }
          hr { border: none; border-top: 2px solid #d0d7de; margin: 2em 0; }
          .task-list-item { list-style: none; }
          input[type=checkbox] { margin-right: .4em; }
        </style>
        </head>
        <body>
        ${markdownToBodyHtml(markdown)}
        </body>
        </html>
    """.trimIndent()

    /** 导出 HTML 文件到源文件同目录的 export 文件夹 */
    fun exportHtml(source: File, markdown: String): File? {
        val name = source.nameWithoutExtension + ".html"
        val dir = File(source.parentFile, "export").apply { mkdirs() }
        val target = File(dir, name)
        return runCatching {
            target.writeText(markdownToHtml(markdown, source.nameWithoutExtension))
            target
        }.getOrNull()
    }

    /** 通过系统分享面板把 HTML 文件分享出去 */
    fun shareFile(context: Context, file: File, mime: String = "text/html") {
        val uri: Uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享文档"))
    }

    /** 分享纯文本 */
    fun shareText(context: Context, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "分享文本"))
    }

    /** 通过系统打印服务导出 PDF（打印时选择“另存为 PDF”） */
    fun printPdf(context: Context, file: File, markdown: String) {
        val html = markdownToHtml(markdown, file.nameWithoutExtension)
        val webView = WebView(context)
        webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
        // 等待渲染完成后调起打印
        Handler(Looper.getMainLooper()).postDelayed({
            runCatching {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
                val adapter = webView.createPrintDocumentAdapter(file.nameWithoutExtension)
                printManager.print(
                    file.nameWithoutExtension, adapter,
                    PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build()
                )
            }
        }, 800L)
    }
}
