package com.daneevans.imt.di;

import com.daneevans.imt.data.local.IMTDatabase;
import com.daneevans.imt.data.local.NoticeDao;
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
public final class DatabaseModule_ProvideNoticeDaoFactory implements Factory<NoticeDao> {
  private final Provider<IMTDatabase> dbProvider;

  public DatabaseModule_ProvideNoticeDaoFactory(Provider<IMTDatabase> dbProvider) {
    this.dbProvider = dbProvider;
  }

  @Override
  public NoticeDao get() {
    return provideNoticeDao(dbProvider.get());
  }

  public static DatabaseModule_ProvideNoticeDaoFactory create(Provider<IMTDatabase> dbProvider) {
    return new DatabaseModule_ProvideNoticeDaoFactory(dbProvider);
  }

  public static NoticeDao provideNoticeDao(IMTDatabase db) {
    return Preconditions.checkNotNullFromProvides(DatabaseModule.INSTANCE.provideNoticeDao(db));
  }
}
