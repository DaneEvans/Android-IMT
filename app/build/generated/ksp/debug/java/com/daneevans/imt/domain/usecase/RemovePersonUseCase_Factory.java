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
public final class RemovePersonUseCase_Factory implements Factory<RemovePersonUseCase> {
  private final Provider<StatusRepository> repositoryProvider;

  public RemovePersonUseCase_Factory(Provider<StatusRepository> repositoryProvider) {
    this.repositoryProvider = repositoryProvider;
  }

  @Override
  public RemovePersonUseCase get() {
    return newInstance(repositoryProvider.get());
  }

  public static RemovePersonUseCase_Factory create(Provider<StatusRepository> repositoryProvider) {
    return new RemovePersonUseCase_Factory(repositoryProvider);
  }

  public static RemovePersonUseCase newInstance(StatusRepository repository) {
    return new RemovePersonUseCase(repository);
  }
}
