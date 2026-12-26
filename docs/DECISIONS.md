# 技术决策记录（ADR）

格式：**背景 → 决策 → 理由 → 代价/风险**。只记录会被后来者质疑的选择。

---

## ADR-001 用 JDK 21 而不是本机默认的 JDK 25

- **背景**：本机仅有 `C:\Program Files\Java\jdk-25.0.4.1`。Gradle 官方兼容矩阵明确「Java 25 需要 Gradle 9.1.0 及以上运行」，而 AGP 8.13.x 要求 Gradle 8.14.x 一带，二者无法兼容。
- **决策**：使用 Temurin JDK 21.0.12.1，并通过 `JAVA_HOME` 指定构建用的 JDK。
- **理由**：AGP 8.13 + Gradle 8.14 + JDK 21 是当前最成熟的三件套；避免为了适配 JDK 25 而把 AGP 推到 9.x（DSL 有破坏性变更，风险高于收益）。
- **代价**：多一个 JDK 需要维护；`gradlew` 依赖 `JAVA_HOME` 指向 21。

## ADR-002 AGP 8.13.2 + Gradle 8.14.3，暂不升 AGP 9.x

- **背景**：Google Maven 上 AGP 稳定版已到 9.5.0。
- **决策**：锁 AGP 8.13.2。
- **理由**：AGP 9 是大版本，DSL 与默认行为有破坏性调整；本机 SDK 只有 platform 37 与 build-tools 36，AGP 8.13 对 compileSdk 36 支持成熟。
- **代价**：未来升级需要一次专门迁移；不享受 AGP 9 的内置 Kotlin 支持。

## ADR-003 compileSdk 36 / minSdk 26，并安装 platform android-36

- **背景**：本机 SDK 只有 `platforms/android-37.0`。
- **决策**：通过 sdkmanager 安装 `platforms;android-36`，compileSdk 固定 36。
- **理由**：compileSdk 37 需要 AGP 9.x；minSdk 26（Android 8.0）覆盖 99% 设备且免去 `java.time` 兼容层（desugaring 仍开启更保险）。
- **代价**：多下载一个 platform；放弃对 Android 7.x 的支持。

## ADR-004 版本集中管理用 Version Catalog

- **决策**：`gradle/libs.versions.toml`，所有依赖走 `alias`。
- **理由**：阶段多、模块会增加，集中一处便于升级和审计；比 `ext` 变量有 IDE 补全。
- **代价**：新增依赖需两处改动。

## ADR-005 依赖注入用轻量手写容器，不引入 Hilt

- **决策**：`AppContainer` + `ViewModelProvider.Factory`。
- **理由**：Hilt 引入 kapt/KSP 第二套生成器，与 Room 的 KSP 叠加会拉长构建时间，也会让排错变复杂；本项目模块数可控。
- **代价**：需要手写 Factory；跨模块共享实例要显式声明。

## ADR-006 图表优先自绘，暂不引第三方图表库

- **决策**：阶段 6 先用 Compose Canvas 自绘折线/柱状/热力图。
- **理由**：需求简单（完成率、分布、趋势），第三方库常带动画与体积开销，且版本兼容是长期负担。
- **代价**：坐标轴、缩放等交互要自己写；复杂需求出现时再引入。

## ADR-007 主题色用 Material 3 动态配色 + 品牌种子色

- **决策**：深色为默认；提供浅色、跟随系统；强调色基于种子色生成。
- **理由**：符合产品基线「深色、简洁、低干扰」；M3 的 `ColorScheme` 生成能保证对比度。
- **代价**：`dynamicColor` 需要 Android 12+ 判断，低版本回落到种子色。

## ADR-008 时间与日期统一 `java.time`，禁用 `Calendar`/`Date`

- **决策**：领域层用 `LocalDate`/`LocalDateTime`/`Instant`；存储用 epoch millis 或 ISO 字符串（在阶段 2 定稿）。
- **理由**：习惯连续天数、跨天日程、周视图等逻辑用 `Calendar` 极易出错且不可测。
- **代价**：minSdk 26 直接可用；若日后降到 24 需 core library desugaring。

## ADR-010 关闭 Gradle 配置缓存

- **背景**：开启 `org.gradle.configuration-cache=true` 后，`:app:kspDebugKotlin` 任务序列化失败，报 `Configuration cache state could not be cached ... KspAATask ... error writing value of type 'java.util.ArrayList'`。
- **决策**：`org.gradle.configuration-cache=false`。
- **理由**：这是 KSP 2.2.x + Gradle 8.14 的已知不兼容点，不是本项目代码问题；配置缓存带来的收益远小于排查成本。
- **代价**：每次构建多花几秒做配置阶段；后续 KSP 升级后可重新评估。

