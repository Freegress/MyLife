# 实施计划

本文档把「综合效率 App」拆成 9 个阶段。每个阶段结束时的硬标准统一为：**能编译 + 能测 + 文档同步更新 + 不破坏上一阶段功能**。

## 全局约束

- 本地优先：无网络请求、无账号体系，核心功能 100% 离线可用。
- 数据安全：数据库结构变更必须走 Room Migration；不得静默删列/删表。
- 增量开发：每阶段只做本阶段范围，宁可少做也不提前铺开。
- 不虚报：未实际执行的构建/测试必须标注"未执行"。

## 阶段依赖图

```
阶段 0 环境与计划
   └─> 阶段 1 骨架与设计系统
         └─> 阶段 2 本地数据层
               ├─> 阶段 3 首页任务与分类
               │     ├─> 阶段 4 习惯追踪
               │     └─> 阶段 5 日历与日程
               ├─> 阶段 6 目标与统计（依赖 3/4/5 的数据）
               ├─> 阶段 7 专注提醒与个性化
               └─> 阶段 8 备份与发布准备
```

阶段 3/4/5 之间无强依赖，但建议按 3 → 4 → 5 顺序，因为首页先立住后，习惯与日历才有落点。

---

## 阶段 0：环境检查与实施计划（已完成）

**产出**：本组文档 + 可编译的最小骨架 + 工具链实测证据。
**验收**：`assembleDebug` 与 `testDebugUnitTest` 真实通过；环境限制写进 KNOWN_ISSUES。

## 阶段 1：项目骨架与设计系统（已完成）

**产出**：24 个 Kotlin 主源码文件 + 7 个单元测试；深色优先 M3 主题、五入口类型安全导航、5 个通用组件；bug-001（内容压状态栏）已修复并在真机核对。
**验收证据**：`assembleDebug` 通过（APK 11.76 MB）、`testDebugUnitTest` 7/7 通过、真机五页 + 深/浅色 + 横屏 + 返回栈截图核对，见 [TESTING.md](TESTING.md)。

**任务**
1. 分层目录：`ui/`（theme、components、navigation）、`domain/`、`data/`、`di/`。
2. Material 3 主题三件套：颜色（深色默认 + 浅色 + 强调色种子）、排版、形状；支持"跟随系统"。
3. 底部五入口导航：首页 / 日历 / 任务 / 习惯 / 更多，使用 Navigation Compose + 类型安全路由。
4. 通用组件：`EmptyState`、`SectionHeader`、`AppScaffold`、`PrimaryButton`、`LoadingIndicator`。
5. 手动依赖容器（`AppContainer`）替代 Hilt，避免引入第二个代码生成器。

**验收**
- 五个页面可互相跳转，返回栈正确；旋转屏幕不崩。
- 深色/浅色切换即时生效，无硬编码颜色（grep `Color(0x` 只允许出现在 theme 包）。
- `assembleDebug` + `testDebugUnitTest` 通过；新增至少 2 个 Compose 预览。
- README 更新目录结构与运行方式。

## 阶段 2：本地数据层（已完成）

**产出**：9 张表（Task / Category / Habit / HabitRecord / ScheduleEntry / Goal / GoalTaskLink / GoalHabitLink / FocusSession）+ 7 个 DAO + 7 个仓库接口与 Room 实现 + DataStore 偏好层；schema v1 已导出到 `app/schemas/`（27.3 KB）；主题从内存态改为持久化（bug-003 关闭）。
**验收证据**：`assembleDebug` 通过（APK 12.93 MB）、`testDebugUnitTest` 25/25 通过、`connectedDebugAndroidTest` 在 realme RMX5060 上 15/15 通过；真机验证「切浅色 → 强杀进程 → 冷启动仍是浅色」（截图 s2-theme-*.png），见 [TESTING.md](TESTING.md)。

**任务**
1. 实体：`Task`、`Category`、`Habit`、`HabitRecord`、`ScheduleEntry`、`Goal`，字段覆盖记录类型（完成/次数/时长/数值）。
2. DAO：查询用 Flow 暴露；写操作用 suspend；避免在 DAO 里拼业务逻辑。
3. Repository 接口 + Room 实现；Domain 层不出现 Room 类型。
4. DataStore：主题模式、起始周、默认首页视图、主要入口顺序。
5. Room 数据库 v1 + `exportSchema = true`，schema JSON 入库到 `app/schemas/`。

