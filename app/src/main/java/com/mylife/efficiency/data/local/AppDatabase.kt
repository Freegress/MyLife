package com.mylife.efficiency.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mylife.efficiency.data.local.dao.CategoryDao
import com.mylife.efficiency.data.local.dao.FocusDao
import com.mylife.efficiency.data.local.dao.GoalDao
import com.mylife.efficiency.data.local.dao.HabitDao
import com.mylife.efficiency.data.local.dao.HabitRecordDao
import com.mylife.efficiency.data.local.dao.IntervalReminderDao
import com.mylife.efficiency.data.local.dao.ReminderDao
import com.mylife.efficiency.data.local.dao.ScheduleDao
import com.mylife.efficiency.data.local.dao.TaskDao
import com.mylife.efficiency.data.local.entity.CategoryEntity
import com.mylife.efficiency.data.local.entity.FocusSessionEntity
import com.mylife.efficiency.data.local.entity.GoalEntity
import com.mylife.efficiency.data.local.entity.GoalHabitLinkEntity
import com.mylife.efficiency.data.local.entity.GoalTaskLinkEntity
import com.mylife.efficiency.data.local.entity.HabitEntity
import com.mylife.efficiency.data.local.entity.HabitRecordEntity
import com.mylife.efficiency.data.local.entity.IntervalReminderEntity
import com.mylife.efficiency.data.local.entity.ReminderEntity
import com.mylife.efficiency.data.local.entity.ScheduleEntryEntity
import com.mylife.efficiency.data.local.entity.TaskEntity
import com.mylife.efficiency.data.local.entity.TaskOccurrenceEntity
import java.time.Clock

/**
 * 应用数据库（v6）。
 *
 * 约定：
 * - 绝不使用 fallbackToDestructiveMigration，用户数据不能因升级被清空；
 * - exportSchema = true，schema JSON 提交到 app/schemas/，升级前对照审查；
 * - 新增迁移必须同时登记进 [DatabaseMigrations.all] 并补迁移测试。
 */
@Database(
    entities = [
        CategoryEntity::class,
        TaskEntity::class,
        TaskOccurrenceEntity::class,
        HabitEntity::class,
        HabitRecordEntity::class,
        ScheduleEntryEntity::class,
        GoalEntity::class,
        GoalTaskLinkEntity::class,
        GoalHabitLinkEntity::class,
        FocusSessionEntity::class,
        ReminderEntity::class,
        IntervalReminderEntity::class,
    ],
    version = AppDatabase.VERSION,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao

    abstract fun taskDao(): TaskDao

    abstract fun habitDao(): HabitDao

    abstract fun habitRecordDao(): HabitRecordDao

    abstract fun scheduleDao(): ScheduleDao

    abstract fun goalDao(): GoalDao

    abstract fun focusDao(): FocusDao

    abstract fun reminderDao(): ReminderDao

    abstract fun intervalReminderDao(): IntervalReminderDao

    companion object {
        const val VERSION = 6
        const val FILE_NAME = "efficiency.db"

        /**
         * [clock] 只用于建库时给默认分类盖时间戳；注入而不是直接 `Instant.now()`，
         * 让"时间只有一个来源"这条约定在初始化路径上同样成立。
         */
        fun create(
            context: Context,
            fileName: String = FILE_NAME,
            clock: Clock = Clock.systemDefaultZone(),
        ): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, fileName)
                .addMigrations(*DatabaseMigrations.all)
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        DatabaseSeeding.seedDefaultCategories(db, clock.instant())
                    }
                })
                .build()
    }
}
