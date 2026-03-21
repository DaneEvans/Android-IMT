package com.daneevans.imt.di;

import android.content.Context;
import com.daneevans.imt.data.local.IMTDatabase;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import javax.inject.Provider;

@ScopeMetadata("javax.inject.Singleton")
@QualifierMetadata("dagger.hilt.android.qualifiers.ApplicationContext")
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
public final class DatabaseModule_ProvideIMTDatabaseFactory implements Factory<IMTDatabase> {
  private final Provider<Context> contextProvider;

  public DatabaseModule_ProvideIMTDatabaseFactory(Provider<Context> contextProvider) {
    this.contextProvider = contextProvider;
  }

  @Override
  public IMTDatabase get() {
    return provideIMTDatabase(contextProvider.get());
  }

  public static DatabaseModule_ProvideIMTDatabaseFactory create(Provider<Context> contextProvider) {
    return new DatabaseModule_ProvideIMTDatabaseFactory(contextProvider);
  }

  public static IMTDatabase provideIMTDatabase(Context context) {
    return Preconditions.checkNotNullFromProvides(DatabaseModule.INSTANCE.provideIMTDatabase(context));
  }
}
