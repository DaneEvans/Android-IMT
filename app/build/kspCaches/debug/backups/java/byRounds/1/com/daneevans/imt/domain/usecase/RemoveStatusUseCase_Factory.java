package com.daneevans.imt.domain.usecase;

import com.daneevans.imt.data.repository.StatusRepository;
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
public final class RemoveStatusUseCase_Factory implements Factory<RemoveStatusUseCase> {
  private final Provider<StatusRepository> repositoryProvider;

  public RemoveStatusUseCase_Factory(Provider<StatusRepository> repositoryProvider) {
    this.repositoryProvider = repositoryProvider;
  }

  @Override
  public RemoveStatusUseCase get() {
    return newInstance(repositoryProvider.get());
  }

  public static RemoveStatusUseCase_Factory create(Provider<StatusRepository> repositoryProvider) {
    return new RemoveStatusUseCase_Factory(repositoryProvider);
  }

  public static RemoveStatusUseCase newInstance(StatusRepository repository) {
    return new RemoveStatusUseCase(repository);
  }
}
