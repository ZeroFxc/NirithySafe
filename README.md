# Nirithy Safe

Android 可集成检测模块，提供 proc 文件扫描、规则引擎监控与可视化配置。

## 模块结构

| 模块 | 类型 | 说明 |
|------|------|------|
| `nirithysafe` | Android Library | 核心检测引擎，可嵌入任意 App |
| `app` | Android Application | 可视化配置界面，开箱即用 |

## 功能

- `/proc/self/` 文件系统浏览与预览
- 12 种检测类型（文件存在/内容/大小/文件名/目录扫描等）
- 规则引擎：定时轮询、自动告警、日志记录
- 规则导入/导出（JSON）
- 自适应主题（Material 3 动态取色）

## 集成

```kotlin
// 依赖 nirithysafe 模块后
PredefinedPaths.init(context)
MonitorManager.init(context)
MonitorManager.loadAndStartAll()

// 添加监控规则
MonitorManager.addRule(RuleConfig(
    name = "检测 maps",
    targetPath = "{proc_dir}/maps",
    detectType = DetectType.CONTENT_CONTAINS,
    compareValue = "frida",
    intervalMs = 2000L
))
```

## 构建

```bash
./gradlew assembleDebug
```

## 包名

`com.nirithysafe.config`