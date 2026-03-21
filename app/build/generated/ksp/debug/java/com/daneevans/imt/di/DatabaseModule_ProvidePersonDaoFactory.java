package com.daneevans.imt.di;

import com.daneevans.imt.data.local.IMTDatabase;
import com.daneevans.imt.data.local.PersonDao;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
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
public final class DatabaseModule_ProvidePersonDaoFactory implements Factory<PersonDao> {
  private final Provider<IMTDatabase> dbProvider;

  public DatabaseModule_ProvidePersonDaoFactory(Provider<IMTDatabase> dbProvider) {
    this.dbProvider = dbProvider;
  }

  @Override
  public PersonDao get() {
    return providePersonDao(dbProvider.get());
  }

  public static DatabaseModule_ProvidePersonDaoFactory create(Provider<IMTDatabase> dbProvider) {
    return new DatabaseModule_ProvidePersonDaoFactory(dbProvider);
  }

  public static PersonDao providePersonDao(IMTDatabase db) {
    return Preconditions.checkNotNullFromProvides(DatabaseModule.INSTANCE.providePersonDao(db));
  }
}
