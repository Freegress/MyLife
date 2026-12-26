# MyLife

MyLife 是一款离线可用的 Android 日程管理应用。把任务、习惯和日程排在同一条时间轴上，长按就能调整当天的安排。数据保存在设备上，无需注册账号。

## 界面预览

| 首页时间轴 | 月视图 | 四象限 |
| :---: | :---: | :---: |
| <img src="docs/images/timeline.png" width="245" alt="时间轴按时间显示安排和当前时刻"> | <img src="docs/images/month.png" width="245" alt="下拉展开月历"> | <img src="docs/images/grid.png" width="245" alt="按重要性和紧急程度整理任务"> |

以上截图使用测试数据。

## 功能

- **时间轴与日历**　左右滑动切换周或月，下拉展开月历。长按任务上下拖动，以 15 分钟为单位调整开始时间。
- **任务与四象限**　按分类、提醒和优先级管理任务，长按拖到其他象限即可调整优先级。重复任务按日期独立记录完成状态。
- **习惯与目标**　支持勾选、计数、时长和数值记录，查看连续打卡天数与达标率。
- **专注**　支持正计时、倒计时和暂停。倒计时到点后进入休息，回到应用时按实际时间恢复。
- **纪念日与个性化**　查看距离目标日期的天数，切换明暗主题和强调色。

## 构建与运行

使用 JDK 21 和 Android SDK 36，应用支持 Android 8.0（API 26）及以上版本。

1. 克隆仓库，用 Android Studio 打开项目根目录。
2. 将 Gradle JDK 设为 JDK 21，安装 Android SDK Platform 36，等待 Gradle 同步完成。
3. 选择 `app` 和手机或模拟器，点击 Run。

也可以在配置好 `JAVA_HOME` 和 Android SDK 后从命令行构建。

```sh
git clone https://github.com/Freegress/MyLife.git
cd MyLife
./gradlew :app:assembleDebug
```

Windows PowerShell 下将 `./gradlew` 换成 `.\gradlew.bat`。调试安装包生成在 `app/build/outputs/apk/debug/app-debug.apk`。

## 测试

```sh
./gradlew :app:testDebugUnitTest
# 连接测试设备或启动模拟器后运行
./gradlew :app:connectedDebugAndroidTest
```

## 开发说明

项目使用 Kotlin、Jetpack Compose、Material 3、Room 和 DataStore。Gradle Wrapper 和 [版本目录](gradle/libs.versions.toml) 随仓库提供。

| 目录 | 用途 |
| --- | --- |
| [ui](app/src/main/java/com/mylife/efficiency/ui) | 页面、组件、导航和主题 |
| [domain](app/src/main/java/com/mylife/efficiency/domain) | 业务模型、重复规则和提醒计算 |
| [data](app/src/main/java/com/mylife/efficiency/data) | 数据库、仓库实现和用户偏好 |
| [app/schemas](app/schemas) | Room 数据库结构及升级测试所需的历史版本 |

系统通知用于任务、日程和习惯提醒。设备重启后，应用会重新安排提醒。省电策略可能导致提醒延迟。

开发记录包括[技术决策](docs/DECISIONS.md)、[测试说明](docs/TESTING.md)、[实施计划](docs/IMPLEMENTATION_PLAN.md)和[已知问题](docs/KNOWN_ISSUES.md)。部分记录来自早期版本。

## 贡献者

- [Freegress](https://github.com/Freegress)（项目作者）负责功能规划、界面设计和交互反馈。
- [OpenAI Codex](https://openai.com/codex/)（AI 编程助手）协助实现首页时间轴、四象限拖拽和重复任务等功能，编写并运行测试。
