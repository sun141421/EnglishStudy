package com.englishstudy.app.ui.result

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.englishstudy.app.App
import com.englishstudy.app.data.ItemView
import com.englishstudy.app.data.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 结果页 ViewModel:加载会话结算结果与词条明细,保存家长调整和备注。 */
class ResultViewModel(app: App, private val sessionId: Long) : AndroidViewModel(app) {
    private val repo = app.repository

    private val _session = MutableStateFlow<Session?>(null)
    val session: StateFlow<Session?> = _session.asStateFlow()

    private val _items = MutableStateFlow<List<ItemView>>(emptyList())
    val items: StateFlow<List<ItemView>> = _items.asStateFlow()

    init {
        viewModelScope.launch {
            _session.value = repo.getSession(sessionId)
            _items.value = repo.itemViewsFlow(sessionId).first()
        }
    }

    fun save(adjustment: Float, note: String, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.saveAdjustment(sessionId, adjustment, note)
            _session.value = repo.getSession(sessionId)
            onDone()
        }
    }
}
