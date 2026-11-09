package ua.com.radiokot.photoprism.features.gallery.logic

import io.reactivex.rxjava3.core.Completable
import ua.com.radiokot.photoprism.features.gallery.data.storage.SimpleGalleryMediaRepository

class RestoreGalleryMediaUseCase {

    /**
     * @param currentGalleryMediaRepository repository currently used to present the archive,
     * which will be updated on successful restoring.
     */
    operator fun invoke(
        mediaUids: Collection<String>,
        currentGalleryMediaRepository: SimpleGalleryMediaRepository,
    ): Completable =
        currentGalleryMediaRepository
            .restore(
                itemUids = mediaUids
            )
}