## ADR-011 首次构建必须带网络重试

- **背景**：首次 `assembleDebug` 因 `dl.google.com` DNS 瞬时解析失败而中断（已下载大半仍需重来）。
- **决策**：构建命令统一"失败且日志含 `这样的主机|UnknownHost|Could not resolve` 时自动重试，最多 3 次"。
- **理由**：依赖下载总量数百 MB，一次 DNS 抖动就毁掉十几分钟；重试比重下更省。
- **代价**：需要在脚本里判断错误类型，避免把真实编译错误也重试掉。

## ADR-012 导航用类型安全路由（`@Serializable` 对象），不用字符串

**决定**：每个一级页面声明为 `@Serializable data object HomeRoute`，`composable<HomeRoute> { }`；底部栏用 `hasRoute(tab.route::class)` 判断选中。
**理由**：字符串路由写错（`"home" vs "homes"`）只会在运行时报"找不到目的地"，白屏且难查；类型安全路由写错直接编译失败。代价是引入 `kotlin.plugin.serialization`（Kotlin 官方插件，无额外运行时代码生成负担）。
**副作用**：`navigate(route: Any)` 需要 navigation 2.8+，本项目 2.9.5；`popUpTo` 仍用 `graph.findStartDestination().id`。

## ADR-013 图标只引 `material-icons-core`，按需再升 extended

**决定**：只依赖 BOM 管理的 `material-icons-core:1.7.8`（约 40 个经典图标），暂不引 `material-icons-extended`。
**理由**：extended 会给 debug APK 增加数 MB、给编译加负担，而阶段 1 只需要 5 个底栏图标。**实测踩坑**：`Icons.Filled.MoreHoriz` 不在 core 里（编译报 Unresolved reference），改用 `MoreVert`。
**何时改**：某个阶段需要 core 里没有的图标（如 `Timer`、`BarChart`）时，再加入 extended —— 它同样被 BOM 管到 1.7.8，不产生版本冲突。

## ADR-014 主题设置在阶段 1 先做"内存版"，阶段 2 再接 DataStore

**决定**：`ThemeController` 用 `MutableStateFlow` 持有 `ThemeMode`，存在 `AppContainer`（Application 级），**不持久化**；同时"更多"页已能切换深/浅/跟随系统并即时生效。
**理由**：阶段 1 的验收要求"深色/浅色切换即时生效"，必须有个真实开关来证明主题系统可用；但持久化属于阶段 2 的 DataStore 任务。先做 UI 与状态机、后做落盘，能让阶段 2 只替换一个数据源而不是重写 UI。
**代价**：现在重启 App 会回到深色，已在"更多"页文案中明确写出，避免用户误以为是 bug。
**备注**：阶段 7 才是"个性化"完整阶段（强调色、首页模块排序等）；ADR-007 的主题三态提前到阶段 1 落地，不改变阶段 7 的范围。

## ADR-009 数据库导出 schema 入库

- **决策**：`exportSchema = true`，schema JSON 提交到 `app/schemas/`。
- **理由**：Migration 测试需要历史 schema；否则只能靠人工比对。
- **代价**：每次改表都产生新文件，需纳入评审。

## ADR-015 数据库结构变更只走迁移，禁止 destructive fallback

- **背景**：阶段 2 建立 v1，此后每个阶段都可能加列/加表。
- **决策**：`AppDatabase.create()` 只注册 `addMigrations(*DatabaseMigrations.all)`，**不调用** `fallbackToDestructiveMigration()`；`DatabaseMigrations.all` 是唯一登记处（当前为空数组）；`exportSchema = true`，schema JSON 随代码入库。
- **理由**：这是用户本地数据，一旦清库就是不可逆的丢失；Room 的 destructive fallback 会在版本号变化且无迁移时静默删表重建——正是 00 号文档禁止的"静默清库"。
- **代价**：加列时必须手写迁移并补 schema；若遗漏，App 会在打开数据库时崩溃（`IllegalStateException: A migration from n to n+1 was required`）——这是**期望的**失败方式，比丢数据好。

## ADR-016 本地日期用 `LocalDate`↔epochDay，时刻用 `Instant`↔epoch 毫秒

