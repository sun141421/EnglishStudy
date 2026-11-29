package com.englishstudy.app.ui.session

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.englishstudy.app.App
import com.englishstudy.app.data.ItemView
import com.englishstudy.app.data.Plan
import com.englishstudy.app.data.Session
import com.englishstudy.app.data.WordProgress
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 每日学习页阶段:加载 → 学习 → 自测 → 今日已完成 / 提交中。 */
enum class Phase { LOADING, STUDY, TEST, DONE_TODAY, SUBMITTING }

/** 自测中单个词的状态:倒计时 → 时间到 → 对/错反馈。 */
enum class WordState { COUNTING, TIME_UP, FEEDBACK_CORRECT, FEEDBACK_WRONG }

/** 每日学习页的界面状态:阶段、计划/会话、学习与自测顺序、计时及提交跳转事件。 */
data class SessionUiState(
    val phase: Phase = Phase.LOADING,
    val plan: Plan? = null,
    val session: Session? = null,
    val items: List<ItemView> = emptyList(),          // 学习顺序:错词在前
    val testOrder: List<ItemView> = emptyList(),      // 自测顺序(打乱)
    val testIndex: Int = 0,
    val wordState: WordState = WordState.COUNTING,
    val wordLeftSec: Int = 0,
    val wordTotalSec: Int = 0,
    val overallLeftSec: Long = 0,
    val showTimeUpDialog: Boolean = false,
    val errorCount: Int = 0,
    val newCount: Int = 0,
    /** 提交完成、待跳转结果页的会话 id(一次性事件,跳转后 consume 置空) */
    val finishedSessionId: Long? = null
)

/** 每日学习 ViewModel:构建/恢复当天会话,驱动学习与逐词自测、计时和提交结算。 */
class SessionViewModel(app: App, private val planId: Long) : AndroidViewModel(app) {
    private val repo = app.repository

    private val _ui = MutableStateFlow(SessionUiState())
    val ui: StateFlow<SessionUiState> = _ui.asStateFlow()

    private var tickEnabled = false

    init {
        viewModelScope.launch {
            repo.seedIfNeeded()
            val plan = repo.getPlan(planId)
            if (plan == null) {
                _ui.value = SessionUiState(phase = Phase.DONE_TODAY)
                return@launch
            }
            val today = repo.todaySession(planId)
            when {
                today == null -> {
                    // 新建今天的学习:错词 + 新词
                    val session = repo.buildDailySession(planId)
                    val items = session?.let { repo.itemViewsFlow(it.id) }
                    val list = items?.let { it.first() } ?: emptyList()
                    _ui.value = SessionUiState(
                        phase = Phase.STUDY,
                        plan = plan,
                        session = session,
                        items = list,
                        overallLeftSec = plan.durationMin * 60L,
                        errorCount = session?.errorWordCount ?: 0,
                        newCount = session?.newWordCount ?: 0
                    )
                    startTicker()
                }
                today.status == Session.STATUS_DONE -> {
                    _ui.value = SessionUiState(phase = Phase.DONE_TODAY, plan = plan, session = today)
                }
                else -> {
                    // 恢复进行中的会话:已答过的跳过,从第一个未答的开始
                    val list = repo.itemViewsFlow(today.id).first()
                    val answered = list.filter { it.result != null }
                    val unanswered = list.filter { it.result == null }
                    val elapsed = (System.currentTimeMillis() - today.startedAt) / 1000
                    val left = (plan.durationMin * 60L - elapsed).coerceAtLeast(0)
                    _ui.value = SessionUiState(
                        phase = if (unanswered.isEmpty()) Phase.TEST else Phase.TEST,
                        plan = plan,
                        session = today,
                        items = list,
                        testOrder = unanswered.shuffled(),
                        testIndex = 0,
                        wordTotalSec = plan.countdownSec,
                        wordLeftSec = plan.countdownSec,
                        overallLeftSec = left,
                        errorCount = today.errorWordCount,
                        newCount = today.newWordCount
                    )
                    if (left <= 0) timeUp() else startTicker()
                }
            }
        }
    }

