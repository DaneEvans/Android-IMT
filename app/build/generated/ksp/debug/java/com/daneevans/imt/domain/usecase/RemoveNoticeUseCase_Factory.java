package com.daneevans.imt.domain.usecase;

import com.daneevans.imt.data.repository.NoticeRepository;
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
public final class RemoveNoticeUseCase_Factory implements Factory<RemoveNoticeUseCase> {
  private final Provider<NoticeRepository> repositoryProvider;

  public RemoveNoticeUseCase_Factory(Provider<NoticeRepository> repositoryProvider) {
    this.repositoryProvider = repositoryProvider;
  }

  @Override
  public RemoveNoticeUseCase get() {
    return newInstance(repositoryProvider.get());
  }

  public static RemoveNoticeUseCase_Factory create(Provider<NoticeRepository> repositoryProvider) {
    return new RemoveNoticeUseCase_Factory(repositoryProvider);
  }

  public static RemoveNoticeUseCase newInstance(NoticeRepository repository) {
    return new RemoveNoticeUseCase(repository);
  }
}
