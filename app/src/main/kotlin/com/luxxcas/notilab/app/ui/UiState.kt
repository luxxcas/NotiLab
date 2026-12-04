package com.luxxcas.notilab.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.luxxcas.notilab.app.AppContainer
import com.luxxcas.notilab.core.port.AppSnapshot

/** Single UI state holder. Recomposes screens when config changes. */
class UiState {
    var revision by mutableStateOf(0)
        private set
    var tab by mutableStateOf(0)
    var editingRuleId by mutableStateOf<String?>(null)

    val snapshot: AppSnapshot get() = AppContainer.config!!.snapshot()

    fun refresh() { revision++ }

    init {
        AppContainer.config?.addListener { refresh() }
    }
}
