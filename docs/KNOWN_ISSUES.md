# 已知问题与未验证项

## 环境限制

1. **真机已接入（2026-10-29 更新）**：realme RMX5060，Android 16（API 36），1264×2780 @560dpi，USB 调试可用。
   - 影响：UI 可截图验收；`connectedAndroidTest` 可执行（阶段 2 起有 15 个用例，实测 3 分 34 秒）。
   - 仍缺：模拟器（无系统镜像），多机型兼容性未验证（只有这一台）。
2. **SDK 平台只有 android-37.0**：通过 sdkmanager 补装 android-36 后才能以 compileSdk 36 构建。
3. **系统 JDK 为 25**：刻意不用，构建必须把 `JAVA_HOME` 指向 JDK 21（见 DECISIONS ADR-001）。忘记设置会看到 Gradle 报"不支持的 Java 版本"。
4. **首次构建需联网**：Gradle 发行包 + 全部依赖约数百 MB，冷启动较慢；之后走本地缓存。

## 已发现的真实缺陷

### bug-001 阶段 0 占位页内容压到状态栏（真机截图确认）

- **现象**：1264×2780 真机截图显示，"阶段 0：工具链自检通过" 从屏幕最顶端 y≈0 开始绘制，被状态栏和挖孔摄像头遮挡，文字上半截被裁掉。
- **原因**：targetSdk 35+ 起 Android 强制 edge-to-edge，窗口内容延伸到状态栏区域；占位页面没有处理 `WindowInsets`。
- **状态**：**阶段 1 已修复并真机复核**。做法：`MainActivity` 调 `enableEdgeToEdge()`；所有页面内容经 `AppScaffold` 的 `Scaffold` 拿 `PaddingValues` 内缩；`EfficiencyTheme` 用 `WindowCompat.getInsetsController` 同步状态栏/导航栏图标的明暗。
- **复核证据**：深色截图中"首页"标题位于状态栏下方，不再被挖孔摄像头遮挡；浅色截图状态栏图标为深色。

### bug-002 横屏下空状态插图被底栏截断（设计取舍，非缺陷）

- **现象**：横屏（2780×1264）时，空状态内容超出可视高度，插图上缘被滚动容器边界裁掉。
- **判定**：页面是 `verticalScroll` 的滚动容器，内容超出时可滚动；底栏正确占位，没有"内容压到导航栏下面"的问题。属于**小高度设备上的正常滚动**，不改。
- **后续注意**：阶段 3 起页面内容变多后，横屏可用性需要重新看图判断，尤其是表单页。

### bug-003 主题选择不持久化（阶段 2 已修复并真机复核）

- **现象**：重启 App 后主题回到深色。
- **原因**：`ThemeController` 只存在内存里（ADR-014），DataStore 属于阶段 2。
- **修复**：`SettingsRepository` + `SettingsDataStore`（`preferencesDataStore("settings")`）落盘 `theme_mode`；`ThemeController` 改为 `repository.settings.map{...}.stateIn(scope, Eagerly, DARK)`，写操作走 `scope.launch`。
- **复核证据**：真机切"浅色"→ `am force-stop` → 冷启动，仍是浅色（截图 `build-artifacts/s2-theme-s2d.png`）；"更多"页副标题已改为"立即生效 · 已保存到本地"。
- **备注**：强调色、首页模块排序等完整个性化仍属阶段 7，本阶段只落盘已存在的偏好项。

### bug-004 首页「全部任务」区块只有标题、下面没有任何内容（阶段 3 已修复，待真机复核）

- **现象**：阶段 3 首版真机截图（`build-artifacts/s3-verify-home.png`）里，首页末尾有「全部任务 / 共 1 条未完成 / 任务」这一组标题，**标题下面一片空白**——概览说"还有 1 条未完成"，用户在首页却找不到它。
- **原因**：`HomeScreen` 里那段 `if (!state.hasTodayTasks)` 只放了 `SectionHeader`，列表项根本没写；标题是"计划中的占位"，结果变成了空标题。
- **修复**：新增「其他任务」区块——`HomeAggregation.openTasksOutsideToday()` 从全部任务中挑出"未完成且不在今天视野"的条目，按截止时间→优先级排序，ViewModel 取前 5 条并记录总数；界面在 `hasOtherOpenTasks` 为真时渲染 `SectionHeader(其他任务, 今天没安排 · 共 N 条未完成, 动作=任务)` + `TaskRow`，超出时给"查看全部 N 条"跳任务页。原来的"全部任务"空标题块已删除。
- **复核**：JVM 单测 `HomeAggregationTest` 6 个用例已通过；**真机截图复核尚未执行**（设备未连接）。