- **决策**：习惯记录日期、目标周期用 `LocalDate`（存 epochDay）；截止时间、日程起止、专注起止、提醒时间用 `Instant`（存 epoch 毫秒）；两者由 `Converters` 显式转换，不做隐式混用。
- **理由**："今天有没有打卡"是**日历日**问题，与时区/夏令时无关；而"日程 09:00 开始"是**时间点**问题，必须带时区语义。把两者都存成毫秒会让"跨时区后打卡日错位"，都存成字符串又失去比较能力。
- **代价**：`ScheduleEntry` 跨天判定需要显式传 `ZoneId`（已有 `crossesDays(zone)`），不能想当然用系统默认。

## ADR-017 外键删除策略：删分类置空，删习惯级联

- **决策**：`tasks`/`habits`/`schedule_entries`/`goals` 的 `category_id` 为 `ON DELETE SET NULL`；`habit_records.habit_id` 为 `ON DELETE CASCADE`；`goal_task_links`/`goal_habit_links` 双向 `CASCADE`。
- **理由**：分类只是标签，删标签不该删用户的任务；习惯记录是习惯的**从属数据**，单独存在没有意义，级联删除符合直觉。关联表本来就是"关系"，删任一端关系即消失。
- **代价**：删分类后任务 `categoryId` 为 null，UI 必须能显示"未分类"（阶段 3 处理）。

## ADR-018 领域模型与 Room 实体分离，只在 `Mappers.kt` 桥接

- **决策**：`domain/model` 里是不带任何 Room 注解的 data class（含 `Repeat.occursOn`、`Priority.rank` 这类业务逻辑）；`data/local/entity` 是纯持久化结构；两者只在 `data/local/Mappers.kt` 的扩展函数里互转。仓库接口返回领域模型，DAO 只处理实体。
- **理由**：领域层不能因为"存库方便"而被 Room 类型污染（`@Entity` 会强制无参构造/可变性/类型限制）。分离后 `Repeat` 的位图规则、`Priority` 的排序权重都能写纯函数单测，不需要 Android 环境。
- **代价**：多一层映射代码与一次对象拷贝；`priority` 在库里存的是 rank 整数，SQL 排序才对。

## ADR-019 偏好键扁平化存 DataStore，读失败降级为空偏好

- **决策**：`preferencesDataStore("settings")` 存 5 个字符串键（`theme_mode`/`accent_key`/`start_of_week`/`default_home_view`/`tab_order`）；`tab_order` 用逗号分隔；读取时 `catch` 只吞 `IOException`（保留其他异常），非法枚举值回落到默认值。
- **理由**：偏好项少且都是标量，扁平 key 比序列化整对象更稳：新增字段不影响旧数据，坏值只坏一个字段。吞 `IOException` 是因为 DataStore 文件损坏时抛的是它，此时"用默认值继续跑"优于"开屏崩溃"；其他异常必须暴露。
- **代价**：枚举多值时字符串解析要处理未知值；`ThemeController` 用 `stateIn(scope, Eagerly, fallback=DARK)` 保证首帧就有值，不会闪一下主题。


## ADR-020 首页"其他任务"聚合下沉为纯函数，截断留在界面

- **背景**：首页需要显示"今天没排上、也还没完成"的任务；如果直接在 Composable 或 ViewModel 里写 filter+sort，就只能靠真机点来验证排序。
- **决策**：`ui/screens/home/HomeAggregation.kt` 提供 `internal fun openTasksOutsideToday(tasks, todayTaskIds): List<Task>`，纯过滤+排序、**不做截断**；截断（`HOME_OTHER_TASK_LIMIT = 5`）由 ViewModel 做，并另外记录总数 `otherOpenCount`。
- **理由**：纯函数能在 JVM 上直接断言排序口径（截止早的在前 → 同截止按优先级 → 无截止的在后），不需要 Robolectric 或真机；而不在聚合里截断，才能让"查看全部 N 条"的 N 等于真实数量，不会算成"最多 5 条"。
- **代价**：多了一个文件与两个状态字段（`otherOpenTasks` / `otherOpenCount`），要保证两者同源。

## ADR-021 全局 Snackbar 用 CompositionLocal 注入，页面不自建宿主

- **背景**：保存任务后页面立刻 `onBack()`，如果 Snackbar 挂在二级页，用户根本来不及看见它；若每页各挂一个 `SnackbarHost`，又会出现"返回后提示丢失"和层级错乱。
- **决策**：`EfficiencyNavHost` 创建唯一的 `SnackbarHostState`，通过 `LocalSnackbarHost`（`staticCompositionLocalOf<SnackbarHostState?>`）下发；`AppScaffold` 新增 `snackbarHost` 参数承载 `SnackbarHost`。页面只调 `suspend SnackbarHostState.showMessage(...)` / `showUndoable(...)`。
- **理由**：宿主活在导航层，二级页退出后提示仍在目标页可见；`staticCompositionLocalOf` 表示该值整个会话不变，不做细粒度重组追踪，代价最小。空实现（`null`）让 Compose 预览不需要造宿主也能渲染。
- **代价**：页面拿到的可能为 null，调用处要 `?.let`；不能给不同页面配不同样式的 Snackbar（本期不需要）。

