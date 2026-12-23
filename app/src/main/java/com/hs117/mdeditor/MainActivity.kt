package com.hs117.mdeditor

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.IntentCompat
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hs117.mdeditor.data.FileManager
import com.hs117.mdeditor.data.SettingsState
import com.hs117.mdeditor.ui.editor.EditorScreen
import com.hs117.mdeditor.ui.files.FileListScreen
import com.hs117.mdeditor.ui.settings.SettingsScreen
import com.hs117.mdeditor.ui.theme.MdEditorTheme
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import java.io.File
import java.io.IOException
import java.io.OutputStream

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 从系统"打开方式"进入：把 content Uri 复制为缓存文件后进入编辑器
        val initialPath: String? = resolveIntentPath(intent)
        if (initialPath == null && isExternalOpen(intent)) handleOpenFailure(intent)

        setContent {
            val settings = remember { SettingsState(this) }
            LaunchedEffect(settings) { settings.load() }

            MdEditorTheme(settings.prefs.themeMode) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNav(settings, initialPath)
                }
            }
        }
    }

    private var pendingOpenIntent: Intent? = null
    private var promptedAllFiles = false

    /** 应用已在运行时被"打开方式"再次拉起：重新解析并重建界面 */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }

    override fun onResume() {
        super.onResume()
        pendingOpenIntent?.let {
            pendingOpenIntent = null
            setIntent(it)
            recreate()
        }
    }

    private fun isExternalOpen(intent: Intent?): Boolean {
        if (intent == null) return false
        return when (intent.action) {
            Intent.ACTION_VIEW, Intent.ACTION_EDIT -> firstUri(intent) != null
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT) != null ||
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java) != null
            else -> false
        }
    }

    /** 外部文档读取失败：提示原因；权限不足时引导开启"所有文件访问权限" */
    private fun handleOpenFailure(intent: Intent) {
        val data = firstUri(intent)
        val needsAllFiles = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            !Environment.isExternalStorageManager() &&
            (data?.scheme == "file" || data?.path?.startsWith("/storage/") == true)
        if (needsAllFiles && !promptedAllFiles) {
            promptedAllFiles = true
            pendingOpenIntent = intent
            Toast.makeText(this, "需要「所有文件访问权限」才能读取该文件，请在设置中允许后返回", Toast.LENGTH_LONG).show()
            runCatching {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        } else {
            Toast.makeText(this, "无法读取该文件：未获得访问授权或文件已被移动", Toast.LENGTH_LONG).show()
        }
    }

    /** ES 文件浏览器等可能把 Uri 放在 clipData 或 EXTRA_STREAM 中 */
    private fun firstUri(intent: Intent): Uri? =
        intent.data
            ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            ?: IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)

    private fun openUri(uri: Uri?): String? {
        if (uri == null) return null
        fileFromUri(uri)?.let { f ->
            if (f.isFile && f.canRead()) {
                return importToWorkspace(f.name) { out -> f.inputStream().use { it.copyTo(out) } }
            }
        }
        return runCatching {
            importToWorkspace(displayName(uri)) { out ->
                val input = contentResolver.openInputStream(uri)
                    ?: throw IOException("无法打开输入流: $uri")
                input.use { it.copyTo(out) }
            }
        }.onFailure { Log.w("MdOpen", "打开外部文档失败: $uri", it) }.getOrNull()
    }

    /** file:// 或 ES 风格 content://…/storage/emulated/0/… 直接按文件读取 */
    private fun fileFromUri(uri: Uri): File? {
        val raw = when (uri.scheme) {
            "file" -> uri.path
            "content" -> Uri.decode(uri.path ?: uri.lastPathSegment.orEmpty())
            else -> null
        } ?: return null
        val path = if (raw.startsWith("/")) raw else "/storage/emulated/0/$raw"
        return File(path).takeIf { it.exists() }
    }

    private fun resolveIntentPath(intent: Intent?): String? {
        if (intent == null) return null
        return when (intent.action) {
            Intent.ACTION_VIEW, Intent.ACTION_EDIT -> {
                openUri(firstUri(intent))
            }
            Intent.ACTION_SEND -> {
                val stream = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                if (stream != null) {
                    runCatching {
                        importToWorkspace(displayName(stream)) { out ->
                            contentResolver.openInputStream(stream)?.use { it.copyTo(out) }
                        }
                    }.getOrNull()
                } else {
                    intent.getStringExtra(Intent.EXTRA_TEXT)?.let { text ->
                        runCatching {
                            val target = uniqueFile(FileManager.homeDir(this), "shared-${System.currentTimeMillis()}.md")
                            target.writeText(text)
                            target.absolutePath
                        }.getOrNull()
                    }
                }
            }
            else -> null
        }
    }

    /** 把外部文档复制进应用工作区（可编辑、可保存、不随缓存清理） */
    private fun importToWorkspace(name: String, copy: (OutputStream) -> Unit): String? = runCatching {
        val dir = FileManager.homeDir(this)
        val safe = name.substringAfterLast('/').substringAfterLast('\\').trim().ifBlank { "shared.md" }
        val target = uniqueFile(dir, safe)
        try {
            target.outputStream().use(copy)
        } catch (e: Throwable) {
            target.delete() // 读取失败时不留空文件
            throw e
        }
        target.absolutePath
    }.getOrNull()

    private fun uniqueFile(dir: File, name: String): File {
        var target = File(dir, name)
        if (!target.exists()) return target
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
        var i = 1
        while (target.exists()) {
            target = File(dir, "$base ($i)$ext")
            i++
        }
        return target
    }

    private fun displayName(uri: Uri): String {
        runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return c.getString(idx).orEmpty()
                }
            }
        }
        val seg = Uri.decode(uri.lastPathSegment.orEmpty())
        return seg.substringAfterLast('/').substringAfterLast(':')
    }
}

private object Routes {
    const val FILES = "files"
    const val SETTINGS = "settings"
    const val EDITOR = "editor"
}

@Composable
private fun AppNav(settings: SettingsState, initialPath: String?) {
    val navController = rememberNavController()
    // 待打开的文件路径通过状态传递，不放进路由参数（避免编码/二次解码导致路径丢失）
    var pendingPath by remember { mutableStateOf(initialPath) }
    val startRoute = if (initialPath != null) Routes.EDITOR else Routes.FILES

    NavHost(navController = navController, startDestination = startRoute) {
        composable(Routes.FILES) {
            FileListScreen(
                settings = settings,
                onOpenEditor = { file ->
                    pendingPath = file?.absolutePath
                    navController.navigate(Routes.EDITOR)
                },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(route = Routes.EDITOR) {
            val path = remember { pendingPath }
            EditorScreen(filePath = path, settings = settings, onBack = { navController.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(settings = settings, onBack = { navController.popBackStack() })
        }
    }
}
