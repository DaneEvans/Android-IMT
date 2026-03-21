package goneepic.imt.ui.noticeboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import goneepic.imt.data.model.Notice
import goneepic.imt.data.repository.NoticeRepository
import goneepic.imt.domain.usecase.AddNoticeUseCase
import goneepic.imt.domain.usecase.RemoveNoticeUseCase
import goneepic.imt.meshtastic.ConnectionState
import goneepic.imt.meshtastic.MeshtasticCommunicator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NoticeBoardViewModel @Inject constructor(
    private val noticeRepository: NoticeRepository,
    private val addNoticeUseCase: AddNoticeUseCase,
    private val removeNoticeUseCase: RemoveNoticeUseCase,
    private val meshtasticCommunicator: MeshtasticCommunicator
) : ViewModel() {

    val notices: StateFlow<List<Notice>> = noticeRepository.getAllNotices()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val connectionState: StateFlow<ConnectionState> = meshtasticCommunicator.connectionState

    fun addNotice(title: String, body: String, author: String = "Me") {
        viewModelScope.launch {
            addNoticeUseCase(title, body, author)
        }
    }

    fun removeNotice(noticeId: String) {
        viewModelScope.launch {
            removeNoticeUseCase(noticeId)
        }
    }
}