## ADR-022 完成任务给"撤销"，删除任务只给"确认 + 告知"

- **背景**：IMPLEMENTATION_PLAN 原写"带乐观更新与撤销 Snackbar"。实现时发现两项操作不对称。
- **决策**：完成/取消完成 → 立即写库 + `showUndoable`（撤销 = 反向写回 `TODO` 并清 `completedAt`）；删除任务/分类 → `ConfirmDialog` 拦一次 + `showMessage` 告知，**不提供撤销**。
- **理由**：完成是状态位翻转，反向写一次就完全复原；删除是行消失，重建会生成新的自增 `id`，撤销后指向的是"另一条长得很像的任务"，会污染后续的日程关联与统计。宁可让用户在确认框前停一秒，也不做语义不干净的撤销。
- **代价**：误删无法挽回（阶段 8 的导出/导入是兜底手段）；确认框带来的打断成本由删除操作低频来抵消。

## ADR-023 任务的"日期"和"时刻"分开存，时刻缺省在 ViewModel 统一兜底

- **背景**：编辑器的截止时间、计划开始/结束都是"可选日期 + 可选时刻"。早期版本在日期选择回调里偷偷补了默认时刻（截止 18:00、开始 9:00、结束 10:00），与 `toInstant()` 里"没给时刻按 23:59"的注释互相矛盾，用户只点日期也会莫名得到 18:00。
- **决策**：`TaskEditorUiState` 里 `dueDate/dueTime`、`plannedStartDate/plannedStartTime`、`plannedEndDate/plannedEndTime` 六个字段全部分开；选择日期**只改日期**，选择时间**只改时间**；`toInstant(date, time)` 是唯一换算点，`time == null` 时按当天 23:59（截止）或按预计时长补齐（计划结束）。
- **理由**：一个事实只能有一个权威换算点。分散在 UI 回调里补默认值，会让"我明明没设时间"变成"系统替我设了 18:00"，且两个默认值迟早打架。
- **代价**：只选日期的任务在库里仍是带时刻的 `Instant`（23:59），展示层需要用 `dueLabel` 在零点/整日场景隐藏时刻，不能直接把 `Instant` 丢给用户看。

## ADR-024 默认分类在 Room `onCreate` 回调里写一次，不在启动时检查"表是否为空"

- **背景**：阶段 3 为了"第一次打开分类页就能用"，写了默认分类（工作/生活/学习）。第一版实现是启动时 `if (categoryRepository.count() == 0) 写入`，注释还写着"用户删了不会被塞回去"——实际行为正好相反：用户把三个默认分类全删掉，下次冷启动它们又回来了，注释是假的。
- **决策**：把播种挪到 `AppDatabase.create()` 的 `RoomDatabase.Callback.onCreate`，用 `DatabaseSeeding.seedDefaultCategories(db, clock.instant())` 直接写表（`ContentValues` + 同名去重，可重复执行）；`AppContainer` 不再有启动协程播种逻辑。`create()` 增加 `clock` 参数（默认系统时钟），保持"时间只有一个来源"。
- **理由**：`onCreate` 只在**数据库文件第一次创建**时执行，语义恰好是"初始化这一次"；用户之后怎么删都只是删，不会被复活。顺带把"删了就是删了"从一句空注释变成数据库层的既有行为。
- **代价**：建库回调内不能走 Repository（DAO 尚未就绪），只能写表 SQL，因此表名/列名在这里重复出现一次——已在 KDoc 里标注必须与 `CategoryEntity` 保持一致；若将来改列名，这里要一起改，否则默认分类会插不进去（会静默失败，因为用了 `CONFLICT_IGNORE`）。

## ADR-025 习惯统计口径全部下沉为纯函数（`HabitStats.kt`）

**决定**：达标判定、单日状态、当前连续、最佳连续、完成率、数值展示六个口径写成 `Habit`/`HabitRecord` 的**顶层内部函数**（`internal fun Habit.currentStreak(...)` 这一类），列表、详情、首页三处共用，不各写一份。

