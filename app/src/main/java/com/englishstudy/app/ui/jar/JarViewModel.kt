package com.englishstudy.app.ui.jar

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.englishstudy.app.App
import com.englishstudy.app.settings.JarSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 存钱罐页状态:累计奖励、存入设置,以及按比例算出的已存金额与目标进度。 */
data class JarUiState(
    val loading: Boolean = true,
    val settings: JarSettings = JarSettings(),
    val cumulativeEarned: Float = 0f
) {
    val jarSaved: Float get() = cumulativeEarned * settings.jarRatio
    val remaining: Float get() = (settings.targetAmount - jarSaved).coerceAtLeast(0f)
    val progress: Float get() =
        if (settings.targetAmount <= 0f) 0f
        else (jarSaved / settings.targetAmount).coerceIn(0f, 1f)
}

/** 存钱罐 ViewModel:读取/保存存钱罐设置,并计算累计已存金额。 */
class JarViewModel(app: App) : AndroidViewModel(app) {
    private val repo = app.repository
    private val settingsStore = app.settingsStore

    private val _ui = MutableStateFlow(JarUiState())
    val ui: StateFlow<JarUiState> = _ui.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val settings = settingsStore.flow.first()
            _ui.value = JarUiState(
                loading = false,
                settings = settings,
                cumulativeEarned = repo.cumulativeEarned()
            )
        }
    }

    fun save(settings: JarSettings, onDone: () -> Unit) {
        viewModelScope.launch {
            settingsStore.save(settings)
            refresh()
            onDone()
        }
    }
}
