package com.nirithysafe.config

import android.util.Log
import java.io.File

/**
 * 检测类型
 */
enum class DetectType(val label: String, val inputLabel: String, val needInput: Boolean) {
    FILE_EXISTS("文件存在", "", false),
    FILE_NOT_EXISTS("文件不存在", "", false),
    CONTENT_CONTAINS("内容包含", "包含内容", true),
    CONTENT_EQUALS("内容等于", "等于内容", true),
    FILE_SIZE_GT("大小大于", "大小(字节)", true),
    FILE_SIZE_LT("大小小于", "大小(字节)", true),
    FILE_NAME_CONTAINS("文件名包含", "文件名", true),
    FILE_NAME_EQUALS("文件名等于", "文件名", true),
    DIR_FILE_COUNT_GT("目录文件数大于", "文件数量", true),
    DIR_FILE_COUNT_LT("目录文件数小于", "文件数量", true),
    DIR_ANY_FILE_CONTENT_CONTAINS("目录任意文件内容包含", "包含内容", true),
    DIR_NAMED_FILE_CONTENT_CONTAINS("目录指定文件内容包含", "文件名:内容", true)
}

/**
 * 规则配置
 */
data class RuleConfig(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val targetPath: String,   // 可含变量如 {pri_dir}/files/test.txt
    val detectType: DetectType,
    val compareValue: String, // 比较值，可含变量
    val intervalMs: Long = 2000L
)

/**
 * 规则日志
 */
data class RuleLog(
    val timestamp: Long,
    val message: String
)

/**
 * 规则引擎：管理规则列表，执行检测逻辑。
 */
object RuleEngine {

    private const val TAG = "RuleEngine"

    /** 执行单条规则检测，返回匹配时的日志消息，无匹配返回 null */
    fun checkRule(rule: RuleConfig): RuleLog? {
        val resolvedPath = PredefinedPaths.resolvePath(rule.targetPath)
        val resolvedValue = PredefinedPaths.resolvePath(rule.compareValue)
        val file = File(resolvedPath)

        return try {
            when (rule.detectType) {
                DetectType.FILE_EXISTS -> {
                    if (file.exists()) {
                        RuleLog(System.currentTimeMillis(), "文件存在: $resolvedPath")
                    } else null
                }
                DetectType.FILE_NOT_EXISTS -> {
                    if (!file.exists()) {
                        RuleLog(System.currentTimeMillis(), "文件不存在: $resolvedPath")
                    } else null
                }
                DetectType.CONTENT_CONTAINS -> {
                    if (!file.exists() || !file.isFile) return null
                    val content = file.readText()
                    if (content.contains(resolvedValue, ignoreCase = true)) {
                        RuleLog(System.currentTimeMillis(), "内容包含「$resolvedValue」: $resolvedPath")
                    } else null
                }
                DetectType.CONTENT_EQUALS -> {
                    if (!file.exists() || !file.isFile) return null
                    val content = file.readText().trim()
                    if (content == resolvedValue.trim()) {
                        RuleLog(System.currentTimeMillis(), "内容等于「$resolvedValue」: $resolvedPath")
                    } else null
                }
                DetectType.FILE_SIZE_GT -> {
                    if (!file.exists() || !file.isFile) return null
                    val threshold = resolvedValue.toLongOrNull() ?: return null
                    if (file.length() > threshold) {
                        RuleLog(System.currentTimeMillis(), "文件大小 ${file.length()} > $threshold: $resolvedPath")
                    } else null
                }
                DetectType.FILE_SIZE_LT -> {
                    if (!file.exists() || !file.isFile) return null
                    val threshold = resolvedValue.toLongOrNull() ?: return null
                    if (file.length() < threshold) {
                        RuleLog(System.currentTimeMillis(), "文件大小 ${file.length()} < $threshold: $resolvedPath")
                    } else null
                }
                DetectType.FILE_NAME_CONTAINS -> {
                    val name = file.name
                    if (name.contains(resolvedValue, ignoreCase = true)) {
                        RuleLog(System.currentTimeMillis(), "文件名包含「$resolvedValue」: $name")
                    } else null
                }
                DetectType.FILE_NAME_EQUALS -> {
                    val name = file.name
                    if (name == resolvedValue) {
                        RuleLog(System.currentTimeMillis(), "文件名等于「$resolvedValue」: $name")
                    } else null
                }
                DetectType.DIR_FILE_COUNT_GT -> {
                    if (!file.exists() || !file.isDirectory) return null
                    val count = file.listFiles()?.size ?: 0
                    val threshold = resolvedValue.toIntOrNull() ?: return null
                    if (count > threshold) {
                        RuleLog(System.currentTimeMillis(), "目录文件数 $count > $threshold: $resolvedPath")
                    } else null
                }
                DetectType.DIR_FILE_COUNT_LT -> {
                    if (!file.exists() || !file.isDirectory) return null
                    val count = file.listFiles()?.size ?: 0
                    val threshold = resolvedValue.toIntOrNull() ?: return null
                    if (count < threshold) {
                        RuleLog(System.currentTimeMillis(), "目录文件数 $count < $threshold: $resolvedPath")
                    } else null
                }
                DetectType.DIR_ANY_FILE_CONTENT_CONTAINS -> {
                    // 扫描目录下所有文件，检测任意文件内容是否包含指定值
                    if (!file.exists() || !file.isDirectory) return null
                    val subFiles = file.listFiles()?.filter { it.isFile } ?: return null
                    for (subFile in subFiles) {
                        try {
                            val content = subFile.readText()
                            if (content.contains(resolvedValue, ignoreCase = true)) {
                                return RuleLog(System.currentTimeMillis(), "目录文件「${subFile.name}」内容包含「$resolvedValue」: $resolvedPath")
                            }
                        } catch (_: Exception) { /* 跳过无法读取的文件 */ }
                    }
                    null
                }
                DetectType.DIR_NAMED_FILE_CONTENT_CONTAINS -> {
                    // 比较值格式: "文件名:内容"，扫描目录中指定文件是否包含指定内容
                    if (!file.exists() || !file.isDirectory) return null
                    val colonIdx = resolvedValue.indexOf(':')
                    if (colonIdx <= 0) return null
                    val targetFileName = resolvedValue.substring(0, colonIdx)
                    val targetContent = resolvedValue.substring(colonIdx + 1)
                    val targetFile = File(file, targetFileName)
                    if (!targetFile.exists() || !targetFile.isFile) return null
                    try {
                        val content = targetFile.readText()
                        if (content.contains(targetContent, ignoreCase = true)) {
                            RuleLog(System.currentTimeMillis(), "目录文件「$targetFileName」内容包含「$targetContent」: $resolvedPath")
                        } else null
                    } catch (e: Exception) {
                        null
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "规则检测异常: ${rule.name}", e)
            null
        }
    }
}