**理由**：同一套"今天到底算不算完成"的规则如果在列表和统计里各写一遍，第一次改需求就会分裂——列表说完成、详情说没完成。下沉成纯函数后，`HabitStatsTest` 能直接锁住口径（15 个用例）。

**代价**：这些函数带 `internal`，跨包（`ui.screens.home` 引用习惯口径）可见依赖同一 module，现阶段不拆多 module，无影响。

## ADR-026 「未记录」不是一种状态，而是"没有记录行"

**决定**：`HabitStatus` 只有 `DONE / MISSED / SKIPPED / OFF_PLAN`，"未记录"由"该 `(habitId, date)` 没有记录行"表达，界面上才折算成 `HabitDayState.NOT_RECORDED`。

**理由**：
- 若把"未记录"也写成一行，180 天 × N 个习惯会灌一大堆空行，且"用户主动清空"和"从来没碰过"无法区分；
- `dayStateOf` 里"今天未记录不算断、历史计划日未记录就算断"才有落脚点。

**代价**：`dayStateOf(date, record, today)` 必须同时知道"有没有记录"和"今天是哪天"，参数多一个 `today`。

## ADR-027 连续天数只数计划日；跳过与非计划日中性命中

**决定**：`currentStreak` / `bestStreak` 只在 `repeat.occursOn(date)` 为真的日子计数；`SKIPPED` 与 `OFF_PLAN` 既不 +1 也不清零；`NOT_RECORDED` 在今天不算断、在历史算断；`PARTIAL/MISSED` 一律断。

**理由**：这是用户能手工验证的口径——"每周三次的习惯，周末没打卡不该被判为断"、"我明确说了今天跳过，不能算失败"、"忘了记和没做到是两件事，但都不算完成"。

## ADR-028 习惯记录窗口 180 天 / 连续回溯上限 400 天

**决定**：列表与统计一次性读最近 180 天记录（`HABIT_STATS_WINDOW_DAYS`），连续计算最多回溯 400 天（`HABIT_STREAK_LOOKBACK_DAYS`），都不做分页。

**理由**：单次查询上限可控（180 × 习惯数行），避免为每个习惯各开一个 Flow 造成 N 个子查询 + N 次重组；更早的记录仍在库里，只是不进内存。

**代价**："历史总达标数"只覆盖窗口内，文档与界面文案都不把它说成"全部历史"（见 KNOWN_ISSUES 阶段 4 限制 3）。
## ADR-029 日历逻辑全部下沉为纯函数（`CalendarModels.kt`）

**决定**：块模型、重复展开、重叠分列、时间轴范围、周/月网格、区间校验、默认起点全部是 `ui/screens/calendar/CalendarModels.kt` 里的顶层 `internal` 函数，Composable 只负责把算好的结果画出来。

**理由**：日历最容易出的错是"差一格""差一天""重叠时块叠在一起"，这些在截图里极难发现，但在 JVM 上一条断言就能锁住。`CalendarModelsTest` 36 个用例覆盖周起始（周一/周日两种）、月网格补空、`occurrenceOn` 重复展开、五块重叠分三列、跨天裁剪、区间校验。

**代价**：`CalendarBlock`、`TimedBlock`、`DayLayout` 这些 UI 侧模型带 `internal`，跨包使用受限；现阶段没有跨包需求。

## ADR-030 任务与日程在视图层合成块，数据层不合并

**决定**：`tasks.planned_start_at / planned_end_at` 与 `schedule_entries` 是两份数据；日历用 `CalendarBlock` 把两者折算到同一套视觉对象上，`eventId` / `taskId` 二选一标识来源，**不**在任务排期时生成 `ScheduleEntry`。

**理由**：
- 提示词要求"不要把任务和日程当成同一种数据"，而任务有 `status/completedAt`，日程只有"占用哪段时间"；
- 若排期时写一条 `ScheduleEntry`，任务改一次时间就要同步两条记录，两边一旦漂移，用户看到的是"改完还在老位置"这类最难查的错；
- 任务的时间本来就是任务自己的字段，日历只是它的一个视图。

**代价**：与提示词"排期生成 `ScheduleEntry`"的字面写法不同（已在 IMPLEMENTATION_PLAN 阶段 5 取舍里记录）；"同一个任务同一时间又是日程"这种情形只能手动建一条日程，不会自动关联。

## ADR-031 日历全量观察 + 内存展开重复，不做按窗口查询

**决定**：`ScheduleDao.observeAll()` 与 `TaskDao.observePlanned()` 全量观察，重复实例在内存里按天展开（`occurrenceOn`），不使用已有的 `observeOverlapping(from, to)` 窗口查询。

