package com.englishstudy.app.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.englishstudy.app.App
import com.englishstudy.app.data.Plan
import com.englishstudy.app.data.Session
import com.englishstudy.app.reward.RewardCalculator
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class PlanCard(
    val plan: Plan,
    val today: Session?
) {
    val todayInProgress get() = today?.status == Session.STATUS_IN_PROGRESS
    val todayDone get() = today?.status == Session.STATUS_DONE
}

data class HomeStats(
    val weekDoneDays: Int = 0,
    val weekLeaveDays: Int = 0,
    val weekAttendanceAward: Float = 0f,
    val cumulativeEarned: Float = 0f,
    val jarSaved: Float = 0f,
    val goalName: String = ""
)

class HomeViewModel(app: App) : AndroidViewModel(app) {
    private val repo = app.repository
    private val settingsStore = app.settingsStore

    private val _cards = MutableStateFlow<List<PlanCard>>(emptyList())
    val cards: StateFlow<List<PlanCard>> = _cards.asStateFlow()

    private val _stats = MutableStateFlow(HomeStats())
    val stats: StateFlow<HomeStats> = _stats.asStateFlow()

    val seeded: StateFlow<Boolean> = repo.seededFlow

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            repo.seedIfNeeded()
            val plans = repo.activePlans().first()
            val todayStr = repo.todayStr()
            val cards = plans.map { plan ->
                PlanCard(plan, repo.todaySession(plan.id))
            }
            _cards.value = cards

            val today = LocalDate.now()
            val week = RewardCalculator.weekRange(today)
            val doneDates = repo.doneBetween(week.start, week.end)
                .map { it.date }.distinct()
            val leaveDates = repo.leaves()
                .map { it.date }
                .filter { d ->
                    val dd = LocalDate.parse(d)
                    !dd.isBefore(week.start) && !dd.isAfter(week.end)
                }
            val qualified = RewardCalculator.attendanceQualified(
                doneDates.size, leaveDates.size
            )
            val earned = repo.cumulativeEarned()
            val jarSettings = settingsStore.flow.first()
            _stats.value = HomeStats(
                weekDoneDays = doneDates.size,
                weekLeaveDays = leaveDates.size,
                weekAttendanceAward = if (qualified) RewardCalculator.ATTENDANCE_AWARD else 0f,
                cumulativeEarned = earned,
                jarSaved = earned * jarSettings.jarRatio,
                goalName = jarSettings.goalName
            )
        }
    }
}
