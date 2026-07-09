package com.nirithysafe.config

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ── Activity ──

class MainActivity : ComponentActivity() {

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    private val manageStorageLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { }

    private fun hasStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:$packageName")
            }
            manageStorageLauncher.launch(intent)
            Toast.makeText(this, "请授予「所有文件访问权限」后重试", Toast.LENGTH_LONG).show()
        } else {
            requestPermissionLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    private fun doExport(path: String) {
        if (!hasStoragePermission()) { requestStoragePermission(); return }
        val isProc = path.startsWith("/proc/self")
        val success = if (isProc) {
            val rel = path.removePrefix("/proc/self/").removePrefix("/proc/self")
            ProcScanner.exportFile(rel)
        } else {
            ProcScanner.exportFileGeneral(path)
        }
        Toast.makeText(this, if (success) "已导出" else "导出失败", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        PredefinedPaths.init(this)
        MonitorManager.init(this)

        // 启动时自动加载已保存规则
        MonitorManager.loadAndStartAll()

        setContent {
            MyApplicationTheme {
                AppMain(
                    onExport = { doExport(it) },
                    onDelete = { path ->
                        val ok = MonitorManager.deleteFile(path)
                        Toast.makeText(this, if (ok) "已删除" else "删除失败", Toast.LENGTH_SHORT).show()
                    },
                    onCopyPath = { MonitorManager.copyToClipboard(it) }
                )
            }
        }
    }
}

// ── 工具 ──

private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
private fun formatTime(ts: Long) = if (ts == 0L) "--:--:--" else timeFormat.format(Date(ts))
private val intervalOptions = listOf(1000L to "1s", 2000L to "2s", 5000L to "5s", 10000L to "10s")
private fun iconForType(type: String): ImageVector = when (type) {
    "DIR" -> Icons.Filled.Folder; "LINK" -> Icons.Filled.Link; else -> Icons.AutoMirrored.Filled.InsertDriveFile
}

// 检测类型分组
private val detectTypeGroups = listOf(
    "文件检测" to listOf(DetectType.FILE_EXISTS, DetectType.FILE_NOT_EXISTS),
    "内容检测" to listOf(DetectType.CONTENT_CONTAINS, DetectType.CONTENT_EQUALS),
    "属性检测" to listOf(DetectType.FILE_SIZE_GT, DetectType.FILE_SIZE_LT, DetectType.FILE_NAME_CONTAINS, DetectType.FILE_NAME_EQUALS),
    "目录检测" to listOf(DetectType.DIR_FILE_COUNT_GT, DetectType.DIR_FILE_COUNT_LT, DetectType.DIR_ANY_FILE_CONTENT_CONTAINS, DetectType.DIR_NAMED_FILE_CONTENT_CONTAINS)
)

// ── 主界面 ──

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AppMain(
    onExport: (String) -> Unit,
    onDelete: (String) -> Unit,
    onCopyPath: (String) -> Unit
) {
    var showSettings by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(PredefinedDir.PROC) }

    if (showSettings) {
        SettingsPage(onBack = { showSettings = false })
        return
    }

    Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        TopAppBar(
            title = { Text("File Manager", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            actions = {
                IconButton(onClick = { showSettings = true }) {
                    Icon(Icons.Filled.Settings, "设置")
                }
            }
        )

        TabRow(selectedTabIndex = PredefinedDir.entries.indexOf(selectedTab)) {
            PredefinedDir.entries.forEach { dir ->
                Tab(selected = selectedTab == dir, onClick = { selectedTab = dir }, text = { Text(dir.label, fontSize = 13.sp) })
            }
        }

        when (selectedTab) {
            PredefinedDir.PROC -> ProcTabContent(onExport, onDelete, onCopyPath)
            PredefinedDir.PRI -> DirTabContent(PredefinedPaths.getPath(PredefinedDir.PRI), onExport, onDelete, onCopyPath)
            PredefinedDir.PUB -> DirTabContent(PredefinedPaths.getPath(PredefinedDir.PUB), onExport, onDelete, onCopyPath)
            PredefinedDir.APK -> ApkTabView(PredefinedPaths.getPath(PredefinedDir.APK), onExport, onCopyPath)
        }

        RuleListSection()
    }
}

// ── 长按上下文菜单 ──

@Composable
fun FileContextMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    isDir: Boolean,
    onPreview: (() -> Unit)?,
    onExport: () -> Unit,
    onAddMonitor: () -> Unit,
    onCopyPath: () -> Unit,
    onDelete: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (!isDir && onPreview != null) {
            DropdownMenuItem(text = { Row { Icon(Icons.Filled.Visibility, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("预览") } }, onClick = { onDismiss(); onPreview() })
        }
        DropdownMenuItem(text = { Row { Icon(Icons.Filled.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("导出") } }, onClick = { onDismiss(); onExport() })
        DropdownMenuItem(text = { Row { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("添加监控") } }, onClick = { onDismiss(); onAddMonitor() })
        DropdownMenuItem(text = { Row { Icon(Icons.Filled.ContentCopy, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("复制路径") } }, onClick = { onDismiss(); onCopyPath() })
        DropdownMenuItem(text = { Row { Icon(Icons.Filled.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("删除", color = Color.Red) } }, onClick = { onDismiss(); onDelete() })
    }
}

// ── Proc Tab ──

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProcTabContent(
    onExport: (String) -> Unit,
    onDelete: (String) -> Unit,
    onCopyPath: (String) -> Unit
) {
    var currentPath by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf(parseScanResult(ProcScanner.scanProcSelf())) }
    var previewPath by remember { mutableStateOf<String?>(null) }
    var previewContent by remember { mutableStateOf("") }
    // 长按菜单
    var contextMenuPath by remember { mutableStateOf("") }
    var contextMenuIsDir by remember { mutableStateOf(false) }
    var showContextMenu by remember { mutableStateOf(false) }
    // 添加监控对话框
    var showAddMonitor by remember { mutableStateOf(false) }
    var addMonitorPath by remember { mutableStateOf("") }

    fun fullPath(name: String) = if (currentPath.isEmpty()) name else "$currentPath/$name"
    fun navigateTo(path: String) {
        currentPath = path
        entries = if (path.isEmpty()) parseScanResult(ProcScanner.scanProcSelf())
        else parseScanResult(ProcScanner.scanProcDir(path))
    }

    Column {
        if (currentPath.isNotEmpty()) {
            TextButton(onClick = { navigateTo(currentPath.substringBeforeLast("/", "")) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp)); Text("返回上级", fontSize = 13.sp)
            }
        }
        Text("单击进入目录 | 单击预览文件 | 长按菜单", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        HorizontalDivider()
        entries.forEach { entry ->
            val isDir = entry.type == "DIR"
            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                        .combinedClickable(
                            onClick = {
                                if (isDir) navigateTo(fullPath(entry.name))
                                else { previewPath = fullPath(entry.name); previewContent = ProcScanner.readProcFile(previewPath!!) }
                            },
                            onLongClick = {
                                contextMenuPath = "/proc/self/${fullPath(entry.name)}"
                                contextMenuIsDir = isDir
                                showContextMenu = true
                            }
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(iconForType(entry.type), null, Modifier.size(24.dp), tint = if (isDir) Color(0xFF1976D2) else Color.Gray)
                    Spacer(Modifier.width(10.dp))
                    Text(entry.name, fontSize = 14.sp, fontWeight = if (isDir) FontWeight.Medium else FontWeight.Normal)
                }
                FileContextMenu(
                    expanded = showContextMenu && contextMenuPath.endsWith("/${entry.name}"),
                    onDismiss = { showContextMenu = false },
                    isDir = contextMenuIsDir,
                    onPreview = if (!contextMenuIsDir) { { previewPath = contextMenuPath; previewContent = ProcScanner.readProcFile(fullPath(entry.name)) } } else null,
                    onExport = { onExport(contextMenuPath) },
                    onAddMonitor = { addMonitorPath = contextMenuPath; showAddMonitor = true },
                    onCopyPath = { onCopyPath(contextMenuPath) },
                    onDelete = { onDelete(contextMenuPath); navigateTo(currentPath) }
                )
            }
            HorizontalDivider()
        }
    }

    if (previewPath != null) { PreviewDialog(previewPath!!, previewContent) { previewPath = null } }
    // 添加监控对话框（自动填充路径）
    if (showAddMonitor) { AddRuleDialog(path = addMonitorPath, onDismiss = { showAddMonitor = false }) }
}

// ── 通用目录 Tab ──

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DirTabContent(
    rootPath: String,
    onExport: (String) -> Unit,
    onDelete: (String) -> Unit,
    onCopyPath: (String) -> Unit
) {
    var currentPath by remember { mutableStateOf(rootPath) }
    var entries by remember { mutableStateOf(parseScanResult(ProcScanner.scanDir(currentPath))) }
    var previewPath by remember { mutableStateOf<String?>(null) }
    var previewContent by remember { mutableStateOf("") }
    var contextMenuPath by remember { mutableStateOf("") }
    var contextMenuIsDir by remember { mutableStateOf(false) }
    var showContextMenu by remember { mutableStateOf(false) }
    var showAddMonitor by remember { mutableStateOf(false) }
    var addMonitorPath by remember { mutableStateOf("") }

    fun navigateTo(path: String) {
        currentPath = path
        entries = parseScanResult(ProcScanner.scanDir(path))
    }

    Column {
        if (currentPath != rootPath) {
            TextButton(onClick = { navigateTo(File(currentPath).parent ?: rootPath) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp)); Text("返回上级", fontSize = 13.sp)
            }
        }
        Text(currentPath, fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        Text("单击进入目录 | 单击预览文件 | 长按菜单", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        HorizontalDivider()
        if (entries.isEmpty()) Text("(空目录)", modifier = Modifier.padding(16.dp), color = Color.Gray)
        entries.forEach { entry ->
            val isDir = entry.type == "DIR"
            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                        .combinedClickable(
                            onClick = {
                                if (isDir) navigateTo("$currentPath/${entry.name}")
                                else { previewPath = "$currentPath/${entry.name}"; previewContent = ProcScanner.readFile(previewPath!!) }
                            },
                            onLongClick = {
                                contextMenuPath = "$currentPath/${entry.name}"
                                contextMenuIsDir = isDir
                                showContextMenu = true
                            }
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(iconForType(entry.type), null, Modifier.size(24.dp), tint = if (isDir) Color(0xFF1976D2) else Color.Gray)
                    Spacer(Modifier.width(10.dp))
                    Text(entry.name, fontSize = 14.sp, fontWeight = if (isDir) FontWeight.Medium else FontWeight.Normal)
                }
                FileContextMenu(
                    expanded = showContextMenu && contextMenuPath.endsWith("/${entry.name}"),
                    onDismiss = { showContextMenu = false },
                    isDir = contextMenuIsDir,
                    onPreview = if (!contextMenuIsDir) { { previewPath = contextMenuPath; previewContent = ProcScanner.readFile(contextMenuPath) } } else null,
                    onExport = { onExport(contextMenuPath) },
                    onAddMonitor = { addMonitorPath = contextMenuPath; showAddMonitor = true },
                    onCopyPath = { onCopyPath(contextMenuPath) },
                    onDelete = { onDelete(contextMenuPath); navigateTo(currentPath) }
                )
            }
            HorizontalDivider()
        }
    }

    if (previewPath != null) { PreviewDialog(previewPath!!, previewContent) { previewPath = null } }
    if (showAddMonitor) { AddRuleDialog(path = addMonitorPath, onDismiss = { showAddMonitor = false }) }
}

// ── APK Tab ──

@Composable
fun ApkTabView(apkPath: String, onExport: (String) -> Unit, onCopyPath: (String) -> Unit) {
    val file = File(apkPath)
    Column(modifier = Modifier.padding(16.dp)) {
        if (file.exists()) {
            Text("APK 路径", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(apkPath, fontSize = 12.sp, color = Color.Gray, fontFamily = FontFamily.Monospace)
            Spacer(Modifier.height(8.dp))
            Text("大小: ${file.length() / 1024} KB", fontSize = 13.sp)
            Text("修改时间: ${formatTime(file.lastModified())}", fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Row {
                Button(onClick = { onExport(apkPath) }, modifier = Modifier.weight(1f)) { Text("导出", fontSize = 12.sp) }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { onCopyPath(apkPath) }, modifier = Modifier.weight(1f)) { Text("复制路径", fontSize = 12.sp) }
            }
        } else {
            Text("APK 文件不存在", color = Color.Red)
            Text(apkPath, fontSize = 12.sp, color = Color.Gray)
        }
    }
}

// ── 预览对话框 ──

@Composable
fun PreviewDialog(path: String, content: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Row(verticalAlignment = Alignment.CenterVertically) { Text("预览", Modifier.weight(1f), fontSize = 16.sp); IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, "关闭") } } },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(path, fontSize = 11.sp, color = Color.Gray, fontFamily = FontFamily.Monospace); Spacer(Modifier.height(8.dp)); Text(content.ifEmpty { "(空)" }, fontSize = 12.sp, fontFamily = FontFamily.Monospace) } },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