    private fun startTicker() {
        if (tickEnabled) return
        tickEnabled = true
        viewModelScope.launch {
            while (tickEnabled) {
                delay(1000)
                tick()
            }
        }
    }

    private fun tick() {
        val s = _ui.value
        if (s.phase != Phase.STUDY && s.phase != Phase.TEST) return
        // 总时长倒计时(仅每日学习)
        if (s.overallLeftSec > 0) {
            val left = s.overallLeftSec - 1
            _ui.value = s.copy(overallLeftSec = left)
            if (left <= 0) {
                timeUp()
                return
            }
        }
        // 逐词倒计时
        if (s.phase == Phase.TEST && s.wordState == WordState.COUNTING) {
            val wLeft = s.wordLeftSec - 1
            if (wLeft <= 0) {
                _ui.value = _ui.value.copy(wordState = WordState.TIME_UP, wordLeftSec = 0)
            } else {
                _ui.value = _ui.value.copy(wordLeftSec = wLeft)
            }
        }
    }

    private fun timeUp() {
        val s = _ui.value
        if (s.phase != Phase.STUDY && s.phase != Phase.TEST) return
        tickEnabled = false
        _ui.value = s.copy(showTimeUpDialog = true)
    }

    fun dismissTimeUpDialog() {
        _ui.value = _ui.value.copy(showTimeUpDialog = false)
    }

    /** 学习阶段 → 自测阶段:打乱顺序,开始逐词倒计时 */
    fun startTest() {
        val s = _ui.value
        val plan = s.plan ?: return
        val order = s.items.shuffled()
        _ui.value = s.copy(
            phase = Phase.TEST,
            testOrder = order,
            testIndex = 0,
            wordState = WordState.COUNTING,
            wordTotalSec = plan.countdownSec,
            wordLeftSec = plan.countdownSec
        )
    }

    /** 时间到后的自评:对/错 */
    fun answer(correct: Boolean) {
        val s = _ui.value
        val session = s.session ?: return
        val item = s.testOrder.getOrNull(s.testIndex) ?: return
        _ui.value = s.copy(
            wordState = if (correct) WordState.FEEDBACK_CORRECT else WordState.FEEDBACK_WRONG
        )
        viewModelScope.launch {
            repo.answerItem(
                sessionId = session.id,
                wordId = item.wordId,
                correct = correct,
                orderIndex = item.orderIndex,
                isNew = item.isNew
            )
            delay(1100)
            nextWord()
        }
    }

    private fun nextWord() {
        val s = _ui.value
        val next = s.testIndex + 1
        if (next >= s.testOrder.size) {
            // 全部测完 → 提交
            submit()
        } else {
            _ui.value = s.copy(
                testIndex = next,
                wordState = WordState.COUNTING,
                wordLeftSec = s.wordTotalSec
            )
        }
    }

    /** 提交:结算奖励、更新进度;完成后由界面观察 [SessionUiState.finishedSessionId] 跳转结果页 */
    fun submit() = finishSession()

    fun skipStudyAndSubmit() = finishSession()

    private fun finishSession() {
        // 时间到也走这里:直接从当前阶段提交(测了几个算几个)
        val s = _ui.value
        val session = s.session ?: return
        if (s.phase == Phase.SUBMITTING) return
        tickEnabled = false
        _ui.value = s.copy(phase = Phase.SUBMITTING, showTimeUpDialog = false)
        viewModelScope.launch {
            val done = repo.submitSession(session.id)
            _ui.value = _ui.value.copy(
                phase = Phase.DONE_TODAY,
                session = done ?: session,
                showTimeUpDialog = false,
                finishedSessionId = done?.id ?: session.id
            )
        }
    }

    /** 结果页跳转已发生,清空一次性事件(避免从结果页返回时重复跳转) */
    fun consumeFinishedSession() {
        _ui.value = _ui.value.copy(finishedSessionId = null)
    }
}
