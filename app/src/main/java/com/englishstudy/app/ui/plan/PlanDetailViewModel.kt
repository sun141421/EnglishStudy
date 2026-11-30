package com.englishstudy.app.ui.plan

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.englishstudy.app.App
import com.englishstudy.app.data.Plan
import com.englishstudy.app.data.Session
import com.englishstudy.app.reward.RewardCalculator
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 计划详情页的单次学习记录(点击可进入对应结果页)。 */
data class PlanHistoryItem(
    val date: String,
    val weekday: String,
    val tested: Int,
    val correct: Int,
    val accuracyPct: Int,
    val reward: Float,
    val note: String,
    val sessionId: Long
)

/** 计划详情页的统计:本周/累计学习情况、词量与平均准确率、累计奖励。 */
data class PlanStats(
    val weekDoneDays: Int = 0,
    val totalDays: Int = 0,
    val totalSessions: Int = 0,
    val learnedWords: Int = 0,
    val masteredWords: Int = 0,
    val testedCount: Int = 0,
    val correctCount: Int = 0,
    val accuracyPct: Int = 0,
    val earned: Float = 0f
)

/** 计划详情页界面状态:计划、今日状态、统计与学习历史。 */
data class PlanDetailUiState(
    val loading: Boolean = true,
    val plan: Plan? = null,
    val today: Session? = null,
    val stats: PlanStats? = null,
    val history: List<PlanHistoryItem> = emptyList()
)

/** 计划详情 ViewModel:加载计划、今日状态、该计划的统计与学习历史。 */
class PlanDetailViewModel(app: App, private val planId: Long) : AndroidViewModel(app) {
    private val repo = app.repository

    private val _ui = MutableStateFlow(PlanDetailUiState())
    val ui: StateFlow<PlanDetailUiState> = _ui.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val plan = repo.getPlan(planId)
            if (plan == null) {
                _ui.value = PlanDetailUiState(loading = false)
                return@launch
            }
            val today = repo.todaySession(planId)
            val sessions = repo.doneSessionsOfPlan(planId)

            val now = LocalDate.now()
            val week = RewardCalculator.weekRange(now)
            val weekDoneDays = sessions.map { it.date }
                .filter { d ->
                    val dd = LocalDate.parse(d)
                    !dd.isBefore(week.start) && !dd.isAfter(week.end)
                }
                .distinct().size
            val tested = sessions.sumOf { it.testedCount }
            val correct = sessions.sumOf { it.correctCount }

            _ui.value = PlanDetailUiState(
                loading = false,
                plan = plan,
                today = today,
                stats = PlanStats(
                    weekDoneDays = weekDoneDays,
                    totalDays = sessions.map { it.date }.distinct().size,
                    totalSessions = sessions.size,
                    learnedWords = repo.learnedWordsOfPlan(planId),
                    masteredWords = repo.masteredWordsOfPlan(planId),
                    testedCount = tested,
                    correctCount = correct,
                    accuracyPct = if (tested > 0) (correct * 100f / tested).toInt() else 0,
                    earned = sessions.sumOf { it.finalReward.toDouble() }.toFloat()
                ),
                history = sessions.map { s ->
                    val d = LocalDate.parse(s.date)
                    PlanHistoryItem(
                        date = s.date,
                        weekday = "周" + d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.CHINA),
                        tested = s.testedCount,
                        correct = s.correctCount,
                        accuracyPct = (s.accuracy * 100).toInt(),
                        reward = s.finalReward,
                        note = s.note,
                        sessionId = s.id
                    )
                }
            )
        }
    }

    /** 重命名当前计划,成功后刷新页面标题 */
    fun rename(newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repo.renamePlan(planId, trimmed)
            refresh()
        }
    }

    /** 删除当前计划(软删除,历史学习记录保留),完成后回调(用于返回上一页) */
    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repo.getPlan(planId)?.let { repo.deletePlan(it) }
            onDeleted()
        }
    }
}