**验收**
- 内存数据库（`Room.inMemoryDatabaseBuilder`）下的 DAO 仪器测试覆盖增删改查与排序（已做到 12 个用例）。
- Migration 方案：`DatabaseMigrations.all` 是唯一登记处，当前为空；KDoc 写明"只追加、禁 destructive、同步 schemas 与往返测试"的规则，并附 `MIGRATION_1_2` 写法示例（v1 阶段没有可迁移的旧版本，故不造假迁移）。
- 数据层不依赖 Android Context 之外的隐式全局（`AppContainer` 是数据库与仓库的唯一创建点）。

## 阶段 3：首页、任务与分类（代码已完成，待真机验收）

**产出**：首页改成真实聚合页（问候语 + 日期 + 三格概览 + 今日时间轴 + 未排期任务 + 习惯入口 + 其他任务）；任务列表（搜索 / 四档筛选 / 完成切换 / 编辑 / 删除确认）；任务编辑器（标题、备注、优先级、分类、截止、计划起止、预计时长、行内校验）；分类管理（名称、图标、颜色，删除转「未分类」）；全局 Snackbar 宿主（完成可撤销、保存/删除有提示）。
**验收证据（已执行）**：`:app:assembleDebug` BUILD SUCCESSFUL（APK 13.67 MB）、`:app:testDebugUnitTest` **62 个测试 0 失败**（新增 HomeAggregationTest 6、TaskFilteringTest 已覆盖筛选口径）。
**未执行**：`connectedDebugAndroidTest`（21 个用例中阶段 3 的 6 个待跑）、真机逐页截图核对 —— 设备当前未连接，接机后补。

**任务**
1. 首页：日期头 + 简要统计 + 今日任务列表 + 习惯打卡区 + 全局快速添加（FAB）。
2. 任务 CRUD：标题、备注、分类、优先级、截止日、预计时长、重复规则（第一版可只做"无/每天/每周"）。
3. 分类管理：自定义名称、图标（Material Icons）、颜色；删除分类时任务转为"未分类"而非级联删除。
4. 任务完成/取消完成，带乐观更新与撤销 Snackbar。

**验收**
- 新增→编辑→删除→恢复全链路可手动跑通；进程被杀后数据仍在。
- 空状态、加载态、错误态三态齐全。
- 单元测试覆盖任务过滤（今日/逾期/已完成）与分类迁移逻辑。

**本阶段的取舍（诚实记录）**
- **重复规则**：领域模型与数据层已支持 `Repeat`（无/每天/每周，位图周），编辑界面**未暴露**入口——它需要与日历展开一起设计，留到阶段 5；编辑时保留原值不覆盖，不会丢数据。
- **提醒**：`Task.reminderAt` 字段已在库里预留，编辑界面未暴露（精确闹钟属阶段 7）。
- **撤销范围**：完成任务可撤销（反向写回 TODO）；**删除任务不可撤销**——删除后重建会拿到新 `id`，撤销等于"新建一条长得一样的任务"，语义是脏的，因此删除走 `ConfirmDialog` 强确认 + Snackbar 告知，不做假撤销。
- **首页「其他任务」只显示 5 条**（`HOME_OTHER_TASK_LIMIT`），超出时给"查看全部 N 条"跳任务页；聚合函数本身不截断，保证计数准确。

## 阶段 4：习惯追踪（代码已完成）

**产出**：习惯列表（今日打卡区 + 今天不打卡区、快速打卡、数值型弹窗记录/跳过/清除）、习惯编辑器（名称、说明、四种记录方式、目标值/单位、重复规则、分类、图标、颜色、归档、删除、提醒入口说明）、习惯详情（当前连续/最佳连续/最近 7 天/本月完成率 + 月历热力图 + 单日点开补记/跳过/清除）、首页「今日习惯」改成真实打卡行（最多 3 条 + 查看全部）、统计口径全部下沉为纯函数 `HabitStats.kt`。

**验收证据（已执行）**：`:app:compileDebugKotlin` BUILD SUCCESSFUL、`:app:testDebugUnitTest` **77 个测试 0 失败**（新增 `HabitStatsTest` 15 个用例，覆盖达标判定、单日状态、连续、最佳连续、完成率、数值展示）。

