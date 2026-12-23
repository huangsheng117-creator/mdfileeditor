package com.hs117.mdeditor.data

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FileManager {

    const val MD_EXTENSIONS = "md|markdown|txt|mkd"

    fun homeDir(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "Markdown").apply { mkdirs() }

    fun isMarkdown(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in setOf("md", "markdown", "txt", "mkd")

    fun listFiles(dir: File, sortMode: SortMode, query: String? = null): List<File> {
        val all = dir.listFiles()?.filter { !it.name.startsWith(".") } ?: emptyList()
        val filtered = if (query.isNullOrBlank()) all
        else all.filter { it.name.contains(query, ignoreCase = true) }
        return filtered.sortedWith(when (sortMode) {
            SortMode.NAME_ASC -> compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() }
            SortMode.NAME_DESC -> compareBy<File> { !it.isDirectory }.thenByDescending { it.name.lowercase() }
            SortMode.TIME_DESC -> compareByDescending<File> { it.lastModified() }
            SortMode.TIME_ASC -> compareBy<File> { it.lastModified() }
        })
    }

    fun searchRecursive(dir: File, query: String): List<File> {
        val result = mutableListOf<File>()
        val lower = query.lowercase()
        fun walk(d: File) {
            d.listFiles()?.forEach { f ->
                if (f.isDirectory) walk(f)
                else if (isMarkdown(f.name) &&
                    (f.name.lowercase().contains(lower) ||
                        runCatching { f.readText().lowercase().contains(lower) }.getOrDefault(false))
                ) result.add(f)
        }
        }
        walk(dir)
        return result.sortedBy { it.name.lowercase() }
    }

    fun ensureMdExtension(name: String): String =
        if (name.substringAfterLast('.', "").lowercase() in setOf("md", "markdown", "txt", "mkd"))
            name else "$name.md"

    fun createFile(dir: File, name: String): File? = runCatching {
        val file = File(dir, ensureMdExtension(name))
        if (file.exists()) null else { file.createNewFile(); file }
    }.getOrNull()

    fun createFolder(dir: File, name: String): File? = runCatching {
        val folder = File(dir, name)
        if (folder.exists()) null else { folder.mkdirs(); folder }
    }.getOrNull()

    fun rename(src: File, newName: String): File? = runCatching {
        val target = File(src.parentFile, newName)
        if (target.exists() || !src.renameTo(target)) null else target
    }.getOrNull()

    fun move(src: File, targetDir: File): File? = runCatching {
        if (src.parentFile?.absolutePath == targetDir.absolutePath) return src
        val target = File(targetDir, src.name)
        if (target.exists()) return null
        if (src.renameTo(target)) target else null
    }.getOrNull()

    fun delete(target: File): Boolean =
        if (target.isDirectory) target.deleteRecursively() else target.delete()

    fun readText(file: File): String =
        runCatching { file.readText() }.getOrDefault("")

    fun writeText(file: File, content: String) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(content)
        }
    }

    fun formatSize(size: Long): String = when {
        size < 1024 -> "$size B"
        size < 1024 * 1024 -> "%.1f KB".format(size / 1024f)
        else -> "%.1f MB".format(size / 1024f / 1024f)
    }

    fun formatTime(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(millis))
}
