package com.nirithysafe.config

import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 规则持久化存储。
 * 保存/加载规则到 /sdcard/rules.json。
 */
object RuleStorage {

    private const val TAG = "RuleStorage"
    private const val DEFAULT_FILE = "/sdcard/proc_rules.json"

    /**
     * 保存所有规则到默认文件。
     */
    fun save(rules: List<RuleConfig>): Boolean {
        return saveTo(rules, DEFAULT_FILE)
    }

    /**
     * 保存规则到指定路径。
     */
    fun saveTo(rules: List<RuleConfig>, path: String): Boolean {
        return try {
            val jsonArray = JSONArray()
            for (rule in rules) {
                val obj = JSONObject().apply {
                    put("id", rule.id)
                    put("name", rule.name)
                    put("targetPath", rule.targetPath)
                    put("detectType", rule.detectType.name)
                    put("compareValue", rule.compareValue)
                    put("intervalMs", rule.intervalMs)
                }
                jsonArray.put(obj)
            }
            File(path).writeText(jsonArray.toString(2))
            Log.d(TAG, "规则已保存: $path (${rules.size} 条)")
            true
        } catch (e: Exception) {
            Log.e(TAG, "保存规则失败: $path", e)
            false
        }
    }

    /**
     * 从默认文件加载规则。
     */
    fun load(): List<RuleConfig> {
        return loadFrom(DEFAULT_FILE)
    }

    /**
     * 从指定路径加载规则。
     */
    fun loadFrom(path: String): List<RuleConfig> {
        return try {
            val file = File(path)
            if (!file.exists()) return emptyList()
            val json = file.readText()
            val jsonArray = JSONArray(json)
            val rules = mutableListOf<RuleConfig>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val rule = RuleConfig(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    targetPath = obj.getString("targetPath"),
                    detectType = DetectType.valueOf(obj.getString("detectType")),
                    compareValue = obj.optString("compareValue", ""),
                    intervalMs = obj.optLong("intervalMs", 2000L)
                )
                rules.add(rule)
            }
            Log.d(TAG, "规则已加载: $path (${rules.size} 条)")
            rules
        } catch (e: Exception) {
            Log.e(TAG, "加载规则失败: $path", e)
            emptyList()
        }
    }

    /**
     * 获取默认存储路径。
     */
    fun getDefaultPath(): String = DEFAULT_FILE
}