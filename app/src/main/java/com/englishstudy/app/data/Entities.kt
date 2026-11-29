package com.englishstudy.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** 词条(来自 xlsx 静态数据,首次启动从 assets/words.json 导入) */
@Entity(tableName = "words")
data class Word(
    @PrimaryKey val seq: Int,
    val level: String,      // L1 入门 ... L5 拓展
    val category: String,   // 数字与数量 ...
    val text: String,       // 单词 / 短语
    val phonetic: String,   // 音标
    val meaning: String,    // 中文意思
    val type: String        // 单词 / 短语
)

/** 每个词的学习进度(全局,对应 xlsx 的「掌握情况」) */
@Entity(tableName = "word_progress")
data class WordProgress(
    @PrimaryKey val wordId: Int,
    val status: String = STATUS_NEW,     // NEW / LEARNING / MASTERED
    val testedCount: Int = 0,
    val correctCount: Int = 0,
    val correctStreak: Int = 0,
    val lastResult: String? = null,      // CORRECT / WRONG
    val lastTestedAt: Long? = null
) {
    companion object {
        const val STATUS_NEW = "NEW"
        const val STATUS_LEARNING = "LEARNING"
        const val STATUS_MASTERED = "MASTERED"
        const val RESULT_CORRECT = "CORRECT"
        const val RESULT_WRONG = "WRONG"
    }
}

/** 学习计划(标题=自定义计划名,级别=L1~L5) */
@Entity(tableName = "plans")
data class Plan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val level: String,
    val newWordCount: Int = 8,      // 每次学习新词个数
    val wordRatio: Float = 0.6f,    // 单词占比 0..1,短语=1-wordRatio
    val durationMin: Int = 10,      // 总时长(分钟),铃响就收
    val countdownSec: Int = 3,      // 自测逐词倒计时(秒)
    val createdAt: Long = System.currentTimeMillis(),
    val active: Boolean = true
)

/** 一次学习/检测会话 */
@Entity(tableName = "sessions")
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long? = null,       // 周/月检测为 null
    val date: String,               // yyyy-MM-dd
    val kind: String,               // DAILY / WEEKLY_TEST / MONTHLY_TEST
    val newWordCount: Int = 0,
    val errorWordCount: Int = 0,
    val testedCount: Int = 0,
    val correctCount: Int = 0,
    val accuracy: Float = 0f,       // 0..1,未测=0
    val status: String = STATUS_IN_PROGRESS,
    val completionAward: Float = 0f,  // 完成奖
    val accuracyAward: Float = 0f,    // 达标奖
    val perfectAward: Float = 0f,     // 满分奖
    val adjustment: Float = 0f,       // 家长调整金额
    val finalReward: Float = 0f,      // 当日实得(检测为检测奖+调整)
    val note: String = "",
    val startedAt: Long = System.currentTimeMillis(),
    val finishedAt: Long? = null
) {
    companion object {
        const val STATUS_IN_PROGRESS = "IN_PROGRESS"
        const val STATUS_DONE = "DONE"
        const val KIND_DAILY = "DAILY"
        const val KIND_WEEKLY_TEST = "WEEKLY_TEST"
        const val KIND_MONTHLY_TEST = "MONTHLY_TEST"
    }
}

/** 会话里的每个词条(自测结果) */
@Entity(
    tableName = "session_items",
    primaryKeys = ["sessionId", "wordId"],
    indices = [Index("sessionId")]
)
data class SessionItem(
    val sessionId: Long,
    val wordId: Int,
    val orderIndex: Int,      // 学习阶段顺序:错词在前,新词在后
    val isNew: Boolean,
    val result: String? = null // null=未测 / CORRECT / WRONG
)

/** 请假记录(满勤奖可请假 1 天) */
@Entity(tableName = "leave_records")
data class LeaveRecord(
    @PrimaryKey val date: String,
    val note: String = ""
)

/** 查询用:会话词条 + 词条内容 */
data class ItemView(
    val orderIndex: Int,
    val isNew: Boolean,
    val result: String?,
    val wordId: Int,
    val wordText: String,
    val phonetic: String,
    val meaning: String,
    val type: String
)
