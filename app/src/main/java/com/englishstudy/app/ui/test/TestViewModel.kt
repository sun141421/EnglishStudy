package com.englishstudy.app.ui.test

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.englishstudy.app.App
import com.englishstudy.app.data.ItemView
import com.englishstudy.app.data.Session
import com.englishstudy.app.ui.session.SessionUiState
import com.englishstudy.app.ui.session.WordState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 周/月检测页阶段:加载 → 参数配置 → 检测 → 已完成 / 提交中。 */
enum class TestPhase { LOADING, CONFIG, TEST, DONE, SUBMITTING }

/** 检测页状态:阶段、抽题顺序、逐词倒计时及提交跳转事件。 */
data class TestUiState(
    val phase: TestPhase = TestPhase.LOADING,
    val kind: String = Session.KIND_WEEKLY_TEST,
    val wordCount: Int = 20,
    val countdownSec: Int = 5,
    val session: Session? = null,
    val testOrder: List<ItemView> = emptyList(),
    val testIndex: Int = 0,
    val wordState: WordState = WordState.COUNTING,
    val wordLeftSec: Int = 5,
    val wordTotalSec: Int = 5,
    /** 提交完成、待跳转结果页的会话 id(一次性事件,跳转后 consume 置空) */
    val finishedSessionId: Long? = null
)

/** 周/月检测 ViewModel:按计划级别抽题、逐词倒计时自测并提交结算。 */
class TestViewModel(app: App, private val kind: String) : AndroidViewModel(app) {
    private val repo = app.repository
    private val settingsStore = app.settingsStore

    private val _ui = MutableStateFlow(TestUiState())
    val ui: StateFlow<TestUiState> = _ui.asStateFlow()

    private var tickEnabled = false

    init {
        viewModelScope.launch {
            repo.seedIfNeeded()
            val wordCount = if (kind == Session.KIND_WEEKLY_TEST) 20 else 60
            val settings = settingsStore.flow.first()
            val today = repo.todayTest(kind)
            when {
                today == null -> {
                    _ui.value = TestUiState(
                        phase = TestPhase.CONFIG, kind = kind, wordCount = wordCount,
                        countdownSec = settings.testCountdownSec
                    )
                }
                today.status == Session.STATUS_DONE -> {
                    _ui.value = TestUiState(phase = TestPhase.DONE, kind = kind, wordCount = wordCount, session = today)
                }
                else -> {
                    val list = repo.itemViewsFlow(today.id).first()
                    val unanswered = list.filter { it.result == null }.shuffled()
                    _ui.value = TestUiState(
                        phase = TestPhase.TEST, kind = kind, wordCount = wordCount,
                        countdownSec = settings.testCountdownSec,
                        session = today,
                        testOrder = unanswered,
                        wordTotalSec = settings.testCountdownSec,
                        wordLeftSec = settings.testCountdownSec
                    )
                    startTicker()
                }
            }
        }
    }

    fun updateCountdown(sec: Int) {
        val s = _ui.value
        _ui.value = s.copy(countdownSec = sec, wordTotalSec = sec, wordLeftSec = sec)
        viewModelScope.launch {
            val old = settingsStore.flow.first()
            settingsStore.save(old.copy(testCountdownSec = sec))
        }
    }

    fun start() {
        val s = _ui.value
        if (s.phase == TestPhase.SUBMITTING) return
        viewModelScope.launch {
            _ui.value = s.copy(phase = TestPhase.SUBMITTING)
            val session = repo.buildTestSession(s.kind, repo.activePlanIds())
            if (session == null) {
                _ui.value = s.copy(phase = TestPhase.CONFIG)
                return@launch
            }
            val list = repo.itemViewsFlow(session.id).first()
            _ui.value = TestUiState(
                phase = TestPhase.TEST, kind = s.kind, wordCount = s.wordCount,
                countdownSec = s.countdownSec,
                session = session,
                testOrder = list.shuffled(),
                wordTotalSec = s.countdownSec,
                wordLeftSec = s.countdownSec
            )
            startTicker()
        }
    }

    fun retake() {
        val s = _ui.value
        _ui.value = s.copy(phase = TestPhase.CONFIG, session = null)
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
        if (s.phase != TestPhase.TEST) return
        if (s.wordState != WordState.COUNTING) return
        val left = s.wordLeftSec - 1
        if (left <= 0) {
            _ui.value = s.copy(wordState = WordState.TIME_UP, wordLeftSec = 0)
        } else {
            _ui.value = s.copy(wordLeftSec = left)
        }
    }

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
            submit()
        } else {
            _ui.value = s.copy(
                testIndex = next,
                wordState = WordState.COUNTING,
                wordLeftSec = s.wordTotalSec
            )
        }
    }

    fun submit() {
        val s = _ui.value
        val session = s.session ?: return
        if (s.phase == TestPhase.SUBMITTING) return
        tickEnabled = false
        _ui.value = s.copy(phase = TestPhase.SUBMITTING)
        viewModelScope.launch {
            val done = repo.submitSession(session.id)
            _ui.value = _ui.value.copy(
                phase = TestPhase.DONE,
                session = done ?: session,
                finishedSessionId = done?.id ?: session.id
            )
        }
    }

    /** 结果页跳转已发生,清空一次性事件(避免从结果页返回时重复跳转) */
    fun consumeFinishedSession() {
        _ui.value = _ui.value.copy(finishedSessionId = null)
    }

    /** 组装 WordTestFlow 需要的 SessionUiState */
    fun toSessionUiState(): SessionUiState {
        val s = _ui.value
        return SessionUiState(
            phase = com.englishstudy.app.ui.session.Phase.TEST,
            testOrder = s.testOrder,
            testIndex = s.testIndex,
            wordState = s.wordState,
            wordLeftSec = s.wordLeftSec,
            wordTotalSec = s.wordTotalSec,
            overallLeftSec = -1
        )
    }
}
