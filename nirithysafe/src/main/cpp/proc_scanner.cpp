#include "proc_scanner.h"
#include <jni.h>
#include <android/log.h>
#include <cstdio>
#include <cstring>
#include <cstdlib>
#include <string>
#include <dirent.h>
#include <sys/stat.h>
#include <unistd.h>

#define TAG "ProcScanner"
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, TAG, __VA_ARGS__)
#define MAX_READ_SIZE 65536

/**
 * 扫描指定目录，返回文件列表（仅名称和类型，不含内容）。
 */
static std::string scanDir(const char *dirPath) {
    DIR *dir = opendir(dirPath);
    if (dir == nullptr) return "";

    std::string result;
    struct dirent *entry;

    while ((entry = readdir(dir)) != nullptr) {
        if (strcmp(entry->d_name, ".") == 0 || strcmp(entry->d_name, "..") == 0) {
            continue;
        }

        std::string fullPath = std::string(dirPath) + "/" + entry->d_name;
        std::string type;

        struct stat st;
        if (lstat(fullPath.c_str(), &st) < 0) {
            type = "ERR";
        } else if (S_ISLNK(st.st_mode)) {
            type = "LINK";
        } else if (S_ISDIR(st.st_mode)) {
            type = "DIR";
        } else if (S_ISREG(st.st_mode)) {
            type = "FILE";
        } else {
            type = "OTHER";
        }

        result += entry->d_name + std::string("|") + type + "\n";
    }

    closedir(dir);
    return result;
}

/**
 * 扫描 /proc/self/ 目录，返回文件列表。
 */
JNIEXPORT jstring JNICALL
Java_com_nirithysafe_config_ProcScanner_scanProcSelf(JNIEnv *env, jclass clazz) {
    std::string result = scanDir("/proc/self");
    LOGD("scanProcSelf: 扫描完成");
    return env->NewStringUTF(result.c_str());
}

/**
 * 扫描 /proc/self/ 下的子目录，返回文件列表。
 */
JNIEXPORT jstring JNICALL
Java_com_nirithysafe_config_ProcScanner_scanProcDir(JNIEnv *env, jclass clazz, jstring subPath) {
    const char *sub = env->GetStringUTFChars(subPath, nullptr);
    if (sub == nullptr) return env->NewStringUTF("");

    std::string fullPath = std::string("/proc/self/") + sub;
    std::string result = scanDir(fullPath.c_str());

    env->ReleaseStringUTFChars(subPath, sub);
    LOGD("scanProcDir: %s 扫描完成", fullPath.c_str());
    return env->NewStringUTF(result.c_str());
}

/**
 * 读取 /proc/self/ 下指定文件的内容，限制 4096 字节。
 * 符号链接文件读取其目标路径，目录列出子条目。
 */
JNIEXPORT jstring JNICALL
Java_com_nirithysafe_config_ProcScanner_readProcFile(JNIEnv *env, jclass clazz, jstring fileName) {
    const char *name = env->GetStringUTFChars(fileName, nullptr);
    if (name == nullptr) return env->NewStringUTF("");

    std::string fullPath = std::string("/proc/self/") + name;

    struct stat st;
    if (lstat(fullPath.c_str(), &st) == 0 && S_ISLNK(st.st_mode)) {
        char linkBuf[1024];
        ssize_t len = readlink(fullPath.c_str(), linkBuf, sizeof(linkBuf) - 1);
        env->ReleaseStringUTFChars(fileName, name);
        if (len < 0) return env->NewStringUTF("");
        linkBuf[len] = '\0';
        return env->NewStringUTF(linkBuf);
    }

    if (lstat(fullPath.c_str(), &st) == 0 && S_ISDIR(st.st_mode)) {
        std::string list = scanDir(fullPath.c_str());
        env->ReleaseStringUTFChars(fileName, name);
        return env->NewStringUTF(list.c_str());
    }

    FILE *fp = fopen(fullPath.c_str(), "r");
    env->ReleaseStringUTFChars(fileName, name);
    if (fp == nullptr) return env->NewStringUTF("");

    char buf[MAX_READ_SIZE + 1];
    size_t totalRead = fread(buf, 1, MAX_READ_SIZE, fp);
    buf[totalRead] = '\0';
    fclose(fp);

    return env->NewStringUTF(buf);
}