package com.nirithysafe.config

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * 规则运行状态
 */
class RuleState(val rule: RuleConfig) {
    val running = mutableStateOf(false)
    val lastCheckTime = mutableStateOf(0L)
    val logs = mutableStateListOf<RuleLog>()
    var job: Job? = null
}

/**
 * 基于规则引擎的监控调度器
 */
object MonitorManager {

    private const val TAG = "MonitorManager"
    private const val MAX_LOGS = 100

    private val scope = CoroutineScope(Dispatchers.IO)
    val states = mutableStateListOf<RuleState>()

    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /** 添加规则，自动启动并持久化 */
    fun addRule(rule: RuleConfig): RuleState {
        val state = RuleState(rule)
        states.add(state)
        startRule(state)
        persist()
        return state
    }

    /** 启动规则监控 */
    fun startRule(state: RuleState) {
        if (state.running.value) return
        state.running.value = true
        state.job = scope.launch {
            while (state.running.value) {
                try {
                    val log = RuleEngine.checkRule(state.rule)
                    if (log != null) {
                        state.logs.add(0, log)
                        if (state.logs.size > MAX_LOGS) {
                            state.logs.removeAt(state.logs.size - 1)
                        }
                    }
                    state.lastCheckTime.value = System.currentTimeMillis()
                } catch (e: Exception) {
                    Log.e(TAG, "规则执行异常: ${state.rule.name}", e)
                }
                delay(state.rule.intervalMs)
            }
        }
    }

    /** 停止规则监控 */
    fun stopRule(state: RuleState) {
        state.running.value = false
        state.job?.cancel()
        state.job = null
    }

    /** 删除规则，停止监控并持久化 */
    fun removeRule(state: RuleState) {
        stopRule(state)
        states.remove(state)
        persist()
    }

    /** 清除日志 */
    fun clearLogs(state: RuleState) {
        state.logs.clear()
    }

    /** 加载已保存规则并全部启动 */
    fun loadAndStartAll() {
        val saved = RuleStorage.load()
        for (rule in saved) {
            val state = RuleState(rule)
            states.add(state)
            startRule(state)
        }
        Log.d(TAG, "已加载并启动 ${saved.size} 条规则")
    }

    /** 持久化当前规则 */
    private fun persist() {
        val rules = states.map { it.rule }
        RuleStorage.save(rules)
    }

    // ── 文件操作 ──

    /** 删除文件/目录 */
    fun deleteFile(path: String): Boolean {
        return try {
            val file = File(path)
            val ok = if (file.isDirectory) file.deleteRecursively() else file.delete()
            Log.d(TAG, "删除: $path -> $ok")
            ok
        } catch (e: Exception) {
            Log.e(TAG, "删除失败: $path", e)
            false
        }
    }

    /** 复制路径到剪贴板 */
    fun copyToClipboard(path: String) {
        val ctx = appContext ?: return
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("path", path))
        Toast.makeText(ctx, "已复制: $path", Toast.LENGTH_SHORT).show()
    }
}