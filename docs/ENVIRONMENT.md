# 构建环境快照

记录时间：2026-10-29。所有条目均为本机命令实测输出，不是推断。

## 主机

| 项 | 值 |
|---|---|
| 系统 | Windows NT 10.0.26200（Windows 10/11 内核） |
| PowerShell | 7.6.9 |
| Git | 2.53.0.windows.3 |
| Node（与本项目无关，仅记录） | v24.16.0 |

## 构建工具链（本项目使用）

| 组件 | 版本 | 路径 |
|---|---|---|
| JDK | Temurin 21.0.12.1+1 | `%JAVA_HOME%` |
| Gradle | 8.14.3（wrapper 管理） | `~/.gradle/wrapper/dists/gradle-8.14.3-bin` |
| AGP | 8.13.2 | 由 Version Catalog 解析 |
| Kotlin | 2.2.21 | 同上 |
| KSP | 2.2.21-2.0.5 | 同上 |
| Android SDK | 见下 | `%ANDROID_HOME%` |
| cmdline-tools | 19.0 | `%ANDROID_HOME%\cmdline-tools\latest` |

## Android SDK 组件

| 组件 | 版本 | 说明 |
|---|---|---|
| platforms | android-36、android-37.0 | 37 为镜像自带；36 为本次用 sdkmanager 补装，项目使用 36 |
| build-tools | 35.0.0、36.0.0 | **实际使用 35.0.0**（AGP 8.13.2 默认，构建时自动补装） |
| platform-tools | 37.0.1（adb） | 可用 |
| 设备 | 无 | `adb devices` 为空，无 AVD、无系统镜像 |

## 系统已有但刻意不用的

- `C:\Program Files\Java\jdk-25.0.4.1`（JDK 25）：Gradle 8.14.x 不支持在其上运行，见 DECISIONS ADR-001。
- `~/.gradle/wrapper/dists` 中残留的 `gradle-9.5.0-bin.zip.part`：历史中断下载，与本项目无关。

## 复现步骤（新机器）

```powershell
# 1. JDK 21
#    下载 https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse
#    解压到任意目录，设置 JAVA_HOME

# 2. Android SDK 组件
$sm = '<cmdline-tools>\bin\sdkmanager.bat'
& $sm "platforms;android-36" "build-tools;36.0.0"

# 3. 构建
cd <项目根>
.\gradlew.bat :app:assembleDebug
```
