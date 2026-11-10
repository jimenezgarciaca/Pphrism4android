package ua.com.radiokot.photoprism.features.envconnection.logic

import android.app.Application
import android.webkit.CookieManager
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.kotlin.toCompletable
import io.reactivex.rxjava3.schedulers.Schedulers
import java.io.File
import java.util.concurrent.TimeUnit
import ua.com.radiokot.photoprism.base.data.storage.ObjectPersistence
import ua.com.radiokot.photoprism.env.data.model.EnvAuth
import ua.com.radiokot.photoprism.env.data.model.EnvSession
import ua.com.radiokot.photoprism.env.data.storage.EnvSessionHolder
import ua.com.radiokot.photoprism.extension.kLogger
import ua.com.radiokot.photoprism.extension.setManifestComponentEnabled
import ua.com.radiokot.photoprism.features.ext.memories.data.storage.MemoriesRepository
import ua.com.radiokot.photoprism.features.importt.view.ImportActivity

/**
 * Ends the session on the server, if possible, then clears the [envSessionHolder]
 * and all the rest storages if present.
 *
 * @param serverSessionTerminator ends the session on the server, blocking.
 * Its failure doesn't stop the logout.
 */
class DisconnectFromEnvUseCase(
    private val serverSessionTerminator: (() -> Unit)?,
    private val envSessionHolder: EnvSessionHolder,
    private val envSessionPersistence: ObjectPersistence<EnvSession>?,
    private val envAuthPersistence: ObjectPersistence<EnvAuth>?,
    private val cacheDirectories: Iterable<File>?,
    private val cookieManager: CookieManager?,
    private val memoriesRepository: MemoriesRepository?,
    private val application: Application,
) {
    private val log = kLogger("DisconnectFromEnvUseCase")

    operator fun invoke(): Completable =
        terminateServerSession()
            .andThen(clearLocalData())

    private fun terminateServerSession(): Completable {
        val terminator = serverSessionTerminator
            ?: return Completable.complete()

        return Completable.fromAction(terminator)
            .subscribeOn(Schedulers.io())
            // The library may be unreachable; the local logout must go on.
            .timeout(SERVER_SESSION_TERMINATION_TIMEOUT_S, TimeUnit.SECONDS)
            .doOnComplete {
                log.debug { "terminateServerSession(): server_session_ended" }
            }
            .doOnError { error ->
                log.warn(error) { "terminateServerSession(): failed_ending_server_session" }
            }
            .onErrorComplete()
    }

    private fun clearLocalData(): Completable = {
        envSessionHolder.clear().also {
            log.debug { "invoke(): session_holder_cleared" }
        }

        envSessionPersistence?.clear()?.also {
            log.debug { "invoke(): session_persistence_cleared" }
        }

        envAuthPersistence?.clear()?.also {
            log.debug { "invoke(): auth_persistence_cleared" }
        }

        cacheDirectories?.forEach { cacheDir ->
            cacheDir.deleteRecursively()

            log.debug {
                "invoke(): cache_dir_deleted:" +
                        "\ndir=$cacheDir"
            }
        }

        cookieManager?.removeAllCookies(null)?.also {
            log.debug { "invoke(): cookie_manager_cleared" }
        }

        memoriesRepository?.clear()?.blockingAwait()?.also {
            log.debug { "invoke(): memories_cleared" }
        }

        application.setManifestComponentEnabled(
            componentClass = ImportActivity::class.java,
            isEnabled = false
        )

        log.debug { "invoke(): disabled_import" }
    }
        .toCompletable()
        .subscribeOn(Schedulers.io())

    private companion object {
        private const val SERVER_SESSION_TERMINATION_TIMEOUT_S = 5L
    }
}