### bug-005 `HabitNewRoute` 少了 `@Serializable`，App 启动即崩（阶段 5 真机验收发现，已修复）

**现象**：真机 `adb install -r` 后 `am start`，进程立刻消失，前台停在 launcher。

**日志**：`kotlinx.serialization.SerializationException: Serializer for class 'HabitNewRoute' is not found.`，栈顶在 `androidx.navigation.NavDestinationBuilder.<init>` ← `EfficiencyNavHost.kt:566`。

**根因**：`ui/navigation/Routes.kt` 里 `data object HabitNewRoute` 的 `@Serializable` 注解在一次编辑中丢了（语法修正时误删）。

**为什么没被测出来**：类型安全路由的序列化器只在 NavHost 建图（运行时）才解析，编译器不做校验；单元测试也不会构造导航图。它能通过编译、单测全绿，但整个 App 进不去。

**修复**：补回 `@Serializable`，并新增 `ui/navigation/NavigationRoutesTest`（枚举 13 个路由，逐个断言 `serializer(route::class.java)` 非空）。这类回归以后由单测兜住。

### bug-006 空日历进入周视图必崩（阶段 5 真机验收发现，已修复）

**现象**：点底部「日历」tab 立刻崩溃。

**日志**：`java.lang.NullPointerException` at `CalendarScreenKt.WeekDayColumn$lambda$0(CalendarScreen.kt:340)`。

**根因**：`maxWidth / layout.timed.maxOfOrNull { it.columnCount }?.coerceAtLeast(1)!!`——没有任何块时 `maxOfOrNull` 返回 null，`!!` 抛 NPE。空数据是首次进入的**默认**状态，所以这条路径必现。

**修复**：把"一列还是多列"的判断下沉成纯函数 `columnSlots(timed)`（`CalendarModels.kt`），空列表返回 1，并在 `CalendarModelsTest` 里补 2 个用例（空布局、取最大列数）。

### bug-007 周视图表头与时间轴横向滚动错位（阶段 5 真机验收发现，已修复）

**根因**：表头与内容各用了独立的 `rememberScrollState()`。

**修复**：两者共用同一个 `scroll` 状态。

### bug-008 进周视图看不到今天（阶段 5 真机验收发现，已修复）

**现象**：默认停在周一，而今天（周五）在屏幕外，红色当前时间线只露一点。

**修复**：进入时用 `LaunchedEffect` 把共用滚动状态滚到"今天"那一列（`todayIndex * columnWidthPx`，宽度经 `LocalDensity` 换算）。

### bug-009 周视图完全看不见全天日程（阶段 5 真机验收发现，已修复）

**根因**：全天块只在日视图的 `AllDayStrip` 与月视图的色点里出现，周视图根本没渲染 `layout.allDay`。

**修复**：周视图在表头下方新增按列的全天条（`WeekAllDayCell`），与时间轴共用横向滚动。

### bug-010 新建日程必崩（阶段 5 真机验收发现，已修复）

**现象**：日历页点「新建日程」FAB 崩溃。

**日志**：`java.lang.IllegalArgumentException: Destination with route EventNewRoute cannot be found in navigation graph`。

**根因**：`EfficiencyNavHost.kt` 里没有注册 `composable<EventNewRoute>` / `composable<EventEditRoute>`——写代码时那次编辑没落地，而编译与单测都不检查"路由是否有对应目的地"。

**修复**：补上两个 composable。`NavigationRoutesTest` 只保证序列化器存在，**不能替代"目的地已注册"的检查**，这类问题仍需真机或导航集成测试兜底。
### 阶段 3 的已知限制（非缺陷，明确取舍）

