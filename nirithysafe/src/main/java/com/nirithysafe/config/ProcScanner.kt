package com.nirithysafe.config

import android.util.Log
import java.io.File

/**
 * Proc 文件扫描器。
 * 扫描 /proc/self/ 目录、读取文件内容、导出到 /sdcard/。
 */
object ProcScanner {

    private const val TAG = "ProcScanner"

    init {
        System.loadLibrary("nirithySafe")
    }

    /** 扫描 /proc/self/ 目录，返回 "名称|类型\\n" 格式列表 */
    external fun scanProcSelf(): String

    /** 扫描 /proc/self/ 下的子目录 */
    external fun scanProcDir(subPath: String): String

    /** 读取 /proc/self/ 下指定文件的内容，限制 64KB */
    external fun readProcFile(fileName: String): String

    /** 导出指定文件内容到 /sdcard/proc_{fileName}.txt */
    fun exportFile(fileName: String): Boolean {
        return try {
            val content = readProcFile(fileName)
            val safeName = fileName.replace("/", "_")
            val outFile = File("/sdcard/proc_$safeName.txt")
            outFile.writeText(content)
            Log.d(TAG, "导出成功: ${outFile.absolutePath}")
            true
        } catch (e: Exception) {
            Log.e(TAG, "导出失败: ${e.message}", e)
            false
        }
    }

    // ── 通用文件操作（非 proc 目录） ──

    /** 扫描任意目录，返回 "名称|类型\\n" 格式 */
    fun scanDir(path: String): String {
        val dir = File(path)
        if (!dir.exists() || !dir.isDirectory) return ""
        val sb = StringBuilder()
        dir.listFiles()?.sortedBy { it.name }?.forEach { f ->
            val type = when {
                f.isDirectory -> "DIR"
                f.isFile -> "FILE"
                else -> "OTHER"
            }
            sb.appendLine("${f.name}|$type")
        }
        return sb.toString()
    }

    /** 读取任意文件内容，限制 64KB */
    fun readFile(path: String): String {
        return try {
            val f = File(path)
            if (!f.exists() || !f.isFile) return "(无法读取)"
            if (f.length() > 65536) {
                f.readText().take(65536) + "...(截断)"
            } else {
                f.readText()
            }
        } catch (e: Exception) {
            "(读取失败: ${e.message})"
        }
    }

    /** 导出任意文件内容到 /sdcard/ */
    fun exportFileGeneral(path: String): Boolean {
        return try {
            val content = readFile(path)
            val safeName = path.replace("/", "_").replace(":", "")
            val outFile = File("/sdcard/export_$safeName.txt")
            outFile.writeText(content)
            Log.d(TAG, "导出成功: ${outFile.absolutePath}")
            true
        } catch (e: Exception) {
            Log.e(TAG, "导出失败: ${e.message}", e)
            false
        }
    }
}

/** 解析扫描结果 "名称|类型\\n" 为条目列表 */
data class ScanEntry(val name: String, val type: String)

fun parseScanResult(raw: String): List<ScanEntry> {
    if (raw.isBlank()) return emptyList()
    return raw.lines()
        .filter { it.isNotBlank() }
        .mapNotNull { line ->
            val parts = line.split("|", limit = 2)
            if (parts.size >= 2) ScanEntry(parts[0], parts[1])
            else ScanEntry(parts[0], "")
        }
}