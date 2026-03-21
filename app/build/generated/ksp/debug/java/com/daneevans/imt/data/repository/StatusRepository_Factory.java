package com.daneevans.imt.data.repository;

import com.daneevans.imt.data.local.PersonDao;
import com.daneevans.imt.data.local.StatusDao;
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
public final class StatusRepository_Factory implements Factory<StatusRepository> {
  private final Provider<PersonDao> personDaoProvider;

  private final Provider<StatusDao> statusDaoProvider;

  private final Provider<MeshtasticCommunicator> meshtasticCommunicatorProvider;

  public StatusRepository_Factory(Provider<PersonDao> personDaoProvider,
      Provider<StatusDao> statusDaoProvider,
      Provider<MeshtasticCommunicator> meshtasticCommunicatorProvider) {
    this.personDaoProvider = personDaoProvider;
    this.statusDaoProvider = statusDaoProvider;
    this.meshtasticCommunicatorProvider = meshtasticCommunicatorProvider;
  }

  @Override
  public StatusRepository get() {
    return newInstance(personDaoProvider.get(), statusDaoProvider.get(), meshtasticCommunicatorProvider.get());
  }

  public static StatusRepository_Factory create(Provider<PersonDao> personDaoProvider,
      Provider<StatusDao> statusDaoProvider,
      Provider<MeshtasticCommunicator> meshtasticCommunicatorProvider) {
    return new StatusRepository_Factory(personDaoProvider, statusDaoProvider, meshtasticCommunicatorProvider);
  }

  public static StatusRepository newInstance(PersonDao personDao, StatusDao statusDao,
      MeshtasticCommunicator meshtasticCommunicator) {
    return new StatusRepository(personDao, statusDao, meshtasticCommunicator);
  }
}
