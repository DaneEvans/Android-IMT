package com.daneevans.imt.data.repository;

import com.daneevans.imt.data.local.NoticeDao;
import com.daneevans.imt.meshtastic.MeshtasticCommunicator;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import javax.inject.Provider;

@ScopeMetadata("javax.inject.Singleton")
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
public final class NoticeRepository_Factory implements Factory<NoticeRepository> {
  private final Provider<NoticeDao> noticeDaoProvider;

  private final Provider<MeshtasticCommunicator> meshtasticCommunicatorProvider;

  public NoticeRepository_Factory(Provider<NoticeDao> noticeDaoProvider,
      Provider<MeshtasticCommunicator> meshtasticCommunicatorProvider) {
    this.noticeDaoProvider = noticeDaoProvider;
    this.meshtasticCommunicatorProvider = meshtasticCommunicatorProvider;
  }

  @Override
  public NoticeRepository get() {
    return newInstance(noticeDaoProvider.get(), meshtasticCommunicatorProvider.get());
  }

  public static NoticeRepository_Factory create(Provider<NoticeDao> noticeDaoProvider,
      Provider<MeshtasticCommunicator> meshtasticCommunicatorProvider) {
    return new NoticeRepository_Factory(noticeDaoProvider, meshtasticCommunicatorProvider);
  }

  public static NoticeRepository newInstance(NoticeDao noticeDao,
      MeshtasticCommunicator meshtasticCommunicator) {
    return new NoticeRepository(noticeDao, meshtasticCommunicator);
  }
}
