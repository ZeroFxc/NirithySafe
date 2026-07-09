package com.nirithysafe.config

import android.content.Context

/**
 * 预定义目录枚举
 */
enum class PredefinedDir(val label: String, val variable: String) {
    PROC("Proc", "{proc_dir}"),
    PRI("Pri", "{pri_dir}"),
    PUB("Pub", "{pub_dir}"),
    APK("APK", "{apk_path}")
}

/**
 * 预定义目录路径管理。
 * 使用前需调用 init() 初始化。
 */
object PredefinedPaths {

    private var pkgName: String = ""
    private var apkPath: String = ""
    private var procDir: String = "/proc/self"
    private var priDir: String = ""
    private var pubDir: String = ""

    /** 初始化，需在 Application 或 Activity 中调用 */
    fun init(context: Context) {
        pkgName = context.packageName
        apkPath = context.packageCodePath
        procDir = "/proc/self"
        priDir = "/data/data/$pkgName"
        pubDir = "/sdcard/Android/data/$pkgName"
    }

    /** 获取指定预定义目录的路径 */
    fun getPath(dir: PredefinedDir): String = when (dir) {
        PredefinedDir.PROC -> procDir
        PredefinedDir.PRI -> priDir
        PredefinedDir.PUB -> pubDir
        PredefinedDir.APK -> apkPath
    }

    /** 判断路径是否对应某个预定义目录 */
    fun getDirForPath(path: String): PredefinedDir? = when {
        path == procDir || path.startsWith("$procDir/") -> PredefinedDir.PROC
        path == priDir || path.startsWith("$priDir/") -> PredefinedDir.PRI
        path == pubDir || path.startsWith("$pubDir/") -> PredefinedDir.PUB
        path == apkPath -> PredefinedDir.APK
        else -> null
    }

    /** 将路径中的变量替换为实际路径 */
    fun resolvePath(raw: String): String {
        return raw
            .replace("{proc_dir}", procDir)
            .replace("{pri_dir}", priDir)
            .replace("{pub_dir}", pubDir)
            .replace("{apk_path}", apkPath)
    }

    /** 获取所有变量列表（用于 UI 提示） */
    fun getVariables(): List<Pair<String, String>> = listOf(
        "{proc_dir}" to procDir,
        "{pri_dir}" to priDir,
        "{pub_dir}" to pubDir,
        "{apk_path}" to apkPath
    )
}