1. **重复规则只有数据层支持**：`Task.repeat` 可存"无/每天/每周（位图）"，编辑器没有入口，留到阶段 5 与日历展开一起做；编辑任务时保留原值，不会把已存在的重复规则覆盖成"无"。
2. **提醒未暴露**：`Task.reminderAt` 字段预留，编辑界面不显示（精确闹钟与通知权限属阶段 7）。
3. **删除不可撤销**：完成态可撤销，删除只做"确认框 + Snackbar 告知"（理由见 ADR-022）。
4. **首页「其他任务」只列 5 条**：更多任务需跳任务页查看。
5. **搜索是内存过滤**：任务全部加载后在内存里 `contains` 匹配标题与备注，个人级数据量（千条内）无感；数据量上千后再考虑下推 SQL。
6. **分类图标来自 `material-icons-core`**：可选图标约 20 个精选，没用 `material-icons-extended`（体积原因，见 ADR-013），想要更多图标需先加依赖。
7. **跨零点刷新依赖回到前台**：`HomeScreen` 的 `LifecycleResumeEffect` 会在每次回到前台重算"今天"；但若 App 一直留在前台跨过零点，界面不会自己跳日（没有定时器）。
8. **默认分类只在建库那一次写入**：数据库文件已存在（含升级上来的旧库）时不会再补默认分类；把分类删空后分类页就是空状态，需要用户自己新建——这是刻意的（见 ADR-024），不是缺陷。
9. **默认分类的写入没有自动化测试**：`DatabaseSeeding` 直接操作 `SupportSQLiteDatabase`，只能在仪器测试里验证，而当前没有设备连接。已写入待办：接机后补一个 `AppDatabase.create()` 的仪器测试（首次打开有 3 个分类、删空后重开仍为 0）。

### 阶段 4 的已知限制（非缺陷，明确取舍）

1. **提醒只有入口没有能力**：习惯编辑器底部只有一行说明文字，没有真实通知；`Habit` 上也还没有 `reminderAt` 字段——精确闹钟与通知权限属阶段 7，届时再加字段（要迁移）与 UI。
2. **详情页没有折线图**：只做月历热力图 + 当前连续/最佳连续/最近 7 天/本月完成率四组数字；趋势折线图留到阶段 6 与统计页统一做，避免两套图表代码。
3. **只读最近 180 天记录**：`HABIT_STATS_WINDOW_DAYS = 180`，连续回溯上限 `HABIT_STREAK_LOOKBACK_DAYS = 400`。更早的记录仍在数据库里，只是不进内存；"历史总完成数"因此只统计窗口内的达标天数，不是全生命周期总数。
4. **首页「今日习惯」只列 3 条**（`HOME_HABIT_LIMIT`），超出给「查看全部 N 条」跳习惯页。
5. **首页打卡对计数型是"一键达标"**：首页圆圈点一下写的是 `value = targetValue`（或 1.0），精确填值要进列表页/详情页的数值弹窗。这是刻意的：首页只解决"我今天做了没有"，不承担录数。
6. **归档的习惯没有回收入口**：列表与首页只显示未归档习惯，目前要在设置里恢复还没有入口（`HabitRepository.observeAll()` 已就绪，缺一个"已归档"列表页）。已记为阶段 5 顺带补的小项。
7. **重复规则变更不改写历史**：改规则只影响"从今天起算不算计划日"，不重写已存在的记录；如果某天因此变成非计划日，它不再进完成率分母，记录仍在（详情页可以看到并清除）。
8. **跨零点仍依赖回到前台**：习惯页与首页一样用 `LifecycleResumeEffect` 重算"今天"，App 一直留在前台跨过零点不会自己跳日。

## 阶段 4 未验证项

- 习惯列表/编辑器/详情三个页面**没有在真机上跑过**（按用户要求测试统一留到最后阶段）。
- 月历热力图在 1264×2780 / 560dpi 下的格子高度与文字是否挤在一起：**未验证**。
- `HabitEditorScreen` 的图标/颜色选择器（6 列 / 8 列）在窄屏上的换行表现：**未验证**。
- 数值输入弹窗在数字键盘弹出时是否被遮挡：**未验证**。

### 阶段 5 的已知限制（非缺陷，明确取舍）

1. **没有拖拽改期**：改时间只有编辑表单一条路径。提示词允许"拖拽可先不做"，但不能假装有。
2. **没有空闲时间识别**：日历只画已存在的块，不算空隙、不推荐时段。
3. **任务不生成 `ScheduleEntry`**：任务排期仍在 `tasks.planned_start_at/planned_end_at`，日历只在视图层折算成块（ADR-030）。
4. **重复日程只能整条改**：不支持"只改这一次 / 删除这一次"，点开编辑的是模板。
5. **周视图横向可滚动**：7 列在窄屏放不下（`calendarWeekColumn = 72.dp`），表头与内容共用滚动状态。
6. **没有滑动切换视图**：用顶部 chip + 左右箭头切周期，避免与周视图横向滚动抢手势。
7. **全天日程不进时间轴**：只出现在顶部全天条，不参与重叠分列。
8. **任务块不做完成态视觉区分**：完成后块仍在原位，`completed` 只用于内部标记。
9. **日程颜色为空时用主题 primary**：不落库就不写死颜色值（ADR 约定的"颜色只来自主题"）。
10. **`observeOverlapping` 目前无调用方**：日历走全量观察 + 内存展开（ADR-031），该接口属预留。

