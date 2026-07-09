package com.nirithysafe.config

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    var exportPath by remember { mutableStateOf(RuleStorage.getDefaultPath()) }
    var importPath by remember { mutableStateOf("") }
    var showImport by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // ── 规则管理 ──
            Text("规则管理", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(8.dp))
            Text("当前规则: ${MonitorManager.states.size} 条", fontSize = 14.sp)

            Spacer(Modifier.height(8.dp))
            Row {
                Button(onClick = {
                    MonitorManager.states.forEach { MonitorManager.startRule(it) }
                    Toast.makeText(context, "全部启动", Toast.LENGTH_SHORT).show()
                }, modifier = Modifier.weight(1f)) {
                    Text("全部启动", fontSize = 13.sp)
                }
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    MonitorManager.states.forEach { MonitorManager.stopRule(it) }
                    Toast.makeText(context, "全部暂停", Toast.LENGTH_SHORT).show()
                }, modifier = Modifier.weight(1f)) {
                    Text("全部暂停", fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    MonitorManager.states.toList().forEach { MonitorManager.removeRule(it) }
                    Toast.makeText(context, "已删除全部规则", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth(),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color.Red)
            ) {
                Text("删除全部规则", color = Color.White, fontSize = 13.sp)
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

            // ── 导出/导入 ──
            Text("导出/导入规则", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                exportPath,
                { exportPath = it },
                label = { Text("导出路径") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Button(onClick = {
                val rules = MonitorManager.states.map { it.rule }
                val ok = RuleStorage.saveTo(rules, exportPath)
                val msg = if (ok) "已导出到 $exportPath" else "导出失败"
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }, modifier = Modifier.fillMaxWidth()) {
                Text("导出规则", fontSize = 13.sp)
            }

            Spacer(Modifier.height(12.dp))
            TextButton(onClick = { showImport = !showImport }) {
                Text(if (showImport) "收起导入 ▲" else "导入规则 ▼", fontSize = 13.sp)
            }
            if (showImport) {
                OutlinedTextField(
                    importPath,
                    { importPath = it },
                    label = { Text("导入路径") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                Button(onClick = {
                    val loaded = RuleStorage.loadFrom(importPath)
                    loaded.forEach { MonitorManager.addRule(it) }
                    RuleStorage.save(MonitorManager.states.map { it.rule })
                    Toast.makeText(context, "已导入 ${loaded.size} 条规则", Toast.LENGTH_SHORT).show()
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("导入规则", fontSize = 13.sp)
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

            // ── 关于 ──
            TextButton(onClick = { showAbout = !showAbout }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Info, null, Modifier.padding(end = 4.dp))
                    Text("关于", fontSize = 14.sp)
                }
            }
            if (showAbout) {
                Text("Nirithy Safe", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("版本: 1.0", fontSize = 13.sp, color = Color.Gray)
                Text("开箱即用的检测配置工具", fontSize = 12.sp, color = Color.Gray)
            }
        }
    }
}