**理由**：重复规则要展开才能知道"这一天有没有实例"，SQL 里写不出 `occursOn` 的逻辑；窗口查询只能拿到"落在窗口内的原始行"，会把三个月前开始、每天重复的日程漏掉。个人级数据量（几百条）在内存里展开完全够。

**代价**：日程表增长到很大时，每次改动都会重建整份列表；`observeOverlapping` 目前只有跨阶段用途（未使用），属于预留接口。

## ADR-032 任务→日历用一次性 focus 通道，默认视图走 DataStore 偏好

**决定**：
- 任务编辑器「在日历中查看」不通过路由参数传递时间，而是把 `Instant` 投进 `AppContainer.calendarFocus`（`MutableStateFlow<Instant?>`），日历 `ViewModel` 在 `init` 里消费并清空；跳转本身走 `navigateToTab(TabDestination.Calendar)`。
- 默认日历视图存在 `AppSettings.defaultCalendarView`（字符串 key = `CalendarView.key`），设置页改、日历读；用户在日历里临时切视图只改内存，不回写偏好。

**理由**：日历是一级 tab，切换用 `popUpTo + saveState/restoreState`，带参数的路由会把整个 tab 状态重建，用户之前滚到的位置就丢了。一次性通道让"打开日历"保持原状态，只在需要时改锚点与视图。
**临时切换不落盘**是刻意的：看过一次日视图不该把默认偏好改掉，否则下次冷启动就"记错"了用户意图。

**代价**：`calendarFocus` 是进程内状态，进程被杀就丢（此时用户也不会期待跳转生效）；`CalendarView.key` 一旦改名，老用户的偏好会回落到周视图（注释里已写明）。
## ADR-033 目标进度不落库，每次按口径现算

**背景**：目标要有进度，最直接的做法是存一个 `progress` 数值定期刷新。但那样会引入第二份真相：关联任务被删、周期滚动、手动值被改，存的数字立刻变谎话。

**决定**：数据库里只存三样——`source`（口径）、`targetValue`（目标值）、`manual_value`（只有手动口径才用）。进度在读取时由 `goalAchievedValue(goal, window, zone, repository)` 现算：`TASK_COUNT` 走 `countCompletedTasks`、`HABIT_COUNT` 走 `countDoneHabitRecords`、`MANUAL_VALUE` 直接用 `manualValue`。

**代价**：列表页每个目标都要打一次聚合查询。个人级数据（几十个目标）无所谓；如果以后目标数量上到几百，需要在 `GoalListViewModel` 里做成一次性批量查询。

**为什么不存百分比**：百分比会丢掉分子分母，用户在详情页看不到"3/10"这种可核对的信息，而这正是阶段 6 验收要求"统计数字能与原始记录手工对上"。

## ADR-034 周期窗口每次按当前日期重算，不做"周期快照"

**决定**：`goalWindow(goal, today, startOfWeek)` 在每次读取时算出本周/本月/自定义区间，并和 `goal.startDate`/`endDate` 取交集。

**结果**：同一目标隔一周再看，窗口自动滚到新的一周，本周进度从 0 重新开始；过去那周的完成情况没有单独留档。

**理由**：阶段 6 只要求"周期结束与历史保留"里的历史可见性，`tasks.completed_at`、`habit_records.date` 本身就是历史，随时能按任意区间重算。存周期快照会把"同一份历史存两遍"，与 ADR-033 同一个理由。

**代价**：目标详情页看不到"上周完成了多少"。要做的话应该新开一个"周期历史"视图，从原始记录重算，而不是加一张快照表。

## ADR-035 统计全部走数据库聚合，不在内存里重算

**决定**：任务完成率用 `TaskDao.completionStats(from, to)`（一条 SQL 出 done/total），专注时长用 `FocusDao.completedSecondsByCategory(from, to)`（`LEFT JOIN tasks` 按分类分组）。习惯侧的达标率仍在内存里算，因为 `Habit.completionBetween` 已经带了重复规则展开与跳过日口径（ADR-027），SQL 复刻这套规则比读 180 天记录更贵。

**分母口径（写死并被单测钉住）**：任务完成率的分母 = 区间内完成过的任务 + `due_at` 落在区间内但没完成的任务；没有截止时间且未完成的任务不进分母（否则每加一个想法都会拉低完成率）。习惯达标率的分母 = 区间内"计划日"且"不晚于今天"的天数。

**代价**：两条口径在不同地方实现（SQL / 纯函数），必须在 `TESTING.md` 里写清并在文档里同步更新，否则以后改一处忘另一处。

