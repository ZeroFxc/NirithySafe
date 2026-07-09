#ifndef PROC_SCANNER_H
#define PROC_SCANNER_H

#include <jni.h>

#ifdef __cplusplus
extern "C" {
#endif

/**
 * 扫描 /proc/self/ 目录，返回文件列表（不含内容）。
 * 返回格式：每行 "名称|类型"，条目间用换行符分隔。
 * 类型: FILE 普通文件, DIR 目录, LINK 符号链接, OTHER 其他
 */
JNIEXPORT jstring JNICALL
Java_com_nirithysafe_config_ProcScanner_scanProcSelf(JNIEnv *env, jclass clazz);

/**
 * 扫描 /proc/self/ 下的子目录，返回文件列表（不含内容）。
 * @param subPath 相对路径，如 "fd"、"task"、"net" 等
 * @return 格式同 scanProcSelf
 */
JNIEXPORT jstring JNICALL
Java_com_nirithysafe_config_ProcScanner_scanProcDir(JNIEnv *env, jclass clazz, jstring subPath);

/**
 * 读取 /proc/self/ 下指定文件的内容，限制 4096 字节。
 * @param fileName 文件路径（相对于 /proc/self/），如 "maps"、"fd/0"
 * @return 文件内容字符串，读取失败返回空串
 */
JNIEXPORT jstring JNICALL
Java_com_nirithysafe_config_ProcScanner_readProcFile(JNIEnv *env, jclass clazz, jstring fileName);

#ifdef __cplusplus
}
#endif

#endif // PROC_SCANNER_H