**未执行**：`connectedDebugAndroidTest`（阶段 4 未新增仪器测试）、真机逐页点测 —— 用户要求测试与调试统一留到最后一个阶段。

**本阶段的取舍（诚实记录）**
- **提醒**：习惯编辑器里只有一行说明文字（`habit_reminder_note`），没有真实通知——精确闹钟属阶段 7，这里不假装能用。
- **历史曲线**：详情页只做月历热力图 + 三档数字（连续/最佳/近 7 天/本月），折线图留到阶段 6 与统计页一起做，避免现在写两套图表。
- **记录窗口**：列表与统计只读最近 180 天（`HABIT_STATS_WINDOW_DAYS`），连续回溯上限 400 天（`HABIT_STREAK_LOOKBACK_DAYS`）；更早的历史仍在库里，只是不进内存。
- **重复规则变更不重写历史**：改重复规则只影响"从今天起算不算计划日"，已有记录原样保留；历史某天若因此变成非计划日，那天不计入完成率分母，但记录不会被删。
- **首页只显示 3 条**（`HOME_HABIT_LIMIT`），超出给"查看全部 N 条"跳习惯页；首页不渲染连续天数与热力图。

## 阶段 4 原始需求清单

**任务**
1. 习惯类型：完成型、计数型（次数）、时长型（分钟）、数值型（目标值）。
2. 打卡日历：月历热力图 + 单日补录；连续天数（streak）计算，含"今天未打卡不算断"规则。
3. 习惯详情：历史曲线、完成率、最长连续、平均。

**验收**
- 跨月、跨时区、夏令时无关的日期计算用 `java.time.LocalDate`，禁止 `Calendar`。
- streak 与完成率有单元测试，覆盖断档、补录、同日重复打卡。
- 首页打卡后习惯区立即反映。

## 阶段 5：日历与日程（代码已完成，核心流程真机验收通过）

**产出**：日/周/月三套视图（周视图为产品默认，日视图纵向时间轴、周视图日期横向时间纵向、月视图色点提示 + 点日期进日视图）、当前时间线只画在"今天"且有实时刷新、日程块与任务排期块并排显示（重叠按列分栅）、日程创建/编辑/删除（标题、描述、地点、全天、起止时间、重复规则、颜色、关联任务提示、删除确认）、时间区间校验（结束必须晚于开始、全天跨天校验）、任务编辑器「在日历中查看」跳转、设置页「默认日历视图」偏好（写进 DataStore）、任务排期在日历与任务页双向一致（同一份 `plannedStartAt`/`plannedEndAt`）。逻辑全部下沉为纯函数 `CalendarModels.kt`。

**验收证据（已执行）**：`:app:compileDebugKotlin` BUILD SUCCESSFUL、`:app:testDebugUnitTest` **113 个测试 0 失败**（新增 `CalendarModelsTest` 36 个用例，覆盖周起始、月网格补空、重复展开、重叠分列、时间轴范围、跨天裁剪、当前时间线、区间校验、默认起点）、`:app:assembleDebug` EXIT=0（`app-debug.apk` 13.71 MB）。

**未执行**：`connectedDebugAndroidTest`（阶段 5 未新增仪器测试）。

**真机验收（已执行，2026-10-30）**：日历页主干已在 realme RMX5060 / Android 16 上跑过——周视图默认打开且自动定位今天、新建日程后块落在对应时刻、全天日程进周视图全天条、日视图与月视图正确、点块弹详情、进编辑器字段回填、删除确认弹窗可取消。过程中的 6 个真实缺陷全部修完并留存截图（详见 `KNOWN_ISSUES.md` 的 bug-005 ~ bug-010 与 `TESTING.md` 的阶段 5 真机验收表）：`HabitNewRoute` 缺 `@Serializable` 导致启动即崩、空日历进周视图 NPE、周视图表头与时间轴滚动错位、进周视图看不到今天、周视图完全没有全天日程、`EventNewRoute` 未注册导致新建日程必崩。用户中途要求收尾，剩余步骤（默认视图偏好、任务→日历跳转、跨天/重复/重叠、时间校验）转入 `KNOWN_ISSUES.md` 的未验证项。

