package com.northstar.pdfstudio.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.northstar.pdfstudio.core.util.toUserMessage
import com.northstar.pdfstudio.domain.repository.DocumentRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

sealed interface AppEvent {
    data class OpenDocument(val documentId: String) : AppEvent
    data class ShowMessage(val message: String) : AppEvent
}

/** Activity-scoped coordinator for PDFs received from other apps. */
class MainViewModel(
    private val documentRepository: DocumentRepository,
    incomingUris: Channel<Uri>,
) : ViewModel() {

    private val _events = MutableSharedFlow<AppEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<AppEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            for (uri in incomingUris) {
                importIncoming(uri)
            }
        }
    }

    private suspend fun importIncoming(uri: Uri) {
        try {
            val document = documentRepository.importPdf(uri)
            documentRepository.openTab(document.id)
            _events.emit(AppEvent.OpenDocument(document.id))
        } catch (t: Throwable) {
            _events.emit(AppEvent.ShowMessage(t.toUserMessage()))
        }
    }
}
