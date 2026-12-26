package com.mylife.efficiency.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * 迁移登记处。
 *
 * 规则：
 * 1. 只在 [all] 里追加，不删除历史迁移——老用户可能跨越多个版本；
 * 2. 禁止 fallbackToDestructiveMigration，禁止"清库重建"绕过迁移；
 * 3. 每次加迁移都要同步更新 app/schemas/ 下的 schema JSON，
 *    并补一个 round-trip 测试，见 AppDatabaseInstrumentedTest。
 *
 * 历史：
 * - v1：基线（阶段 2）；
 * - v2：goals 增加 manual_value，供 MANUAL_VALUE 口径的手动进度使用（阶段 6）；
 * - v3：专注计时支持暂停（focus_sessions.elapsed_seconds / segment_started_at）、
 *   日程提醒（schedule_entries.reminder_at）、习惯每日提醒（habits.reminder_minutes_of_day）、
 *   新增提醒台账表 reminders（阶段 7）；
 * - v4：新增定时提醒表 interval_reminders（每隔一段时间提醒一次）。
 * - v5：任务增加可选的独立图标和颜色。
 * - v6：重复任务按本地日期独立完成和调时。
 */
internal object DatabaseMigrations {
    /** v1 -> v2：目标表新增 manual_value，默认 0。 */
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE goals ADD COLUMN manual_value REAL NOT NULL DEFAULT 0.0")
        }
    }

    /**
     * v2 -> v3：阶段 7 的专注计时与提醒。
     *
     * 旧数据里没有暂停概念，有效时长等于 ended_at - started_at，
     * 因此回填时按这个口径写 elapsed_seconds，保证历史统计不失真。
     */
    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // 1. 专注计时：已结算秒数 + 当前段起点。
            db.execSQL("ALTER TABLE focus_sessions ADD COLUMN elapsed_seconds INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE focus_sessions ADD COLUMN segment_started_at INTEGER")
            db.execSQL(
                "UPDATE focus_sessions SET elapsed_seconds = " +
                    "MAX(COALESCE((ended_at - started_at) / 1000, 0), 0) " +
                    "WHERE ended_at IS NOT NULL",
            )

            // 2. 日程提醒：绝对提醒时刻。
            db.execSQL("ALTER TABLE schedule_entries ADD COLUMN reminder_at INTEGER")

            // 3. 习惯提醒：每天的时刻（0..1439 分钟）。
            db.execSQL("ALTER TABLE habits ADD COLUMN reminder_minutes_of_day INTEGER")

            // 4. 提醒台账（派生数据，可整表重建）。
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `reminders` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `kind` TEXT NOT NULL,
                    `target_id` INTEGER NOT NULL,
                    `trigger_at` INTEGER NOT NULL,
                    `title` TEXT NOT NULL,
                    `body` TEXT NOT NULL,
                    `enabled` INTEGER NOT NULL,
                    `repeats_daily` INTEGER NOT NULL,
                    `minutes_of_day` INTEGER
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_reminders_kind_target_id` ON `reminders` (`kind`, `target_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_trigger_at` ON `reminders` (`trigger_at`)")
        }
    }

    /**
     * v3 -> v4：新增定时提醒表（每隔一段时间提醒一次，如喝水、远眺）。
     *
     * 纯新增表，不涉及历史数据回填；索引只为"按创建顺序展示"服务。
     */
    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `interval_reminders` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `title` TEXT NOT NULL,
                    `note` TEXT NOT NULL,
                    `interval_minutes` INTEGER NOT NULL,
                    `anchor_at` INTEGER NOT NULL,
                    `enabled` INTEGER NOT NULL,
                    `created_at` INTEGER NOT NULL
                )
                """.trimIndent(),
            )
        }
    }

    // 旧任务沿用分类外观。只加可空列，不重建表和外键。
    val MIGRATION_4_5: Migration = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE tasks ADD COLUMN icon_key TEXT")
            db.execSQL("ALTER TABLE tasks ADD COLUMN color_argb INTEGER")
        }
    }

    val MIGRATION_5_6: Migration = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS task_occurrences (
                    task_id INTEGER NOT NULL, day INTEGER NOT NULL,
                    completed_at INTEGER, start_at INTEGER,
                    PRIMARY KEY(task_id, day),
                    FOREIGN KEY(task_id) REFERENCES tasks(id) ON DELETE CASCADE
                )""",
            )
            // 旧版没有逐日历史，只保留最后一次实际完成，不能推断其他日期。
            db.execSQL(
                """INSERT INTO task_occurrences(task_id, day, completed_at)
                   SELECT id, CAST(julianday(COALESCE(completed_at, updated_at) / 1000,
                       'unixepoch', 'localtime', 'start of day') - 2440587.5 AS INTEGER),
                       COALESCE(completed_at, updated_at)
                   FROM tasks WHERE repeat_kind != 'NONE' AND status = 'DONE'""",
            )
            db.execSQL("UPDATE tasks SET status = 'TODO', completed_at = NULL WHERE repeat_kind != 'NONE' AND status = 'DONE'")
        }
    }

    val all: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
}
