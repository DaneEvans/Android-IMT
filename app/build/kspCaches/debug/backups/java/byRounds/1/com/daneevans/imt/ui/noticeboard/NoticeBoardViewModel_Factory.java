package com.daneevans.imt.ui.noticeboard;

import com.daneevans.imt.data.repository.NoticeRepository;
import com.daneevans.imt.domain.usecase.AddNoticeUseCase;
import com.daneevans.imt.domain.usecase.RemoveNoticeUseCase;
import com.daneevans.imt.meshtastic.MeshtasticCommunicator;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import javax.inject.Provider;

@ScopeMetadata
@QualifierMetadata
@DaggerGenerated
@Generated(
    value = "dagger.internal.codegen.ComponentProcessor",
    comments = "https://dagger.dev"
)
@SuppressWarnings({
    "unchecked",
    "rawtypes",
    "KotlinInternal",
    "KotlinInternalInJava"
})
public final class NoticeBoardViewModel_Factory implements Factory<NoticeBoardViewModel> {
  private final Provider<NoticeRepository> noticeRepositoryProvider;

  private final Provider<AddNoticeUseCase> addNoticeUseCaseProvider;

  private final Provider<RemoveNoticeUseCase> removeNoticeUseCaseProvider;

  private final Provider<MeshtasticCommunicator> meshtasticCommunicatorProvider;

  public NoticeBoardViewModel_Factory(Provider<NoticeRepository> noticeRepositoryProvider,
      Provider<AddNoticeUseCase> addNoticeUseCaseProvider,
      Provider<RemoveNoticeUseCase> removeNoticeUseCaseProvider,
      Provider<MeshtasticCommunicator> meshtasticCommunicatorProvider) {
    this.noticeRepositoryProvider = noticeRepositoryProvider;
    this.addNoticeUseCaseProvider = addNoticeUseCaseProvider;
    this.removeNoticeUseCaseProvider = removeNoticeUseCaseProvider;
    this.meshtasticCommunicatorProvider = meshtasticCommunicatorProvider;
  }

  @Override
  public NoticeBoardViewModel get() {
    return newInstance(noticeRepositoryProvider.get(), addNoticeUseCaseProvider.get(), removeNoticeUseCaseProvider.get(), meshtasticCommunicatorProvider.get());
  }

  public static NoticeBoardViewModel_Factory create(
      Provider<NoticeRepository> noticeRepositoryProvider,
      Provider<AddNoticeUseCase> addNoticeUseCaseProvider,
      Provider<RemoveNoticeUseCase> removeNoticeUseCaseProvider,
      Provider<MeshtasticCommunicator> meshtasticCommunicatorProvider) {
    return new NoticeBoardViewModel_Factory(noticeRepositoryProvider, addNoticeUseCaseProvider, removeNoticeUseCaseProvider, meshtasticCommunicatorProvider);
  }

  public static NoticeBoardViewModel newInstance(NoticeRepository noticeRepository,
      AddNoticeUseCase addNoticeUseCase, RemoveNoticeUseCase removeNoticeUseCase,
      MeshtasticCommunicator meshtasticCommunicator) {
    return new NoticeBoardViewModel(noticeRepository, addNoticeUseCase, removeNoticeUseCase, meshtasticCommunicator);
  }
}
