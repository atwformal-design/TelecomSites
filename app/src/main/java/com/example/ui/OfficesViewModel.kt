package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.OfficeCategory
import com.example.data.OfficeContactEntity
import com.example.data.OfficesRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class OfficesUiState(
    val selectedCategory: OfficeCategory = OfficeCategory.OFFICES,
    val searchQuery: String = "",
    val contactsList: List<OfficeContactEntity> = emptyList(),
    val editingContact: OfficeContactEntity? = null,
    val isEditorOpen: Boolean = false,
    val isBulkPasteOpen: Boolean = false,
    val isLoading: Boolean = false
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class OfficesViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val repository = OfficesRepository(
        dao = db.officeContactDao(),
        appContext = application.applicationContext
    )

    private val selectedCategory = MutableStateFlow(OfficeCategory.OFFICES)
    private val searchQuery = MutableStateFlow("")

    private val debouncedQuery = searchQuery
        .debounce { q -> if (q.isBlank()) 0L else 60L }

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _editingContact = MutableStateFlow<OfficeContactEntity?>(null)
    val editingContact: StateFlow<OfficeContactEntity?> = _editingContact.asStateFlow()

    private val _isEditorOpen = MutableStateFlow(false)
    val isEditorOpen: StateFlow<Boolean> = _isEditorOpen.asStateFlow()

    private val _isBulkPasteOpen = MutableStateFlow(false)
    val isBulkPasteOpen: StateFlow<Boolean> = _isBulkPasteOpen.asStateFlow()

    init {
        viewModelScope.launch {
            repository.seedFromBundledAssetIfNeeded()
        }
    }

    private val contactsFlow = combine(selectedCategory, debouncedQuery) { cat, q ->
        cat to q
    }.flatMapLatest { (cat, q) ->
        repository.observeFilteredContacts(category = cat.id, searchQuery = q)
    }

    private val editorStateFlow = combine(_editingContact, _isEditorOpen, _isBulkPasteOpen) { editing, open, bulk ->
        Triple(editing, open, bulk)
    }

    val uiState: StateFlow<OfficesUiState> = combine(
        selectedCategory,
        searchQuery,
        contactsFlow,
        editorStateFlow
    ) { cat, q, contacts, (editing, open, bulk) ->
        OfficesUiState(
            selectedCategory = cat,
            searchQuery = q,
            contactsList = contacts,
            editingContact = editing,
            isEditorOpen = open,
            isBulkPasteOpen = bulk,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = OfficesUiState()
    )

    fun selectCategory(category: OfficeCategory) {
        selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun openEditorForNew(category: OfficeCategory = selectedCategory.value) {
        _editingContact.value = OfficeContactEntity(category = category.id)
        _isEditorOpen.value = true
    }

    fun openEditorForEdit(contact: OfficeContactEntity) {
        _editingContact.value = contact
        _isEditorOpen.value = true
    }

    fun closeEditor() {
        _isEditorOpen.value = false
        _editingContact.value = null
    }

    fun openBulkPasteDialog() {
        _isBulkPasteOpen.value = true
    }

    fun closeBulkPasteDialog() {
        _isBulkPasteOpen.value = false
    }

    fun saveContact(contact: OfficeContactEntity) {
        viewModelScope.launch {
            repository.saveContact(contact)
            closeEditor()
            _events.emit("تم حفظ البيانات بنجاح")
        }
    }

    fun deleteContact(contact: OfficeContactEntity) {
        viewModelScope.launch {
            repository.deleteContact(contact)
            _events.emit("تم حذف جهة الاتصال")
        }
    }

    fun bulkImportFrontFilter(rawText: String) {
        viewModelScope.launch {
            val count = repository.bulkImportFrontFilterText(rawText)
            closeBulkPasteDialog()
            _events.emit("تم إضافة $count عنصر إلى الفرونت فيلتر بنجاح")
        }
    }
}
