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
public final class AddNoticeUseCase_Factory implements Factory<AddNoticeUseCase> {
  private final Provider<NoticeRepository> repositoryProvider;

  public AddNoticeUseCase_Factory(Provider<NoticeRepository> repositoryProvider) {
    this.repositoryProvider = repositoryProvider;
  }

  @Override
  public AddNoticeUseCase get() {
    return newInstance(repositoryProvider.get());
  }

  public static AddNoticeUseCase_Factory create(Provider<NoticeRepository> repositoryProvider) {
    return new AddNoticeUseCase_Factory(repositoryProvider);
  }

  public static AddNoticeUseCase newInstance(NoticeRepository repository) {
    return new AddNoticeUseCase(repository);
  }
}
