package com.outlookmanager.app.ui

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.outlookmanager.app.OutlookManagerApp
import com.outlookmanager.app.data.Account
import com.outlookmanager.app.data.AddAccountResult
import com.outlookmanager.app.data.AppSettings
import com.outlookmanager.app.data.OpResult
import com.outlookmanager.app.data.SortMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(
    private val app: OutlookManagerApp
) : ViewModel() {

    private val repository = app.repository
    private val settings = AppSettings(app)

    val accounts: StateFlow<List<Account>> = repository.observeAccounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _sortMode = MutableStateFlow(settings.sortMode)
    val sortMode: StateFlow<SortMode> = _sortMode.asStateFlow()

    fun setSortMode(mode: SortMode) {
        settings.sortMode = mode
        _sortMode.value = mode
    }

    fun addAccount(
        name: String,
        email: String,
        group: String,
        callback: (AddAccountResult) -> Unit
    ) {
        viewModelScope.launch { callback(repository.addAccount(name, email, group)) }
    }

    fun updateMeta(
        id: Long,
        name: String,
        group: String,
        callback: (OpResult) -> Unit
    ) {
        viewModelScope.launch { callback(repository.updateMeta(id, name, group)) }
    }

    fun deleteAccount(id: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteAccount(id)
            onDone()
        }
    }

    fun moveAccount(id: Long, upward: Boolean) {
        viewModelScope.launch { repository.moveAccount(id, upward) }
    }

    fun clearSession(id: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.clearSessionThen(id) { onDone() }
        }
    }
}