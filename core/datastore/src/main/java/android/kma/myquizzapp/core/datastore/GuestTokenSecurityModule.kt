package android.kma.myquizzapp.core.datastore

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class GuestTokenSecurityModule {
    @Binds
    @Singleton
    abstract fun bindGuestTokenCipher(impl: AndroidKeystoreGuestTokenCipher): GuestTokenCipher
}