// ── 添加规则对话框（带自动填充路径） ──

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddRuleDialog(path: String = "", onDismiss: () -> Unit) {
    var ruleName by remember { mutableStateOf("") }
    var rulePath by remember { mutableStateOf(path) }
    var ruleType by remember { mutableStateOf(DetectType.CONTENT_CONTAINS) }
    var ruleValue by remember { mutableStateOf("") }
    var ruleInterval by remember { mutableStateOf(2000L) }
    // 分组折叠
    var expandedGroups by remember { mutableStateOf(setOf("内容检测")) }
    var showPathPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加监控规则") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(ruleName, { ruleName = it }, label = { Text("规则名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(rulePath, { rulePath = it }, label = { Text("目标路径") }, singleLine = true, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(4.dp))
                    Button(onClick = { showPathPicker = true }) { Text("浏览", fontSize = 12.sp) }
                }
                Text("变量: {proc_dir} {pri_dir} {pub_dir} {apk_path}", fontSize = 10.sp, color = Color.Gray)
                Spacer(Modifier.height(8.dp))
                // 分组的检测类型
                Text("检测类型:", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                detectTypeGroups.forEach { (groupName, types) ->
                    val expanded = expandedGroups.contains(groupName)
                    TextButton(onClick = {
                        expandedGroups = if (expanded) expandedGroups - groupName else expandedGroups + groupName
                    }) {
                        Text(if (expanded) "▼ $groupName" else "▶ $groupName", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    if (expanded) {
                        FlowRow {
                            types.forEach { dt ->
                                FilterChip(selected = ruleType == dt, onClick = { ruleType = dt }, label = { Text(dt.label, fontSize = 11.sp) })
                                Spacer(Modifier.width(4.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                // 比较值输入框：根据检测类型动态显示 label，文件存在/不存在则隐藏
                AnimatedVisibility(ruleType.needInput) {
                    Column {
                        OutlinedTextField(ruleValue, { ruleValue = it }, label = { Text(ruleType.inputLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                    }
                }
                Text("轮询间隔:", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Row { intervalOptions.forEach { (ms, l) -> FilterChip(selected = ruleInterval == ms, onClick = { ruleInterval = ms }, label = { Text(l, fontSize = 11.sp) }); Spacer(Modifier.width(4.dp)) } }
                Spacer(Modifier.height(12.dp))
                Button(onClick = {
                    if (ruleName.isNotBlank() && rulePath.isNotBlank()) {
                        MonitorManager.addRule(RuleConfig(name = ruleName.trim(), targetPath = rulePath.trim(), detectType = ruleType, compareValue = ruleValue.trim(), intervalMs = ruleInterval))
                        onDismiss()
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("添加") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )

    if (showPathPicker) {
        PathPickerDialog(onSelect = { rulePath = it; showPathPicker = false }, onDismiss = { showPathPicker = false })
    }
}

// ── 路径浏览对话框 ──

@Composable
fun PathPickerDialog(onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    var selectedDir by remember { mutableStateOf(PredefinedDir.PROC) }
    var currentPath by remember { mutableStateOf(PredefinedPaths.getPath(PredefinedDir.PROC)) }
    var entries by remember { mutableStateOf(parseScanResult(ProcScanner.scanDir(currentPath))) }

    fun navigateTo(path: String) {
        currentPath = path
        entries = if (path.startsWith("/proc/self")) {
            val rel = path.removePrefix("/proc/self/").removePrefix("/proc/self")
            if (rel.isEmpty()) parseScanResult(ProcScanner.scanProcSelf()) else parseScanResult(ProcScanner.scanProcDir(rel))
        } else parseScanResult(ProcScanner.scanDir(path))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择目标路径") },
        text = {
            Column {
                Row { PredefinedDir.entries.forEach { dir -> FilterChip(selected = selectedDir == dir, onClick = { selectedDir = dir; navigateTo(PredefinedPaths.getPath(dir)) }, label = { Text(dir.label, fontSize = 11.sp) }); Spacer(Modifier.width(4.dp)) } }
                Spacer(Modifier.height(4.dp))
                Text(currentPath, fontSize = 11.sp, color = Color.Gray, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                if (currentPath != PredefinedPaths.getPath(selectedDir) && currentPath != "/") {
                    TextButton(onClick = { navigateTo(File(currentPath).parent ?: currentPath) }) { Text("← 返回上级", fontSize = 12.sp) }
                }
                Column(Modifier.height(250.dp).verticalScroll(rememberScrollState())) {
                    entries.forEach { entry ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable {
                            val full = "$currentPath/${entry.name}"
                            if (entry.type == "DIR") navigateTo(full)
                            else {
                                val dir = PredefinedPaths.getDirForPath(currentPath)
                                onSelect(if (dir != null) "${dir.variable}/${entry.name}" else full)
                            }
                        }.padding(vertical = 6.dp)) {
                            Icon(iconForType(entry.type), null, Modifier.size(18.dp), tint = if (entry.type == "DIR") Color(0xFF1976D2) else Color.Gray)
                            Spacer(Modifier.width(8.dp)); Text(entry.name, fontSize = 13.sp)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Button(onClick = { val dir = PredefinedPaths.getDirForPath(currentPath); onSelect(if (dir != null) dir.variable else currentPath) }, modifier = Modifier.fillMaxWidth()) { Text("选择当前目录", fontSize = 12.sp) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

// ── 规则列表区 ──

@Composable
fun RuleListSection() {
    var showAddRule by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("监控规则 (${MonitorManager.states.size})", fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = { showAddRule = true }) { Icon(Icons.Filled.Add, "添加规则") }
        }
        HorizontalDivider()
        MonitorManager.states.toList().forEach { state -> RuleItemView(state); HorizontalDivider() }
    }

    if (showAddRule) { AddRuleDialog(onDismiss = { showAddRule = false }) }
}

// ── 单个规则项视图 ──

@Composable
fun RuleItemView(state: RuleState) {
    val rule = state.rule
    val running = state.running.value
    var expanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(if (running) Color(0xFF4CAF50) else Color(0xFF9E9E9E)))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(rule.name, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text("${rule.detectType.label} · ${rule.targetPath} · ${formatTime(state.lastCheckTime.value)}", fontSize = 11.sp, color = Color.Gray, maxLines = 1)
            }
            IconButton(onClick = { if (running) MonitorManager.stopRule(state) else MonitorManager.startRule(state) }, Modifier.size(32.dp)) {
                Icon(if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow, null, Modifier.size(18.dp), tint = if (running) Color(0xFFFF9800) else Color(0xFF4CAF50))
            }
            IconButton(onClick = { MonitorManager.removeRule(state) }, Modifier.size(32.dp)) {
                Icon(Icons.Filled.Delete, null, Modifier.size(18.dp), tint = Color.Red)
            }
        }
        TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "收起 ▲" else "日志 (${state.logs.size}) ▼", fontSize = 12.sp, color = Color(0xFF1976D2)) }
        AnimatedVisibility(expanded) {
            Column(Modifier.padding(start = 4.dp)) {
                if (state.logs.isEmpty()) Text("暂无日志", fontSize = 12.sp, color = Color.Gray)
                else {
                    state.logs.take(10).forEach { log -> Text("[${formatTime(log.timestamp)}] ${log.message}", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Color.DarkGray) }
                    if (state.logs.size > 10) Text("... 还有 ${state.logs.size - 10} 条", fontSize = 11.sp, color = Color.Gray)
                    TextButton(onClick = { MonitorManager.clearLogs(state) }) { Text("清除日志", fontSize = 11.sp) }
                }
            }
        }
    }
}