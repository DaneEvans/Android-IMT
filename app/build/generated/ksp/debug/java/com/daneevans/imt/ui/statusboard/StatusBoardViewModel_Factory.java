package com.daneevans.imt.ui.statusboard;

import com.daneevans.imt.data.repository.StatusRepository;
import com.daneevans.imt.domain.usecase.AddPersonUseCase;
import com.daneevans.imt.domain.usecase.AddStatusUseCase;
import com.daneevans.imt.domain.usecase.RemovePersonUseCase;
import com.daneevans.imt.domain.usecase.RemoveStatusUseCase;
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
public final class StatusBoardViewModel_Factory implements Factory<StatusBoardViewModel> {
  private final Provider<StatusRepository> statusRepositoryProvider;

  private final Provider<AddPersonUseCase> addPersonUseCaseProvider;

  private final Provider<RemovePersonUseCase> removePersonUseCaseProvider;

  private final Provider<AddStatusUseCase> addStatusUseCaseProvider;

  private final Provider<RemoveStatusUseCase> removeStatusUseCaseProvider;

  public StatusBoardViewModel_Factory(Provider<StatusRepository> statusRepositoryProvider,
      Provider<AddPersonUseCase> addPersonUseCaseProvider,
      Provider<RemovePersonUseCase> removePersonUseCaseProvider,
      Provider<AddStatusUseCase> addStatusUseCaseProvider,
      Provider<RemoveStatusUseCase> removeStatusUseCaseProvider) {
    this.statusRepositoryProvider = statusRepositoryProvider;
    this.addPersonUseCaseProvider = addPersonUseCaseProvider;
    this.removePersonUseCaseProvider = removePersonUseCaseProvider;
    this.addStatusUseCaseProvider = addStatusUseCaseProvider;
    this.removeStatusUseCaseProvider = removeStatusUseCaseProvider;
  }

  @Override
  public StatusBoardViewModel get() {
    return newInstance(statusRepositoryProvider.get(), addPersonUseCaseProvider.get(), removePersonUseCaseProvider.get(), addStatusUseCaseProvider.get(), removeStatusUseCaseProvider.get());
  }

  public static StatusBoardViewModel_Factory create(
      Provider<StatusRepository> statusRepositoryProvider,
      Provider<AddPersonUseCase> addPersonUseCaseProvider,
      Provider<RemovePersonUseCase> removePersonUseCaseProvider,
      Provider<AddStatusUseCase> addStatusUseCaseProvider,
      Provider<RemoveStatusUseCase> removeStatusUseCaseProvider) {
    return new StatusBoardViewModel_Factory(statusRepositoryProvider, addPersonUseCaseProvider, removePersonUseCaseProvider, addStatusUseCaseProvider, removeStatusUseCaseProvider);
  }

  public static StatusBoardViewModel newInstance(StatusRepository statusRepository,
      AddPersonUseCase addPersonUseCase, RemovePersonUseCase removePersonUseCase,
      AddStatusUseCase addStatusUseCase, RemoveStatusUseCase removeStatusUseCase) {
    return new StatusBoardViewModel(statusRepository, addPersonUseCase, removePersonUseCase, addStatusUseCase, removeStatusUseCase);
  }
}
