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
public final class AddStatusUseCase_Factory implements Factory<AddStatusUseCase> {
  private final Provider<StatusRepository> repositoryProvider;

  public AddStatusUseCase_Factory(Provider<StatusRepository> repositoryProvider) {
    this.repositoryProvider = repositoryProvider;
  }

  @Override
  public AddStatusUseCase get() {
    return newInstance(repositoryProvider.get());
  }

  public static AddStatusUseCase_Factory create(Provider<StatusRepository> repositoryProvider) {
    return new AddStatusUseCase_Factory(repositoryProvider);
  }

  public static AddStatusUseCase newInstance(StatusRepository repository) {
    return new AddStatusUseCase(repository);
  }
}
