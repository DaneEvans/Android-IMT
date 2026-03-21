package com.daneevans.imt.ui.noticeboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.daneevans.imt.data.model.Notice
import com.daneevans.imt.data.repository.NoticeRepository
import com.daneevans.imt.domain.usecase.AddNoticeUseCase
import com.daneevans.imt.domain.usecase.RemoveNoticeUseCase
import com.daneevans.imt.meshtastic.ConnectionState
import com.daneevans.imt.meshtastic.MeshtasticCommunicator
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
