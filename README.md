# MD 编辑器（mdfileeditor）

Android 端 Markdown 文件查看与编辑应用。支持文件管理、语法高亮编辑、实时预览、导出分享，并注册为系统 `.md` 文件的打开方式。

## 下载安装

- **GitHub**：[Releases](https://github.com/huangsheng117-creator/mdfileeditor/releases/latest) · [直接下载 md-file-editor.apk](https://github.com/huangsheng117-creator/mdfileeditor/releases/download/v1.0.0/md-file-editor.apk)
- **Gitee 镜像**：[发行版](https://gitee.com/hs117/mdfileeditor/releases/tag/v1.0.0) · [直接下载 md-file-editor.apk](https://gitee.com/hs117/mdfileeditor/releases/download/v1.0.0/md-file-editor.apk)
- 要求 Android 7.0+，需在系统设置中允许安装未知来源应用

## 功能特性

### 文件管理
- 新建文件 / 文件夹、重命名、移动（目录树选择）、删除（危险操作二次确认）
- 文件名搜索 + 全文递归搜索（防抖 300ms）
- 最近文件、收藏、多种排序方式
- 列表统一带序号，所有操作即时生效，无需手动刷新

### 编辑器
- 编辑 / 分屏 / 预览 三种模式（顶栏单个图标循环切换）
- 编辑区实时语法高亮：标题、粗斜体、删除线、代码、引用、列表、链接等
- 格式工具栏：H1–H3、粗体、斜体、删除线、引用、无序/有序列表、任务列表、行内代码、代码块、链接、图片、表格、分隔线
- 撤销 / 重做（防抖快照，上限 100 步）
- 自动保存（防抖 1.2s）、未保存退出拦截
- 底部状态栏：字符数、词数、行数、光标位置、保存状态

### 预览渲染
基于 Markwon，支持：标题（含 `###标题` 无空格写法）、粗体、斜体、删除线、行内代码、围栏代码块、引用、有序/无序列表、任务列表、表格（含紧跟列表无空行的写法）、链接、裸 URL 自动识别、图片、内联 HTML（`<b>` `<sup>` `<sub>` `<u>` `<br>` 等）、分隔线。

### 导出与分享
- 导出为 HTML（自带样式，适配明暗主题）
- 分享 HTML / 纯文本
- 调用系统打印，可另存为 PDF

### 系统集成
- 注册为 `.md` / `.markdown` / `.mkd` 文件的打开方式（覆盖带 MIME、不带 MIME、`file://`、`content://`、`VIEW` / `EDIT` 等多种 intent 形态）
- 接收其他应用分享的文本与文件
- 外部打开的文档会导入到应用工作区；读取文件管理器以 `file://` 传入的路径时，会引导开启「所有文件访问权限」

### 外观
- 明亮 / 暗黑 / 跟随系统三种主题
- 编辑区与预览区字号可调、自动换行开关

## 技术栈

| 项 | 版本 |
|---|---|
| 语言 | Kotlin 1.9.22 |
| UI | Jetpack Compose + Material 3 |
| Markdown 渲染 | Markwon 4.6.2（core / tables / tasklist / strikethrough / html / image / linkify） |
| Android Gradle Plugin | 8.2.2 |
| compileSdk / targetSdk | 34 |
| minSdk | 24（Android 7.0+） |
| JDK | 17 |

## 构建

### 使用 Android Studio
1. Android Studio（Ladybug 及以上，自带 JDK 17）→ Open → 选择项目根目录
2. 首次同步会自动下载依赖
3. Run 或 Build → Build APK

### 使用命令行
```bash
gradle wrapper --gradle-version 8.4   # 项目未附带 wrapper，首次需生成
./gradlew assembleDebug
```

产物路径固定为：`app/build/outputs/apk/debug/md-file-editor.apk`（输出文件名已在 `app/build.gradle.kts` 中配置）。

## 项目结构

```
app/src/main/
├── AndroidManifest.xml              权限、intent 过滤器、FileProvider
├── java/com/hs117/mdeditor/
│   ├── MainActivity.kt              入口、导航、外部文档导入
│   ├── data/
│   │   ├── FileManager.kt           文件增删改移、搜索、读写
│   │   └── Settings.kt              偏好设置（DataStore）
│   ├── ui/
│   │   ├── files/FileListScreen.kt  文件列表（文件/最近/收藏）
│   │   ├── editor/
│   │   │   ├── EditorScreen.kt      编辑器主界面
│   │   │   ├── MarkdownTransformation.kt  编辑区语法高亮
│   │   │   └── Preview.kt           Markwon 预览渲染
│   │   ├── settings/SettingsScreen.kt
│   │   ├── components/Dialogs.kt    通用弹窗
│   │   └── theme/Theme.kt           主题配色
│   └── util/Export.kt               HTML 导出、分享、打印
└── res/                             图标、主题、字符串、FileProvider 路径
```

## 权限说明

| 权限 | 用途 |
|---|---|
| `INTERNET` | 预览中加载远程图片 |
| `READ_EXTERNAL_STORAGE`（Android 12 及以下） | 读取外部传入的文件路径 |
| `MANAGE_EXTERNAL_STORAGE` | 读取文件管理器以 `file://` 传入的路径（按需开启） |

## 已知限制

- 从其他应用打开的文档是**导入副本**：编辑保存的是应用工作区中的副本，不会写回原文件（系统限制，未获授权的 URI 只读）
- 项目未附带 Gradle Wrapper，需由 Android Studio 同步或手动生成
- 未配置 release 签名，构建 release 包前需自行添加签名配置

## 许可证

暂未指定，如需开源许可请自行添加 `LICENSE` 文件。
