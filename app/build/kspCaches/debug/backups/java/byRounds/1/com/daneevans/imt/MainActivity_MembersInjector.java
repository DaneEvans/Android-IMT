package com.daneevans.imt;

import com.daneevans.imt.meshtastic.MeshtasticCommunicator;
import dagger.MembersInjector;
import dagger.internal.DaggerGenerated;
import dagger.internal.InjectedFieldSignature;
import dagger.internal.QualifierMetadata;
import javax.annotation.processing.Generated;
import javax.inject.Provider;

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
public final class MainActivity_MembersInjector implements MembersInjector<MainActivity> {
  private final Provider<MeshtasticCommunicator> meshtasticCommunicatorProvider;

  public MainActivity_MembersInjector(
      Provider<MeshtasticCommunicator> meshtasticCommunicatorProvider) {
    this.meshtasticCommunicatorProvider = meshtasticCommunicatorProvider;
  }

  public static MembersInjector<MainActivity> create(
      Provider<MeshtasticCommunicator> meshtasticCommunicatorProvider) {
    return new MainActivity_MembersInjector(meshtasticCommunicatorProvider);
  }

  @Override
  public void injectMembers(MainActivity instance) {
    injectMeshtasticCommunicator(instance, meshtasticCommunicatorProvider.get());
  }

  @InjectedFieldSignature("com.daneevans.imt.MainActivity.meshtasticCommunicator")
  public static void injectMeshtasticCommunicator(MainActivity instance,
      MeshtasticCommunicator meshtasticCommunicator) {
    instance.meshtasticCommunicator = meshtasticCommunicator;
  }
}