**本阶段的取舍（诚实记录）**
- **拖拽改期未做**：提示词允许"可先不做，但不得为视觉牺牲可靠性"。当前改时间只有编辑表单一条路径，没有任何手势拖拽；不假装支持。
- **没有"空闲时间识别"**：日历只画已经存在的块，不计算空隙、不推荐时间段。
- **任务不生成 ScheduleEntry**：提示词原写"排期生成 ScheduleEntry"，实现改成 **任务排期仍存在 `tasks.planned_start_at/planned_end_at`，只在视图层折算成 `CalendarBlock`**。理由：两份时间会漂移，而"任务哪天哪个时段"本来就是任务自己的字段；日程表留给独立事件（见 ADR-030）。
- **重复日程只能整条改**：重复实例在视图层展开，点开改的是模板本身，不支持"只改这一次/删除这一次"。
- **周视图横向可滚动**：窄屏一屏放不下 7 列（`calendarWeekColumn = 72.dp`），表头与内容共用滚动状态；月视图不分页，靠左右箭头切月。
- **全天日程只进全天条**：不进时间轴，也不参与重叠分列。
- **滑动切换视图未做**：提示词提到"左右滑动切换"，实现改为顶部 chip + 左右箭头切周期，避免和横向滚动的周视图抢手势。

## 阶段 5 原始需求清单

**任务**
1. 视图：日 / 周 / 月，默认周视图，可在设置中改默认；左右滑动切换。
2. 时间轴：按小时渲染，日程块位置由开始/结束时间决定，重叠块并排。
3. 日程 CRUD：标题、起止时间、全天、关联任务（可选）、分类色。
4. 任务排期：从任务页把任务拖/排到某天某时段，生成 `ScheduleEntry`。

**验收**
- 22:00→02:00 的跨天日程正确显示。
- 周视图切换周次不丢失滚动位置之外的状态；`LocalDate` 与 `ZoneId` 统一注入。
- 排期后任务出现在首页时间轴。

## 阶段 6：目标与统计（代码已完成）

**产出**：目标列表（进行中 / 已结束两个分区、进度条、周期窗口、健康度标记）、目标详情（进度卡 + 口径说明、关联任务与关联习惯的增删、手动口径的"当前值 +/-"、暂停/恢复、标记达成、编辑、删除）；目标编辑（名称、说明、口径三选一、目标值、单位、周期周/月/自定义、自定义区间的起止日期、分类、手动口径的当前值）。统计页（日 / 周 / 月 / 近 30 天四种区间、任务完成数与完成率、专注总时长与按分类明细、计划投入按分类占比、习惯达标率与"稳定习惯"数、目标进度摘要），每个区块都带一行口径说明，无数据时给空状态而不是 0%。进度与统计口径全部下沉为纯函数（`GoalProgress.kt`、`StatsModels.kt`，习惯侧复用阶段 4 的 `HabitStats.kt`），UI 只负责展示。

**验收证据（已执行）**：`:app:compileDebugKotlin` BUILD SUCCESSFUL、`:app:testDebugUnitTest` **136 个测试 / 18 个文件 / 0 失败**（新增 `GoalProgressTest` 10 个、`StatsModelsTest` 10 个）、`:app:assembleDebug` EXIT=0（`app-debug.apk` 13.89 MB）。

**未执行**：`connectedDebugAndroidTest`（阶段 6 未新增仪器测试）、阶段 6 全部 UI 的真机点测 —— 等用户再接入手机。

**本阶段的取舍（诚实记录）**
- **没有趋势折线图**：提示词提到"专注时长趋势"，实现改成按分类的占比条 + 汇总数字。理由：数据量不足时折线很容易变成"看起来像趋势"的装饰；所有占比条都同时给了分类名与数字，不靠颜色单独表意。
- **统计走数据库聚合**：任务完成率用 `TaskDao.completionStats`（分母 = 区间内完成过的 + `due_at` 落在区间内的任务，无截止且未完成的不进分母），专注时长用 `FocusDao.completedSecondsByCategory`（按任务分类分组，只算 `COMPLETED`），不在内存里重算。
- **习惯统计复用阶段 4 的纯函数**：`habitRangeStats` 逐习惯调 `Habit.completionBetween`，跳过日与非计划日不进分母，尚未到期的日子也不进。
- **目标进度不落库**：除手动口径的 `manual_value` 外，进度每次读取现算；周期窗口按当前日期重算，过期目标不会停在旧数字上。
- **关联是显式链接表**：只算用户手动关联的任务/习惯，不做"同分类自动计入"这类隐式规则，避免数字对不上。
- **自定义区间没有起止选择器**：`StatsRange.CUSTOM` 目前固定为"近 30 天（含今天）"，界面上只有区间 chip，没有日期选择控件（KNOWN_ISSUES 已记录）。