## 阶段 5 未验证项

- 阶段 5 的全部界面**没有在真机上点过**（用户要求测试与调试统一留到最后一个阶段）。
- 舞台式验收项（跨天块、重叠并排、重复展开、当前时间线、默认视图偏好持久化）只有 JVM 单测覆盖，没有真机截图证据。
- 仪器测试仍是阶段 3 的 6 个用例，**一个都没执行过**，且不覆盖日历。
### 阶段 6 的已知限制（非缺陷，明确取舍）

1. **统计页没有自定义起止日期选择器**：`StatsRange.CUSTOM` 的名字在代码与文案里都出现了，但界面上只有四个 chip，选到它固定取"近 30 天（含今天）"，不能改起止。这不是 bug，是当前没做；文案里写的是「近 30 天」而不是「自定义」，避免误导。
2. **没有趋势图/热力图**：专注时长与任务完成只有汇总数字与按分类占比条，没有折线、柱状或日历热力（理由见 ADR-036）。
3. **目标没有周期历史**：目标只看当前窗口，看不到"上周完成了多少"（ADR-034）。要看历史只能去任务页/统计页按区间重算。
4. **目标进度不缓存**：列表页每个目标各打一次聚合查询（ADR-033）。目标数量到几百时需要改成批量查询。
5. **关联是手动的**：新建目标后进度为 0，必须先关联任务或习惯；不关联时详情页显示提示而非 0/10。
6. **统计的分母口径写在 SQL 里**：`TaskDao.completionStats` 的分母规则（无截止且未完成不进分母）在 SQL 中，改口径要同时改 SQL、`TESTING.md` 与 ADR-035。
7. **手动口径的目标不会自动达成**：`manualValue` 只能靠详情页的「+1 / -1」改，没有输入框直接填数。
8. **专注统计只有已完成会话**：`status != COMPLETED` 的会话不计入专注时长，中断的专注在统计里看不见。

## 阶段 6 未验证项

1. 阶段 6 全部 UI（目标列表/编辑/详情、统计页）**没有真机点测**。
2. `connectedDebugAndroidTest` 依然一次都没跑过（21 个仪器测试用例，其中 `Stage3RepositoryTest` 6 个是阶段 3 留下的）。
3. 数据库迁移 `MIGRATION_1_2`（`goals` 加 `manual_value`）只在编译层面确认，**没有在已有 v1 数据库的真机上做过升级验证**；`connectedDebugAndroidTest` 与真机点测都会走这条路，属于高风险未验证项。
4. 目标与任务/习惯关联后的进度刷新在真机上的即时性未验证（纯函数与仓库层有单测，UI 组合没跑过）。

## 阶段 7 的已知限制（非缺陷，明确取舍）

1. **提醒不保证准时**：用 `AlarmManager.setAndAllowWhileIdle`，不申请精确闹钟权限（ADR-039）。Doze 深度休眠或国产 ROM 的后台限制下可能延后几分钟到几十分钟。
2. **没有前台服务**：专注计时不常驻通知，锁屏期间看不到倒计时；休息倒计时只在前台走，切走再回来会按时间戳结算（ADR-038）。
3. **一次只能跑一轮专注**：不做循环番茄（4 轮 + 长休息），也不能同时开两个会话（`FocusDao.findActive()` 只取最近一条）。
4. **提醒台账依赖 App 运行**：`ReminderSync` 在 App 启动时订阅数据流、在 `BOOT_COMPLETED` / `TIME_SET` / `TIMEZONE_CHANGED` / `MY_PACKAGE_REPLACED` 时拉一次快照。App 长期不启动，台账不会更新（ADR-040、ADR-044）。
5. **通知权限被拒后没有二次引导**：更多页只显示"未授权"并可跳系统设置，不会反复弹窗，也没有"下次再问"的策略。
6. **习惯提醒只支持"每天几点"**：不支持"间隔提醒""倒数提醒"，也不能给单个习惯设置多个提醒时刻。
7. **已有专注记录的历史精度损失**：`MIGRATION_2_3` 用 `(ended_at - started_at)/1000` 回填 `elapsed_seconds`，旧记录里的暂停时间无法剔除。
8. **排序靠上移/下移按钮**：首页模块与底部入口都不支持长按拖拽（ADR-043）。
9. **移出底部栏的入口只能从更多页找回**：虽然提供「被隐藏的入口」区域，但如果用户同时隐藏了「更多」……不会发生，`More` 恒在。
10. **强调色只影响主色家族**：`secondary`/`error`/`surface` 不变，观感变化比"全配色重算"温和（ADR-042）。

