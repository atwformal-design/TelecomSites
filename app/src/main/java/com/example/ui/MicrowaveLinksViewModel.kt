package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.MicrowaveLinkEntity
import com.example.data.MicrowaveLinksRepository
import com.example.data.TelecomOperator
import com.example.util.SearchNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MicrowaveUiState(
    val links: List<MicrowaveLinkEntity> = emptyList(),
    val selectedOperator: TelecomOperator? = null,
    val searchQuery: String = "",
    val activeSearchTokens: List<String> = emptyList(),
    val hasAnyLinks: Boolean = true,
    val filteredCount: Int = 0,
    val hasMore: Boolean = false,
    val operatorCounts: Map<TelecomOperator, Int> = emptyMap(),
    val isLoading: Boolean = true
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class MicrowaveLinksViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val repository = MicrowaveLinksRepository(
        dao = db.microwaveLinkDao(),
        appContext = application.applicationContext
    )

    private val selectedOperator = MutableStateFlow<TelecomOperator?>(null)
    private val searchQuery = MutableStateFlow("")
    private val debouncedQuery = searchQuery
        .debounce { q -> if (q.isBlank()) 0L else 65L }
        .distinctUntilChanged()

    @Volatile
    private var seedStarted = false

    fun ensureLoaded() {
        if (seedStarted) return
        seedStarted = true
        viewModelScope.launch {
            repository.seedFromBundledAssetsIfNeeded()
        }
    }

    private val linksResultFlow = combine(selectedOperator, debouncedQuery) { op, q -> op to q }
        .flatMapLatest { (op, q) ->
            val hasOperatorAndSearch = op != null && q.isNotBlank()
            if (!hasOperatorAndSearch) {
                flowOf(Triple(emptyList<MicrowaveLinkEntity>(), q, emptyList<String>()))
            } else {
                val cap = MAX_SEARCH_LINKS
                val tokens = SearchNormalizer.tokenize(q)
                repository.observeFilteredLinks(operator = op, searchQuery = q, limit = cap + 1)
                    .map { raw -> Triple(raw, q, tokens) }
            }
        }.distinctUntilChanged()

    val uiState: StateFlow<MicrowaveUiState> = combine(
        linksResultFlow,
        selectedOperator,
        searchQuery,
        repository.hasAnyLinks.distinctUntilChanged()
    ) { (rawLinks, activeQuery, tokens), op, query, hasAny ->
        val hasOperatorAndSearch = op != null && activeQuery.isNotBlank()
        val cap = MAX_SEARCH_LINKS
        val hasMore = hasOperatorAndSearch && rawLinks.size > cap
        val trimmed = if (hasMore) rawLinks.subList(0, cap) else rawLinks
        MicrowaveUiState(
            links = trimmed,
            selectedOperator = op,
            searchQuery = query,
            activeSearchTokens = tokens,
            hasAnyLinks = hasAny,
            filteredCount = trimmed.size,
            hasMore = hasMore,
            isLoading = false
        )
    }.distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = MicrowaveUiState()
        )

    fun selectOperator(operator: TelecomOperator?) {
        selectedOperator.value = if (selectedOperator.value == operator) null else operator
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun clearFilters() {
        selectedOperator.value = null
        searchQuery.value = ""
    }

    companion object {
        private const val MAX_SEARCH_LINKS = 150
    }
}
