# 测试说明

当前版本在本地通过了 228 项 JVM 测试和 46 项 Android 模拟器测试。以下是各开发阶段的历史记录。最新构建方法见 [README](../README.md)。

## 早期测试环境

| 能力 | 状态 | 说明 |
|---|---|---|
| Gradle 编译（`assembleDebug`） | 可用 | 已验证 |
| JVM 单元测试（`testDebugUnitTest`） | 可用 | 已验证 |
| 真机运行/截图验收 | **可用** | realme RMX5060 / Android 16（API 36）/ 1264×2780 @560dpi |
| Android 仪器测试（`connectedAndroidTest`） | 可用（未写用例） | 设备已连接，可跑 |
| 模拟器 | 不可用 | 无系统镜像，不再需要 |
| Robolectric（JVM 上跑 Android 组件） | 可用但未引入 | 阶段 2 视需要引入 |

**自 2026-10-29 起 UI 验收以真机截图为准**，不再只靠代码审查。标准动作：

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb install -r app\build\outputs\apk\debug\app-debug.apk
& $adb shell am start -n com.mylife.efficiency/.MainActivity
& $adb exec-out screencap -p > build-artifacts\shot.png
& $adb logcat -d -b crash
```

截图存 `build-artifacts/`（不入库），必须**实际查看图片**后才能声称界面正常。

## 每阶段必跑的检查

```powershell
# 使用 JDK 21，在项目根目录运行
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug          # 阶段 8 起作为阻断项
```

## 按层的测试策略

- **领域逻辑**（streak、完成率、统计口径）：纯 Kotlin 函数 + JUnit，覆盖率优先给这里。
- **数据层**：Room `inMemoryDatabaseBuilder` + `runTest`，覆盖 CRUD、排序、迁移。
- **ViewModel**：`kotlinx-coroutines-test` 的 `StandardTestDispatcher`，断言 UiState 迁移。
- **Compose UI**：`createComposeRule` 的仪器测试（本机不可跑，先写后验），或 Robolectric 下的 compose 测试。
- **手动验收**：每阶段末尾列出 5 条以内的可点检步骤。

## 阶段 0 的验证记录

2026-10-29 实跑，均为本机真实输出：

| 命令 | 结果 |
|---|---|
| `:app:assembleDebug` | BUILD SUCCESSFUL，`app-debug.apk` 11.43 MB |
| `:app:testDebugUnitTest` | BUILD SUCCESSFUL，1 个测试 0 失败 |
| `gradlew.bat wrapper` 生成 | BUILD SUCCESSFUL |

**未执行**（不具备条件）：`lintDebug`、`connectedAndroidTest`、真机安装运行。不得在汇报中声称这些已通过。

首次构建耗时约 16 分钟（下载依赖），增量构建约 20–40 秒。若日志出现 `这样的主机`/`UnknownHost`，属于 DNS 抖动，重试即可。

## 阶段 1 的验证记录

2026-10-29 实跑，命令输出与截图均为本机真实产物。

| 项目 | 结果 |
|---|---|
| `assembleDebug` | BUILD SUCCESSFUL，`app-debug.apk` **11.76 MB** |
| `testDebugUnitTest` | BUILD SUCCESSFUL，**7 个测试 0 失败**（ThemeControllerTest 3、TabDestinationTest 3、ToolchainSanityTest 1） |
| 硬编码颜色扫描 | grep `Color(0x\|Color.(White\|Black…)` 在 `ui/theme` 包外 **0 处**，包内 70 处 |
| 真机冷启动 | `TotalTime: 579` ms，`topResumedActivity` 正确，`logcat -s AndroidRuntime:E` 无输出 |
| 五页互跳 | 逐页点击底栏并截图，选中态/标题/内容全部正确 |
| 深色 ↔ 浅色 | "更多"页点"浅色"立即生效，状态栏图标同步转为深色；再切回深色正常 |
| 返回栈 | 更多页按返回键直接回到首页（未回退中间点过的每个 tab） |
| 横屏 | 旋转到 2780×1264 不崩溃，内容区正确让出状态栏与底栏，主题保持 |
| 主题跨旋转 | 浅色下旋转后仍是浅色（状态在 AppContainer，不在 Activity） |

**截图清单**（`build-artifacts/`，不入库）：`s1-home-dark`、`s1-calendar-dark`、`s1-tasks-dark`、`s1-habits-dark`、`s1-more-dark`、`s1-more-light`、`s1-home-light`、`s1-back-to-home`、`s1-landscape`。

**本阶段未执行**：`lintDebug`（阶段 8 起作为阻断项）、`connectedAndroidTest`（尚无用例）、多机型兼容性（只有一台设备）。

## 阶段 2 的验证记录

2026-10-29 实跑，命令输出、测试报告与截图均为本机真实产物。

| 项目 | 结果 |
|---|---|
| `assembleDebug` | BUILD SUCCESSFUL，`app-debug.apk` **12.93 MB** |
| `testDebugUnitTest` | BUILD SUCCESSFUL，**25 个测试 0 失败**（RepeatTest 5、ThemeControllerTest 4、ConvertersTest 3、MappersTest 3、FocusSessionTest 3、ScheduleEntryTest 3、TabDestinationTest 3、ToolchainSanityTest 1） |
| `connectedDebugAndroidTest` | BUILD SUCCESSFUL，真机 RMX5060 上 **15 个测试 0 失败**（AppDatabaseInstrumentedTest 12 + DataStoreSettingsRepositoryInstrumentedTest 3） |
| schema 导出 | `app/schemas/com.mylife.efficiency.data.local.AppDatabase/1.json` 生成，27.3 KB |
| 主题持久化（bug-003） | 真机：切"浅色" → `am force-stop` → 冷启动（TotalTime 518 ms）→ **仍是浅色**；启动默认仍为深色 |
| 冷启动 | 首次 623 ms、强杀后 518 ms，`topResumedActivity` 正确 |

**仪器测试覆盖点**（`AppDatabaseInstrumentedTest`，内存数据库）：版本号=1 且迁移数组为空、任务 CRUD、任务排序（更早截止 → 今天-紧急 → 今天-低 → 无截止日-高 → 已完成）、删分类后任务保留且 `categoryId` 置空、完成时写 `completedAt`、同一天重复打卡 id 稳定且只有一行、删习惯级联删记录、归档习惯不再出现在 active 列表但历史保留、`HabitStatus.SKIPPED` 能持久化、Flow 能观察到写入、22:00→02:00 跨天日程两天都查得到、删任务后日程保留且 `taskId` 置空。`DataStoreSettingsRepositoryInstrumentedTest` 覆盖默认值、写回、`accentKey` 可清空（临时目录 `PreferenceDataStoreFactory`，不污染真实偏好）。

**截图清单**（`build-artifacts/`，不入库）：`s2-theme-s2a`（默认深色首页）、`s2-theme-s2b`（更多页，深色）、`s2-theme-s2c`（切浅色后立即生效）、`s2-theme-s2d`（强杀重启后仍是浅色）。

**本阶段未执行**：`lintDebug`（阶段 8 起作为阻断项）、真实迁移往返测试（v1 阶段没有旧版本可迁，`DatabaseMigrations.all` 为空，等首次加列时补）、多机型兼容性（只有一台设备）、大数据量性能测试。


## 阶段 3 的验证记录

2026-10-29 实跑，命令输出与测试报告为本机真实产物；**真机 UI 验收尚未执行（设备未连接）**。

| 项目 | 结果 |
|---|---|
| `assembleDebug` | BUILD SUCCESSFUL，`app-debug.apk` **13.67 MB** |
| `testDebugUnitTest` | BUILD SUCCESSFUL，**62 个测试 0 失败**（13 个测试类） |
| 新增单测 | `HomeAggregationTest` 6 个（排除今日已显示、排除已完成、按截止时间+优先级排序、无截止时间按优先级、不截断、空输入） |
| `connectedDebugAndroidTest` | **未执行**（`adb devices` 为空，设备未连接） |
| 真机逐页截图 | **未执行**，待接机 |

### 单测分布（62 个）

RepeatTest 5、ThemeControllerTest 4、ConvertersTest 3、MappersTest 3、FocusSessionTest 3、ScheduleEntryTest 3、TabDestinationTest 3、ToolchainSanityTest 1、CategoryCatalogTest 4、DateTimeFormatTest 5、GreetingTest 4、TaskFilteringTest 12、**HomeAggregationTest 6**（新增）。

### 阶段 3 待补的真机验收步骤（接机后按此走）

1. 首页冷启动：问候语/日期正确，概览三格为 0，出现"今天还是一张白纸"空状态。
2. 点 FAB「添加任务」→ 只填标题保存 → 返回首页，任务出现在"今日安排"下的未排期区，概览"未完成"变 1。
3. 再建一条带截止时间（选日期+时间）的任务 → 首页时间轴区出现，左侧时间列显示时刻。
4. 任务页搜索该标题 → 筛选"今日"可见，"已完成"为空 → 清除筛选恢复。
5. 点任务前的圆圈完成 → Snackbar「已完成「xxx」」带"撤销"；点撤销回未完成。
6. 长按/菜单删除 → 确认框 → 删除后 Snackbar「已删除「xxx」」，列表消失。
7. 分类页新建分类（改名/换图标/换颜色）→ 回到编辑器可选中该分类。
8. 删除一个已有任务的分类 → 确认框提示"N 个任务变成未分类" → 删除后任务仍在，标签显示"未分类"。
9. 强杀进程（`adb shell am force-stop com.mylife.efficiency`）后冷启动，以上数据仍在。
10. 跨零点：把系统时间调到次日后再回到 App，首页"今天"应刷新（靠 `LifecycleResumeEffect`）。

## 阶段 4 的验证记录

2026-10-29 实跑。按用户要求（"测试和调试留到最后一个阶段"），本阶段只跑编译与单测，**真机逐页点测与仪器测试未执行**。

| 项目 | 结果 |
|---|---|
| `compileDebugKotlin` | BUILD SUCCESSFUL（首轮 2 处编译错误已修：`HabitDetailScreen.kt` 缺 `androidx.compose.foundation.layout.width`、`HabitEditorViewModel.kt` 把 `Repeat.none` 写成了 `Repeat.none()`） |
| `testDebugUnitTest` | BUILD SUCCESSFUL，**77 个测试 0 失败**（14 个测试类） |
| 新增单测 | `HabitStatsTest` 15 个（达标判定 3、单日状态 4、当前连续 4、最佳连续 1、完成率 2、数值展示 1） |
| `connectedDebugAndroidTest` | **未执行**（本阶段未新增仪器测试，且按用户要求测试留到最后） |
| 真机逐页点测 | **未执行**（同上） |

### 单测分布（77 个）

RepeatTest 5、ThemeControllerTest 4、ConvertersTest 3、MappersTest 3、FocusSessionTest 3、ScheduleEntryTest 3、TabDestinationTest 3、ToolchainSanityTest 1、CategoryCatalogTest 4、DateTimeFormatTest 5、GreetingTest 4、TaskFilteringTest 12、HomeAggregationTest 6、**HabitStatsTest 15**（新增）。

### 阶段 4 待补的真机验收步骤（最后阶段按此走）

1. 习惯页冷启动：空状态「还没有习惯」+「新建习惯」按钮；点进编辑器，四个记录方式 chip 可切换。
2. 新建"完成一次 / 每天"的习惯 → 保存后回到习惯页，出现在「今天的习惯 / 完成 0 / 1」下。
3. 点右侧圆圈打卡 → 出现「已打卡「xxx」」+「撤销」，行的状态文字变「已完成」，概览/首页「今日习惯」同步变 1/1。
4. 再点一次（撤销）→ 状态回到「未记录」，计数回落。
5. 新建"次数 / 目标 8 次 / 单位 杯"的习惯 → 点圆圈弹数值输入框 → 填 3 → 状态显示「3 / 8 杯 · 未达标」；再填 8 → 「已完成」。
6. 新建"每周（只选周一）"的习惯 → 今天不是周一，习惯页归到「今天不打卡」，不进今日计数；详情页今天的格子显示「非计划日」。
7. 详情页：月历热力图能看到本月格子，已打卡日有 ✓，今天有描边；点历史上的某一天 → 补记/跳过/清除都能改，且统计（当前连续/本月完成率）立刻变。
8. 详情页「归档」→ 习惯从列表消失、历史保留；再进（通过已归档？当前无入口，属已知限制）确认归档生效。
9. 详情页「删除」→ 确认框文案提到"打卡记录一起删除"，删除后列表消失。
10. 强杀进程（`adb shell am force-stop com.mylife.efficiency`）后冷启动，习惯、记录、连续天数仍在。
11. 首页「今日习惯」区块：只显示前 3 条 + 「查看全部 N 条」；点行进入详情，点圆圈直接打卡。
## 阶段 5 的验证记录

| 项目 | 结果 |
|---|---|
| `compileDebugKotlin` | BUILD SUCCESSFUL（首轮 4 处编译错误已修：`Routes.kt` 的 `HabitNewRoute` 被误写成带引号的字面量、`EventEditorScreen.kt` 引用了不存在的 `habit_repeat_none`、`TaskEditorViewModel.plannedStartInstant` 里用了局部 `zone` 而非 `clock.zone`） |
| `testDebugUnitTest` | BUILD SUCCESSFUL，**113 个测试 0 失败**（15 个测试类） |
| 新增单测 | `CalendarModelsTest` 36 个（视图枚举 2、块构造 3、重复展开 5、重叠分列 6、时间轴范围 5、当前时间线 2、周/月网格 4、区间校验 5、默认起点与文案 3、日程转块 1） |
| `assembleDebug` | EXIT=0，`app-debug.apk` 13.71 MB |
| `connectedDebugAndroidTest` | **未执行**（本阶段未新增仪器测试，按用户要求测试留到最后） |
| 真机逐页点测 | **未执行**（同上） |

### 单测分布（113 个）

RepeatTest 5、ThemeControllerTest 4、ConvertersTest 3、MappersTest 3、FocusSessionTest 3、ScheduleEntryTest 3、TabDestinationTest 3、ToolchainSanityTest 1、CategoryCatalogTest 4、DateTimeFormatTest 5、GreetingTest 4、TaskFilteringTest 12、HomeAggregationTest 6、HabitStatsTest 15、**CalendarModelsTest 36**（新增）。

### 阶段 5 待补的真机验收步骤（最后阶段按此走）

1. 冷启动进日历：默认是**周视图**，顶部三个 chip（日/周/月）中「周」选中；标题显示本周日期区间。
2. 设置 → 「日历 / 打开日历时默认显示的视图」→ 选「月」→ 杀掉进程重进日历，确认默认变成月视图（偏好已落 DataStore）。
3. 周视图：今天那一列有当前时间线（红点 + 细线）；左右箭头切上一周/下一周，标题跟着变；「今天」按钮回到本周。
4. 顶栏右下 FAB 新建日程 → 默认时间落在"下一个整点"（今天）或 09:00（其他日子）；保存后回到日历，块出现在对应时刻。
5. 建一条 22:00→次日 02:00 的日程：当天列画到 24:00，次日列从 00:00 画到 02:00（跨天裁剪）。
6. 同一时段再建一条日程：两块并排各占一半宽度，文字不重叠；三块同时重叠时分成三列。
7. 建一条全天日程：只出现在顶部「全天」条里，不占时间轴；月视图那一天有对应颜色点。
8. 建一条「每天」重复的日程：切到明天、后天都存在同样时刻的块；切到**开始日之前**的日期则没有。
9. 编辑那条日程的标题/时间 → 保存后原来位置的块移动，旧位置不残留；删除 → 确认框 → 块消失并提示「日程已删除」。
10. 时间校验：把结束时间改到早于开始 → 保存时红字「结束时间必须晚于开始时间」，不落库；标题清空 → 「标题不能为空」。
11. 月视图：有日程的日子显示色点（最多 3 个，多出的显示 "+N"）；点某一天 → 进入日视图并停在那一天。
12. 任务编辑器排了计划开始时间 → 面板出现「在日历中查看」→ 点它跳到日历、自动切到**日视图**并锚定那天的日程；在日历里点这个任务块 → 回到任务编辑页。
13. 在任务页改计划时间 → 回日历看到块位置跟着变（两边同一份数据）；任务完成后块仍在原位置（当前不改变视觉效果）。
14. 点日程块 → 弹出详情（时间/地点/重复）→「编辑」进编辑器；点任务块 → 直接进任务编辑页。
15. 强杀进程后冷启动：日程、重复规则、默认视图偏好都还在。

### 阶段 5 真机验收（已执行，2026-10-30，realme RMX5060 / Android 16 / 1264×2780 @560dpi）

真机验收只做了日历页主干，**没有走完全部 15 步**（用户中途要求"真机验停下，继续下一阶段"）。实际跑过并留下截图的（`build-artifacts/s5/`）：

| 步骤 | 结果 | 证据 |
| --- | --- | --- |
| 冷启动进日历默认周视图 | 通过 | `04-calendar-week.png` |
| 周视图自动滚到今天、今天高亮 | 通过（bug-008 修复后） | `05-calendar-week-today.png` |
| 新建日程 + 保存后块出现在对应时刻 | 通过（bug-010 修复后） | `09-calendar-after-save.png` |
| 全天日程在周视图全天条显示 | 通过（bug-009 修复后） | `13-week-allday.png` |
| 日视图（标题、全天条、块带起止时刻） | 通过 | `14-calendar-day.png` |
| 月视图色点（当天两个）+ 点日期进日视图 | 通过 | `15-calendar-month.png` |
| 点日程块弹详情（时间/重复/关闭/编辑） | 通过 | `17-event-detail.png` |
| 进编辑页字段回填 | 通过 | `18-event-edit.png` |
| 删除确认弹窗（文案「删除后无法恢复。」、可取消） | 通过 | `19/20` |

**验收过程中发现并修复的缺陷**：bug-005（`HabitNewRoute` 缺 `@Serializable`，启动即崩）、bug-006（空日历进周视图 NPE）、bug-007（周视图表头与时间轴滚动错位）、bug-008（看不到今天）、bug-009（周视图无全天日程）、bug-010（未注册 `EventNewRoute`，新建日程崩）。详见 `KNOWN_ISSUES.md`。

**仍未验证**（转入 `KNOWN_ISSUES.md` 的阶段 5 未验证项）：默认日历视图偏好的持久化与生效、任务编辑器「在日历中查看」跳转、"今天"按钮、跨天日程、重复规则展开、重叠分列、时间校验报错、强杀后冷启动的数据留存。
## 阶段 6 的验证记录

| 检查 | 命令 | 真实结果 |
| --- | --- | --- |
| 编译 | `.\gradlew.bat :app:compileDebugKotlin` | BUILD SUCCESSFUL（修了 8 处编译错误：`monthDayOf` 未限定、`Goal` 字段名是 `name` 不是 `title`、`internal` 类型泄漏到 public 签名、`GoalRepository` 没有 `setStatus`、`Icons.Filled.BarChart/Flag` 不在 core 图标集、习惯记录 Map 结构不匹配） |
| JVM 单测 | `.\gradlew.bat :app:testDebugUnitTest` | **136 个测试 / 18 个文件 / 0 失败** |
| 打包 | `.\gradlew.bat :app:assembleDebug` | BUILD SUCCESSFUL，`app-debug.apk` 13.89 MB |
| 仪器测试 | `.\gradlew.bat :app:connectedDebugAndroidTest` | **未执行**（阶段 6 没有新增仪器测试） |
| 真机点测 | — | **未执行**，等用户再接入手机 |

### 阶段 6 新增的单测

| 文件 | 用例数 | 覆盖的口径 |
| --- | --- | --- |
| `ui/screens/goals/GoalProgressTest.kt` | 10 | 每周窗口跟随起始星期（周一/周日两种）、每月自然月、自定义区间起止与"没有结束日算到今天"、窗口不早于目标开始日期、健康度六态（含 7 天内到期与逾期边界）、`ratio` 落在 0..1 且目标值非法不产生无穷大、`isReached`、数值展示（整数去尾、保留一位）、没填单位时的默认说法、窗口换算半开区间 |
| `ui/screens/stats/StatsModelsTest.kt` | 10 | 日/周/月/自定义区间、`dayCount` 与 `contains`、半开区间、计划投入按分类聚合（排除区间外 / 无预计时长 / 无排期，`null` 分类单独一档并降序）、习惯达标率分母只算计划日且不含未来、计数型未达目标仍进分母、跳过与非计划日不进分母、分钟/秒的展示口径、百分比在分母为 0 时返回 null |

### 阶段 6 待补的真机验收步骤

1. 更多页 → 工具区可见「目标」「统计」两个入口。
2. 新建一个「按关联任务」的周目标，关联 2 个任务，把其中一个标记完成 → 目标进度变成 1/N。
3. 新建「按手动填写」的目标，用详情页的「+1 / -1」改当前值 → 进度与数字同步。
4. 目标详情里暂停 → 列表分区与健康度变成"已暂停"；恢复后回到进行中。
5. 标记达成 → 目标进入"已结束"分区。
6. 统计页切 日/周/月/近 30 天 → 每个区块的数字与明细跟着变，标题行日期范围同步。
7. 造一条已完成任务 + 一条有预计时长的排期任务 → 统计页任务完成率、计划投入占比两个区块都有数字。
8. 打卡一个习惯后回统计页 → 习惯达标率与"稳定习惯"数变化。
9. 清空数据（或新装）→ 统计页显示空状态，不出现 0% 或空坐标轴。
10. 每个区块底部的口径说明文字可读、不截断。

## 阶段 7 的验证记录

> 说明：`build-artifacts/` 里的真机截图已在 2026-10-30 的交接清理中删除（14.5 MB），下面表格中的文件名只作为历史记录保留；需要时按 `HANDOFF.md` 第 1.3 节的 adb 命令重拍即可。

| 检查 | 命令 | 真实结果 |
| --- | --- | --- |
| 编译 | `.\gradlew.bat :app:compileDebugKotlin` | BUILD SUCCESSFUL（修了 4 处：`FocusViewModel.resume()` 把 `Instant` 写成 `segmentStartedAt = at.toEpochMilli()`、`HabitEditorScreen` 缺 `Alignment`/`TextButton` import、`ThemeControllerTest.FakeSettingsRepository` 未实现新增的设置方法） |
| JVM 单测 | `.\gradlew.bat :app:testDebugUnitTest` | **160 个测试 / 19 个文件 / 0 失败 0 错误** |
| 打包 | `.\gradlew.bat :app:assembleDebug` | BUILD SUCCESSFUL，`app-debug.apk` 13.98 MB |
| 仪器测试 | `.\gradlew.bat :app:connectedDebugAndroidTest` | **未执行**（阶段 7 没有新增仪器测试；21 个既有用例仍未跑过） |
| 真机点测 | — | **未执行**，等用户接入手机 |

### 阶段 7 新增 / 重写的单测

| 文件 | 用例数 | 覆盖的口径 |
| --- | --- | --- |
| `domain/reminder/ReminderPlanTest.kt`（新） | 11 | 总开关关闭不排任何提醒、关掉任务提醒后只剩日程、已完成任务不排、过期的一次性提醒丢弃、未来的一次性提醒保留原时刻、每天重复从昨天基准顺延、每周只选周一则下一次落在下周一 09:00、习惯今天时刻未到排今天/已过排明天、归档习惯不排、结果按 `triggerAt` 升序 |
| `domain/model/FocusSessionTest.kt`（重写） | 8 | 已结束会话直接取 `elapsedSeconds`、进行中按 `segmentStartedAt` 累加、暂停不增长、继续时已结算秒数 + 新段、放弃不倒流为 0、剩余时间递减、剩余时间不为负且到达目标、没有目标时长时剩余为 null |
| `ui/navigation/TabDestinationTest.kt`（重写） | 11 | 六个一级入口、默认顺序（首页/日历/任务/习惯/专注/更多）、每个入口的 route/label/key 都不同、空列表=全部可见、存储顺序优先且「更多」补在末尾、未知键与重复键被忽略、「更多」不可隐藏、隐藏写入显式列表而非空列表、被隐藏的入口能被报告出来（供更多页补救）、上移交换相邻项、越界移动保持稳定 |

### 阶段 7 待补的真机验收步骤

1. 底部栏出现第六个入口「专注」；点进去能看到计时卡片与「开始专注」。
2. 选一个关联任务 → 点开始 → 倒计时开始走；切到别的 tab 再回来，时间**没有跳变也没有归零**。
3. 点暂停 → 数字停住；等 30 秒再点继续 → 计时从暂停处继续（暂停的 30 秒不计入）。
4. 结束这一轮 → 弹出提示，今日汇总的轮数与累计时长增加；进统计页「专注」区块能看到对应时长。
5. 开始专注后**强制停止 App**（`adb shell am force-stop com.mylife.efficiency`）再打开 → 会话仍在，时长按真实经过时间结算。
6. 更多页把「专注时长」改成 5 分钟 → 再开始一轮，剩余时间显示 5:00 以内。
7. 首次进更多页 → 通知权限行显示"未授权"；点它弹系统授权框；拒绝后回到页面仍显示"未授权"，且不崩溃。
8. 建一个 5 分钟后的任务提醒 → 锁屏等待（或把系统时间调快）→ 通知栏出现「有一个任务到点了」。
9. 重启手机 → 不打开 App 等待同一提醒时刻 → 验证 `BOOT_COMPLETED` 是否重排成功（这是**最可能失败**的一步）。
10. 更多页逐个切换 8 个强调色 → 按钮、进度条、选中态跟着变，文字在深色与浅色下都清晰可读。
11. 更多页关掉「今日安排」模块 → 首页该区块消失；再关「其他任务」→ 首页只剩问候语与概览；上移/下移各一次确认顺序变化。
12. 更多页隐藏「日历」入口 → 底部栏少一项；「被隐藏的入口」区域出现「日历」补救按钮；点「恢复默认布局」→ 模块与入口全部回到默认。
13. 杀掉 App 重开 → 强调色、专注/休息时长、提醒开关、模块显隐与顺序**全部保留**。
14. 数据库迁移：从阶段 6 的安装包升级安装（不清数据）→ 打开不崩，旧的专注记录仍在统计里。