## 阶段 6 原始需求清单

**任务**
1. 目标：标题、目标值、单位、周期（周/月/自定义区间）、关联任务或习惯。
2. 进度：由关联项自动计算，也允许手动更新的"数值型"目标。
3. 统计页：周/月完成率、任务分类分布、习惯打卡热力、专注时长趋势；图表用轻量自绘（Canvas）或经评估后引入库。

**验收**
- 统计口径集中在一处（`StatsCalculator`），并有纯函数单元测试；不允许 UI 里各算一套。
- 图表在无数据时有明确空状态，不出现坐标轴错乱。

## 阶段 7：专注计时、提醒与个性化（代码已完成）

**产出**
- **专注计时**：`ui/screens/focus/`（`FocusScreen` + `FocusViewModel` + `FocusTimer` 纯函数）。一轮流程：开始 → 暂停 → 继续 → 结束这一轮 / 放弃这一轮；可关联任务；目标时长取设置里的 `focusMinutes`（默认 25），结束后进入休息倒计时（`breakMinutes` 默认 5，只在前台显示）。
- **计时口径**：`focus_sessions` 增加 `elapsed_seconds`（已结算秒数）与 `segment_started_at`（当前分段起点）；有效时长 = `elapsed_seconds + (now - segment_started_at)`，暂停时把当前结算进 `elapsed_seconds` 并清空分段。进程被回收后 `FocusDao.findActive()` 读出 `RUNNING/PAUSED` 会话继续走；删除了原先"无脑把 RUNNING 标成 ABORTED"的 `abortStaleRunning()`。
- **专注记录进统计**：阶段 6 的 `totalCompletedSeconds` / `completedSecondsByCategory` 改读 `elapsed_seconds`，暂停时间不会被算成专注时间；专注页展示今日已完成轮数与累计时长。
- **提醒**：新增 `domain/model/Reminder.kt`、`reminders` 表（派生台账，唯一索引 `(kind, target_id)`）、`ReminderRepository`、`notification/`（`AlarmScheduler` / `ReminderNotifications` / `ReminderReceiver` / `BootReceiver` / `ReminderSync`）。`domain/reminder/ReminderPlan.kt` 是纯函数：从任务 + 日程 + 习惯 + 偏好算出"该排哪些提醒"，`ReminderSync` 与台账全量比对后 `schedule` / `cancel`。三个数据源都能触发：任务 `reminderAt`、日程 `reminder_at`、习惯 `reminder_minutes_of_day`。
- **提醒入口**：任务编辑器（截止时间之后）、日程编辑器（重复之前）、习惯编辑器（打卡提醒，选每天几点）都接上了 `ReminderChips`；任务未设截止时提醒 chip 不可选并给出解释。
- **个性化**：`ui/theme/AccentPalette.kt`（8 个种子色 + 按亮度算 `onX`）接入 `EfficiencyTheme(themeMode, accentKey)`；`ThemeController` 暴露 `accentKey: StateFlow<String?>`；更多页可切强调色。`HomeModules` 管首页四个模块的显隐与排序；`TabDestination` 新增第六个一级入口「专注」并支持用户排序/隐藏（「更多」永远保留），更多页提供"恢复默认布局"与"被隐藏的入口"补救入口。
- **设置项**：`AppSettings` 新增 `focusMinutes` / `breakMinutes` / `remindersEnabled` / `taskRemindersEnabled` / `eventRemindersEnabled` / `habitRemindersEnabled` / `homeModules`，全部经 `DataStoreSettingsRepository` 持久化（数值读侧 `coerceIn`，损坏值不会让页面崩）。
- **权限**：只申请 `POST_NOTIFICATIONS` 与 `RECEIVE_BOOT_COMPLETED`；通知权限被拒时更多页显示"未授权"并提供跳转系统设置入口，提醒本身不崩。

