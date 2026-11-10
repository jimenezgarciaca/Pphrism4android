package ua.com.radiokot.photoprism.features.envconnection.di

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import org.koin.android.ext.koin.androidApplication
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier._q
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module
import ua.com.radiokot.photoprism.api.session.service.PhotoPrismSessionService
import ua.com.radiokot.photoprism.base.data.storage.ObjectPersistence
import ua.com.radiokot.photoprism.di.EnvPhotoPrismClientConfigServiceParams
import ua.com.radiokot.photoprism.di.EnvPhotoPrismSessionServiceParams
import ua.com.radiokot.photoprism.di.IMAGE_CACHE_DIRECTORY
import ua.com.radiokot.photoprism.di.VIDEO_CACHE_DIRECTORY
import ua.com.radiokot.photoprism.di.envModule
import ua.com.radiokot.photoprism.env.data.model.EnvAuth
import ua.com.radiokot.photoprism.env.data.model.EnvSession
import ua.com.radiokot.photoprism.env.data.storage.EnvSessionHolder
import ua.com.radiokot.photoprism.env.data.storage.KoinScopeEnvSessionHolder
import ua.com.radiokot.photoprism.features.envconnection.data.storage.EnvAuthPersistenceOnPrefs
import ua.com.radiokot.photoprism.features.envconnection.data.storage.EnvSessionPersistenceOnPrefs
import ua.com.radiokot.photoprism.features.envconnection.logic.ConnectToEnvUseCase
import ua.com.radiokot.photoprism.features.envconnection.logic.DisconnectFromEnvUseCase
import ua.com.radiokot.photoprism.features.envconnection.view.model.EnvConnectionViewModel
import ua.com.radiokot.photoprism.util.EncryptedValuesSharedPreferences
import ua.com.radiokot.photoprism.util.KeystoreStringCipher

private const val ENV_PREFERENCES = "env"

val envConnectionFeatureModule = module {
    includes(envModule)

    // Holds the credentials, the session and its tokens.
    single(named(ENV_PREFERENCES)) {
        val plainPreferences = androidApplication().getSharedPreferences(
            "env",
            Context.MODE_PRIVATE,
        )

        // The Android keystore can't generate AES keys before Android 6.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val cipher = KeystoreStringCipher(
                keyAlias = "env_preferences",
            )

            // A broken keystore must not lock the user out of the app.
            if (cipher.isWorking()) {
                EncryptedValuesSharedPreferences(
                    delegate = plainPreferences,
                    cipher = cipher,
                ).apply {
                    // Values stored before the encryption are encrypted in place.
                    encryptPlainValues()
                }
            } else {
                plainPreferences
            }
        } else {
            plainPreferences
        }
    } bind SharedPreferences::class

    single<ObjectPersistence<EnvSession>>(_q<EnvSession>()) {
        EnvSessionPersistenceOnPrefs(
            key = "session",
            preferences = get(named(ENV_PREFERENCES)),
            jsonObjectMapper = get(),
        )
    }

    single<ObjectPersistence<EnvAuth>>(_q<EnvAuth>()) {
        EnvAuthPersistenceOnPrefs(
            key = "auth",
            preferences = get(named(ENV_PREFERENCES)),
            jsonObjectMapper = get(),
        )
    }

    single {
        KoinScopeEnvSessionHolder(
            koin = getKoin(),
        )
    }.bind(EnvSessionHolder::class)

    factory {
        ConnectToEnvUseCase(
            sessionCreatorFactory = get(),
            configServiceFactory = { envConnectionParams, sessionId ->
                get(_q<EnvPhotoPrismClientConfigServiceParams>()) {
                    EnvPhotoPrismClientConfigServiceParams(
                        envConnectionParams = envConnectionParams,
                        sessionId = sessionId,
                    )
                }
            },
            envSessionHolder = get(),
            envSessionPersistence = getOrNull(_q<EnvSession>()),
            envAuthPersistence = get(_q<EnvAuth>()),
            application = androidApplication(),
        )
    } bind ConnectToEnvUseCase::class

    scope<EnvSession> {
        factory {
            val session = get<EnvSession>()
            val sessionService = get<PhotoPrismSessionService>(
                _q<EnvPhotoPrismSessionServiceParams>()
            ) {
                // This service doesn't renew the session.
                EnvPhotoPrismSessionServiceParams(
                    envConnectionParams = session.envConnectionParams,
                )
            }

            DisconnectFromEnvUseCase(
                // Public libraries have no session to end.
                serverSessionTerminator = if (session.id.isNotEmpty()) {
                    { sessionService.deleteSession(session.id) }
                } else {
                    null
                },
                envSessionHolder = get(),
                envSessionPersistence = getOrNull(_q<EnvSession>()),
                envAuthPersistence = getOrNull(_q<EnvAuth>()),
                cacheDirectories = listOf(
                    get(named(IMAGE_CACHE_DIRECTORY)),
                    get(named(VIDEO_CACHE_DIRECTORY)),
                ),
                cookieManager = getOrNull(),
                memoriesRepository = getOrNull(),
                application = androidApplication(),
            )
        } bind DisconnectFromEnvUseCase::class
    }

    viewModel {
        EnvConnectionViewModel(
            connectToEnvUseCase = get(),
            demoRootUrl = getProperty("demoLibraryRootUrl"),
        )
    }
}
