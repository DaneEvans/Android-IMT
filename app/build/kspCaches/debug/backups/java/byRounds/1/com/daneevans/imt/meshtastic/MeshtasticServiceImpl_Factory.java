package com.daneevans.imt.meshtastic;

import android.content.Context;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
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
public final class MeshtasticServiceImpl_Factory implements Factory<MeshtasticServiceImpl> {
  private final Provider<Context> contextProvider;

  public MeshtasticServiceImpl_Factory(Provider<Context> contextProvider) {
    this.contextProvider = contextProvider;
  }

  @Override
  public MeshtasticServiceImpl get() {
    return newInstance(contextProvider.get());
  }

  public static MeshtasticServiceImpl_Factory create(Provider<Context> contextProvider) {
    return new MeshtasticServiceImpl_Factory(contextProvider);
  }

  public static MeshtasticServiceImpl newInstance(Context context) {
    return new MeshtasticServiceImpl(context);
  }
}
