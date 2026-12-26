package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountInput
import com.example.data.AkunHubRepository
import com.example.data.WorkspaceInput
import com.example.data.model.AccountCategory
import com.example.data.model.AccountStatus
import com.example.data.model.ManagedAccount
import com.example.data.model.Workspace
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AccountFilter(val label: String) {
    ALL("Semua"),
    SOCIAL("Media Sosial"),
    AI("AI"),
    PINNED("Favorit"),
    CHECK("Perlu Cek"),
}

data class AccountStats(
    val total: Int = 0,
    val socialCount: Int = 0,
    val aiCount: Int = 0,
    val pinnedCount: Int = 0,
    val activeCount: Int = 0,
    val backupCount: Int = 0,
    val checkCount: Int = 0,
    val twoFaCount: Int = 0,
)

class MainViewModel(
    private val repository: AkunHubRepository,
    val currentUserId: String,
    userDisplayName: String,
    userEmail: String?,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(AccountFilter.ALL)
    val selectedFilter: StateFlow<AccountFilter> = _selectedFilter.asStateFlow()

    private val _selectedWorkspaceId = MutableStateFlow<String?>(null)
    val selectedWorkspaceId: StateFlow<String?> = _selectedWorkspaceId.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val accountsState: StateFlow<UiState<List<ManagedAccount>>> =
        repository.observeAccounts(currentUserId)
            .map<List<ManagedAccount>, UiState<List<ManagedAccount>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing accounts", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat daftar akun."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val workspacesState: StateFlow<UiState<List<Workspace>>> =
        repository.observeWorkspaces(currentUserId)
            .map<List<Workspace>, UiState<List<Workspace>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing workspaces", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat ruang kerja."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val stats: StateFlow<AccountStats> = accountsState
        .map { state ->
            val list = (state as? UiState.Success)?.data ?: emptyList()
            AccountStats(
                total = list.size,
                socialCount = list.count { it.categoryType == AccountCategory.SOCIAL },
                aiCount = list.count { it.categoryType == AccountCategory.AI },
                pinnedCount = list.count { it.pinned },
                activeCount = list.count { it.statusType == AccountStatus.ACTIVE },
                backupCount = list.count { it.statusType == AccountStatus.BACKUP },
                checkCount = list.count { it.statusType == AccountStatus.CHECK },
                twoFaCount = list.count { it.twoFaEnabled },
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = AccountStats(),
        )

    val filteredAccounts: StateFlow<List<ManagedAccount>> = combine(
        accountsState,
        _searchQuery,
        _selectedFilter,
        _selectedWorkspaceId,
    ) { state, query, filter, workspaceId ->
        val list = (state as? UiState.Success)?.data ?: return@combine emptyList()
        val q = query.trim().lowercase()
        list.filter { acc ->
            val matchesFilter = when (filter) {
                AccountFilter.ALL -> true
                AccountFilter.SOCIAL -> acc.categoryType == AccountCategory.SOCIAL
                AccountFilter.AI -> acc.categoryType == AccountCategory.AI
                AccountFilter.PINNED -> acc.pinned
                AccountFilter.CHECK -> acc.statusType == AccountStatus.CHECK
            }
            val matchesWorkspace = workspaceId == null || acc.workspaceId == workspaceId
            val matchesQuery = q.isEmpty() ||
                acc.label.lowercase().contains(q) ||
                acc.platform.lowercase().contains(q) ||
                acc.handle.lowercase().contains(q) ||
                (acc.workspaceName?.lowercase()?.contains(q) == true) ||
                acc.notes.lowercase().contains(q)
            matchesFilter && matchesWorkspace && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = emptyList(),
    )

    init {
        viewModelScope.launch {
            repository.syncUserProfile(
                userId = currentUserId,
                displayName = userDisplayName,
                email = userEmail,
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(filter: AccountFilter) {
        _selectedFilter.value = filter
    }

    fun selectWorkspaceFilter(workspaceId: String?) {
        _selectedWorkspaceId.value = workspaceId
    }

    fun saveAccount(
        editingId: String?,
        input: AccountInput,
        onComplete: () -> Unit,
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (editingId == null) {
                repository.addAccount(currentUserId, input)
            } else {
                repository.updateAccount(currentUserId, editingId, input)
            }
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit(
                        if (editingId == null) "Akun berhasil ditambahkan." else "Akun berhasil diperbarui."
                    )
                    onComplete()
                },
                onFailure = { error ->
                    _events.tryEmit(error.message ?: "Gagal menyimpan akun.")
                },
            )
        }
    }

    fun togglePin(account: ManagedAccount) {
        viewModelScope.launch {
            val next = !account.pinned
            repository.togglePinAccount(currentUserId, account.id, next).onFailure { error ->
                _events.tryEmit(error.message ?: "Gagal memperbarui favorit.")
            }
        }
    }

    fun markOpened(account: ManagedAccount) {
        viewModelScope.launch {
            repository.markAccountOpened(currentUserId, account.id).onFailure { error ->
                Log.w(TAG, "Unable to update lastOpenedAt: ${error.message}")
            }
        }
    }

    fun deleteAccount(account: ManagedAccount, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteAccount(currentUserId, account.id)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit("Akun \"${account.label}\" dihapus.")
                    onComplete()
                },
                onFailure = { error ->
                    _events.tryEmit(error.message ?: "Gagal menghapus akun.")
                },
            )
        }
    }

    fun saveWorkspace(
        editingId: String?,
        input: WorkspaceInput,
        onComplete: () -> Unit,
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (editingId == null) {
                repository.addWorkspace(currentUserId, input)
            } else {
                repository.updateWorkspace(currentUserId, editingId, input)
            }
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit(
                        if (editingId == null) "Ruang kerja dibuat." else "Ruang kerja diperbarui."
                    )
                    onComplete()
                },
                onFailure = { error ->
                    _events.tryEmit(error.message ?: "Gagal menyimpan ruang kerja.")
                },
            )
        }
    }

    fun deleteWorkspace(workspace: Workspace, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            val allAccounts = (accountsState.value as? UiState.Success)?.data ?: emptyList()
            val linkedIds = allAccounts
                .filter { it.workspaceId == workspace.id }
                .map { it.id }

            _isSaving.value = true
            val result = repository.deleteWorkspaceAndUnlink(
                userId = currentUserId,
                workspaceId = workspace.id,
                linkedAccountIds = linkedIds,
            )
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    if (_selectedWorkspaceId.value == workspace.id) {
                        _selectedWorkspaceId.value = null
                    }
                    _events.tryEmit("Ruang \"${workspace.name}\" dihapus.")
                    onComplete()
                },
                onFailure = { error ->
                    _events.tryEmit(error.message ?: "Gagal menghapus ruang kerja.")
                },
            )
        }
    }

    fun emitMessage(message: String) {
        _events.tryEmit(message)
    }

    private companion object {
        const val TAG = "AkunHubVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