## ADR-036 图表用 Material 进度条 + 文字，不引入图表库

**背景**：阶段 6 提示词要求"图表用轻量自绘或经评估后引入库"。

**决定**：不引入任何图表库，也不写 Canvas。所有占比都用 `LinearProgressIndicator` + 分类名 + 具体数字（"工作 · 90 分钟 · 43%"）。

**理由**：
1. 阶段 6 的真实需求是"能解释口径"，条形图 + 数字比折线更直接；
2. 无数据时进度条可以直接隐藏并显示空状态文案，不存在"坐标轴错乱"这种问题；
3. 不靠颜色单独表意（`KNOWN_ISSUES` 里的可访问性要求）；
4. 少一个依赖，APK 体积与升级面都小。

**代价**：没有时间趋势。要做趋势时应该先有可信的长时段数据，再单独评估（届时也应该是"按周聚合的柱状图 + 明确的空状态"）。

## ADR-037 目标与任务/习惯用显式链接表，不做隐式规则

**决定**：`goal_task_links` / `goal_habit_links` 两张关联表 + 详情页手动增删。不做"同分类任务自动计入"或"所有习惯都算"。

**理由**：隐式规则会让同一个数字有多种解释，用户无法核对；显式链接的代价只是多两次点击。

**代价**：新建目标后进度是 0，必须先关联才动。详情页因此在没有关联时显示"还未关联任何任务"的提示和「添加任务」按钮，而不是显示 0/10 让人以为坏了。

## ADR-038 专注计时用"已结算秒数 + 当前分段起点"，不用界面回调累加

**背景**：阶段 7 提示词明确要求"不得仅依赖持续运行的 UI 计时回调判断真实经过时间，必须基于时间戳恢复状态"。

**决定**：`focus_sessions` 增加 `elapsed_seconds`（已结算的秒数）与 `segment_started_at`（当前这一段的起点，可空）。有效时长 = `elapsed_seconds + (状态为 RUNNING 时 now - segment_started_at)`。暂停 = 把当前段结算进 `elapsed_seconds` 并把 `segment_started_at` 置 null（状态转 `PAUSED`）；继续 = 新开一段。`FocusSession.elapsedAt(now)` 是唯一计算入口，界面每 1 秒只是重新取 `now`，不累加。

**理由**：
1. 进程被杀、Activity 重建、屏幕熄灭都不会让计时漂移；
2. 暂停时间天然被排除（暂停时没有活跃分段）；
3. 数据库里就有"真实有效时长"，统计查询直接读 `elapsed_seconds`，不需要在读取时反算。

**代价**：`focus_sessions` 的旧行必须迁移（`MIGRATION_2_3` 用 `(ended_at - started_at)/1000` 回填），回填值包含当时未区分暂停的部分——这是无法还原的历史精度损失，已记入 `KNOWN_ISSUES`。

## ADR-039 提醒用 `setAndAllowWhileIdle`，不申请精确闹钟权限

**背景**：阶段 7 提示词要求"需要精确闹钟权限前先判断是否真的必要"，并且"不要声称通知一定准时"。

**决定**：`AlarmScheduler` 只用 `AlarmManager.setAndAllowWhileIdle(RTC_WAKEUP, ...)`；清单里不出现 `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM`。文档与更多页都明确写"可能被系统延后"。

**理由**：
1. 个人提醒（任务截止、日程开始、习惯打卡）晚几分钟不构成事故，不值得换取"特殊权限"的信任成本与 Android 14 起的权限收紧；
2. 精确闹钟在部分厂商 ROM 上仍会被打断，承诺准时反而不可靠；
3. 触发的 `ReminderReceiver` 只发通知、不查库（台账滚动交给下次启动的 `ReminderSync`），即使被延后也不会引发状态错乱。

**代价**：Doze 深度休眠下可能延后几分钟到几十分钟；无法做"倒计时结束立刻响铃"这类强实时功能。

## ADR-040 提醒台账是派生表，与系统闹钟全量对齐

**决定**：`reminders` 表由 `ReminderPlan`（纯函数，从任务/日程/习惯/偏好算出期望清单）派生；`ReminderSync` 每次拿到数据快照后与台账按 `(kind, target_id)` 做全量比对：期望里没有的 → `scheduler.cancel` + 删行；新增或 `trigger_at`/`title` 变化的 → upsert + `schedule`。

