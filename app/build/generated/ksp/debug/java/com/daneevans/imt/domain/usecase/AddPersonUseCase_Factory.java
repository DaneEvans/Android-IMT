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
public final class AddPersonUseCase_Factory implements Factory<AddPersonUseCase> {
  private final Provider<StatusRepository> repositoryProvider;

  public AddPersonUseCase_Factory(Provider<StatusRepository> repositoryProvider) {
    this.repositoryProvider = repositoryProvider;
  }

  @Override
  public AddPersonUseCase get() {
    return newInstance(repositoryProvider.get());
  }

  public static AddPersonUseCase_Factory create(Provider<StatusRepository> repositoryProvider) {
    return new AddPersonUseCase_Factory(repositoryProvider);
  }

  public static AddPersonUseCase newInstance(StatusRepository repository) {
    return new AddPersonUseCase(repository);
  }
}