**验收证据（已执行）**：`:app:compileDebugKotlin` BUILD SUCCESSFUL；`:app:testDebugUnitTest` **160 个测试 / 19 个文件 / 0 失败**（新增 `ReminderPlanTest` 11 个、`FocusSessionTest` 重写为 8 个、`TabDestinationTest` 重写为 11 个）；`:app:assembleDebug` EXIT=0（`app-debug.apk` 13.98 MB）。

**未执行**：`connectedDebugAndroidTest`；阶段 7 全部 UI 与通知行为的真机验证（专注恢复、通知权限拒绝、重启后提醒、强调色可读性、布局显隐/排序/恢复默认）—— 等用户接入手机。数据库 v1→v3 的两级迁移**从未在真机上跑过**。

**本阶段的取舍（诚实记录）**
- **没有前台服务**：提示词写的是"前台服务 + 通知常驻"，实现改成"时间戳 + 数据库恢复"。理由：常驻通知对个人效率 App 是重度干扰，而时间戳方案在进程被杀后同样准确；代价是锁屏期间看不到倒计时，休息倒计时只在前台走（KNOWN_ISSUES 已记）。
- **没有申请精确闹钟权限**：用 `setAndAllowWhileIdle`，允许系统在 Doze 下延后几分钟；不申请 `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM`，也不声称"一定准时"。
- **提醒台账是派生的**：`reminders` 表不存业务语义，只对齐系统闹钟；业务对象删除后由下一次同步清掉，因此不需要跨表外键。
- **一次只跑一轮专注**：不做循环番茄（4 轮长休息），也不做后台常驻计时。
- **习惯提醒只支持"每天几点"**：非计划日不提醒由 `ReminderPlan` 按 `repeat.occursOn` 过滤，但不支持"按已完成次数提醒"这类条件提醒。
- **拖拽排序没做**：首页模块与底部入口都是"上移/下移"按钮，不做长按拖拽。

## 阶段 7 原始需求清单

**任务**
1. 番茄/自由计时：前台服务 + 通知常驻，屏幕关闭继续计时；暂停/继续/放弃。
2. 提醒：任务的截止提醒、习惯打卡提醒、日程开始提醒；使用 `AlarmManager` 精确闹钟 + `POST_NOTIFICATIONS` 运行时权限。
3. 个性化：主题模式（深/浅/跟随）、强调色、首页模块显隐与排序、导航主要入口可调。
4. 专注记录写入数据库，接入阶段 6 的统计。

**验收**
- 权限被拒绝时功能降级而不崩溃（提示 + 手动开启入口）。
- 计时在进程被杀后能通过持久化状态恢复。
- 重启设备后提醒仍然有效（`BOOT_COMPLETED` 重新注册）。

## 阶段 8：数据备份与发布准备

**任务**
1. 导出：JSON（结构化）+ 可选 CSV；通过 `ACTION_CREATE_DOCUMENT` 让用户选路径。
2. 导入：校验版本号与 schema，冲突策略（覆盖/合并）由用户选择。
3. 稳定性：Lint 清零阻断项、R8 规则补齐、隐私说明、崩溃日志本地留存。
4. 发布：版本号、签名占位配置、`assembleRelease` 可出包、README 收尾。

**验收**
- 导出→清空→导入后数据完全一致（可写成 instrumented 测试或在 JVM 层验证序列化）。
- `assembleRelease` 成功且 APK 可安装（本机无设备时标注为"未在真机验证"）。

---

## 建议节奏

| 阶段 | 建议投入 | 风险点 |
|---|---|---|
| 1 | 1 次会话 | 导航类型安全 API 与 Compose 版本匹配 |
| 2 | 1–2 次会话 | Room + KSP 生成失败排查 |
| 3 | 1–2 次会话 | 状态管理散乱 |
| 4 | 1–2 次会话 | 日期/streak 边界 |
| 5 | 2 次会话 | 时间轴布局与跨天 |
| 6 | 1–2 次会话 | 统计口径重复实现 |
| 7 | 2 次会话 | 前台服务与精确闹钟权限 |
| 8 | 1 次会话 | 导入兼容性 |