**理由**：
1. 提醒的正确性只取决于"当前数据 + 偏好"，不需要维护增量事件的漏处理；
2. 任务/日程/习惯被删除时不会留下野闹钟（同步时自然消失），所以 `reminders` 不建跨表外键；
3. 计划逻辑能在 JVM 上单测（`ReminderPlanTest` 11 个用例），系统调用只剩一层薄壳。

**代价**：每次数据变化都会重算整份计划（数据量在个人级可忽略）；`ReminderSync` 依赖 App 正在运行（启动时 `start()` 订阅流、广播时 `requestSync()` 拉一次），App 长期不启动则台账不更新。

## ADR-041 编辑器里存"提前多少分钟"，数据库里存绝对时刻

**决定**：任务与日程的提醒在 UI 上是一组偏移量（不提醒 / 准点 / 提前 10 / 30 / 60 分钟，`REMINDER_OFFSETS`），保存时换算成绝对时刻写入 `Task.reminderAt` / `ScheduleEntry.reminderAt`；读取时用 `Duration.between(reminderAt, dueAt|startAt)` 反算偏移。习惯提醒存"每天第几分钟"（`reminder_minutes_of_day`），因为习惯按天重复、没有绝对起点。

**理由**：用户思考的是"提前多久"，执行提醒需要的是"哪个时刻"，两者转换点只放在 ViewModel 的保存/回填处。改截止时间时提醒自动跟着走（偏移不变），不会出现"改到明天但提醒还在今晚"。

**代价**：如果用户在系统里改时区，已存的绝对时刻不会跟着平移（符合直觉，但需要在文档里说明）；偏移被截断到整分钟后反算，理论上存在不到 1 分钟的舍入差。

## ADR-042 强调色只替换主色家族，`onX` 按亮度现算

**决定**：`AccentPalette` 提供 8 个种子色；`ColorScheme.withAccent(seed, dark)` 只重算 `primary` / `onPrimary` / `primaryContainer` / `onPrimaryContainer` / `inversePrimary`，其余角色继续用主题默认值；`onX` 一律用 `readableOn(background)` 按相对亮度在黑/白之间取对比度更高者。

**理由**：
1. 只动主色家族，`secondary`/`error`/`surface` 的语义（删除红、容器灰）不会被用户的选择带偏；
2. 手算 `onPrimary` 容易在某些种子上翻车，按亮度取黑白是"总能过对比度"的保守做法；
3. 强调色以字符串键存进 DataStore，领域层不依赖 Compose（`ThemeController` 只暴露 `String?`）。

**代价**：种子色只影响按钮、进度条、选中态等主色位置，页面观感变化比"全配色重算"温和；`readableOn` 在极亮/极暗的边界色上只能保证 4.5:1 左右。

## ADR-043 布局偏好用显式键列表，空列表 = 全部默认

**决定**：`AppSettings.homeModules` 与 `tabOrder` 都是 `List<String>`（首页模块键 / 底部入口键）。空列表表示"按代码里的默认顺序、全部可见"；用户一旦隐藏某项，就写入**显式可见列表**；全部隐藏时写入哨兵 `HomeModules.NONE`。`TabDestination.More` 永远保留，不参与隐藏。

**理由**：
1. 空列表当"全部默认"可以让老用户与全新安装走同一条路径，不需要额外的"已初始化"标记；
2. 隐藏必须写显式列表，否则读回空列表会重新全开（这个坑在实现时踩过，单测 `hiding a tab writes an explicit list instead of an empty one` 钉住）；
3. 未知键与重复键在解析时忽略/去重，升级新增模块时不会因为旧数据而错乱。

**代价**：偏好值与代码里的键字符串耦合，改键名必须写迁移（目前靠"未知键忽略"软着陆，会让用户的自定义顺序悄悄回到默认）；更多页必须额外提供"被隐藏的入口"补救入口，否则用户可能把自己关在门外。

## ADR-044 `reminders` 不建外键，删除靠同步兜底

**决定**：`ReminderEntity` 只有普通索引（`(kind, target_id)` 唯一、`trigger_at` 普通），不建到 `tasks` / `schedule_entries` / `habits` 的外键。

**理由**：
1. 台账是系统闹钟的镜像，不是业务数据；用 `ON DELETE CASCADE` 会让"删任务"顺便改作息时间，语义上不对；
2. 目标对象可能来自三张不同的表，单个外键表达不了；
3. 同步是全量对比，野行会被下一次同步清掉。

**代价**：如果 App 长时间不启动，被删对象的闹钟会继续触发（发出"有一个任务到点了"但没有对应任务）。这个窗口在个人使用下通常只到下次打开 App。
