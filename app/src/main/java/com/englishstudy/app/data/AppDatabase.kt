package com.englishstudy.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        Word::class, WordProgress::class, Plan::class,
        Session::class, SessionItem::class, LeaveRecord::class
    ],
    version = 1,
    exportSchema = false
)
/** Room 数据库(6 张表):词库、单词进度、计划、会话、会话词条、请假记录。 */
abstract class AppDatabase : RoomDatabase() {
    abstract fun wordDao(): WordDao
    abstract fun wordProgressDao(): WordProgressDao
    abstract fun planDao(): PlanDao
    abstract fun sessionDao(): SessionDao
    abstract fun sessionItemDao(): SessionItemDao
    abstract fun leaveDao(): LeaveDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "english_study.db"
            ).build()
    }
}