## 阶段 7 未验证项

1. 阶段 7 全部 UI（专注页、更多页新分区）**没有真机点测**。
2. **数据库 v1 → v3 的两级迁移从未在真机上跑过**（`MIGRATION_1_2` 与 `MIGRATION_2_3`）。这是当前最高风险的未验证项：升级安装时若迁移失败会直接崩在启动。
3. 通知链路整体未验证：权限申请、通知样式、`ReminderReceiver` 实际触发、重启后 `BootReceiver` 是否重排（`BOOT_COMPLETED` 在国产 ROM 上常被限制）。
4. 进程被系统回收后专注会话能否恢复，只在单元层面验证了计算口径，没有在真机上强杀进程验证。
5. 强调色 8 个种子色在深/浅两套主题下的对比度**没有逐一手工核对**（`readableOn` 有逻辑保证，但实际观感未看）。
6. 首页模块显隐/排序、底部入口显隐/排序在真机上的即时生效与持久化未验证。
7. `connectedDebugAndroidTest` 依然一次都没跑过（21 个既有用例）。

## 未验证项

- **阶段 3 的全部 UI 尚未在真机上看过一遍**（2026-10-29 会话结束时设备未连接）：任务编辑器表单在真机上的键盘遮挡、分类色板在小屏下的换行、Snackbar 与底部 FAB 的重叠，都还需要截图确认。
- `connectedDebugAndroidTest` 里阶段 3 新增的 6 个用例（`Stage3RepositoryTest`）**未执行**。

- 应用在真实 Android 上的启动耗时已有数据（冷启动 518–623 ms），但**内存占用未测量**。
- 深色主题在各种 OEM 系统上的实际表现：**未验证**。
- 通知与精确闹钟在国产 ROM 后台限制下的存活率：**未验证**（阶段 7 才涉及）。

## 实测证据（阶段 0）

实测时间：2026-10-29（本机 Windows 10.0.26200）。

| 项 | 命令 | 真实结果 |
|---|---|---|
| JDK 21 | `java -version`（JAVA_HOME=tools\jdk-21.0.12.1+1） | `openjdk version "21.0.12.1" 2026-08-18 LTS` |
| SDK 补装 | `sdkmanager "platforms;android-36"` | 成功，`platforms/android-36` 已存在 |
| 编译 | `:app:assembleDebug` | `BUILD SUCCESSFUL`，产出 `app/build/outputs/apk/debug/app-debug.apk`（11.43 MB） |
| 单元测试 | `:app:testDebugUnitTest` | `BUILD SUCCESSFUL`，`ToolchainSanityTest` tests=1 failures=0 |
| Wrapper | `gradlew.bat --version` | 见下方"Wrapper 说明" |

### 过程中真实踩到的坑（已解决）

1. **首次构建 15 分 42 秒后失败**：`Could not GET .../lifecycle-common-jvm-2.9.4.jar`，底层是 `不知道这样的主机 (dl.google.com)`——DNS 瞬时解析失败，不是版本问题。重试即通过。**结论：本项目对网络抖动敏感，构建脚本应带重试。**
2. **AGP 8.13.2 会自动安装 build-tools 35.0.0**：本地原有 36.0.0，构建过程自动补装了 35.0.0 并实际使用它。这不是错误，但意味着"SDK 里有什么"不等于"构建用了什么"。
3. **配置缓存在 KSP 任务上序列化失败**：报 `Configuration cache state could not be cached ... KspAATask ... error writing value of type 'java.util.ArrayList'`，已通过 `org.gradle.configuration-cache=false` 规避（见 DECISIONS ADR-010）。
