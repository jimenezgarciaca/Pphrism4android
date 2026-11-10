package ua.com.radiokot.photoprism.features.albums.logic

import io.reactivex.rxjava3.core.Single
import io.reactivex.rxjava3.schedulers.Schedulers
import java.util.concurrent.ConcurrentHashMap
import ua.com.radiokot.photoprism.api.photos.service.PhotoPrismPhotosService
import ua.com.radiokot.photoprism.extension.kLogger
import ua.com.radiokot.photoprism.extension.toSingle

/**
 * Loads the first thumbnails and the number of photos of a month (or any search query),
 * caching the result.
 *
 * PhotoPrism doesn't return the total number of search results,
 * and its album photo count is always 0 for months.
 * So the photos are counted with a single request of the lightweight primary file search,
 * up to [MAX_MORE_COUNT] photos beyond the shown thumbnails.
 */
class MonthPreviewLoader(
    private val photoPrismPhotosService: PhotoPrismPhotosService,
) {
    private val log = kLogger("MonthPreviewLoader")
    private val cache = ConcurrentHashMap<String, Single<MonthPreview>>()

    class MonthPreview(
        val thumbnailHashes: List<String>,
        val count: Int,
        /**
         * Whether there are more than [MAX_MORE_COUNT] photos beyond the shown thumbnails,
         * in which case [count] is not exact.
         */
        val isCountLimited: Boolean,
    )

    /**
     * @param query PhotoPrism search query of the month.
     */
    fun get(query: String): Single<MonthPreview> =
        cache.getOrPut(query) {
            load(query)
                .doOnError { cache.remove(query) }
                .cache()
        }

    fun invalidate() {
        cache.clear()
    }

    private fun load(query: String): Single<MonthPreview> = {
        val page = photoPrismPhotosService.getPrimaryFiles(
            count = PAGE_SIZE,
            offset = 0,
            q = query,
        )

        log.debug {
            "load(): loaded:" +
                    "\nquery=$query," +
                    "\ncount=${page.size}"
        }

        MonthPreview(
            thumbnailHashes = page
                .take(THUMBNAIL_COUNT)
                .map { it.hash },
            count = page.size,
            isCountLimited = page.size == PAGE_SIZE,
        )
    }
        .toSingle()
        .subscribeOn(Schedulers.io())

    companion object {
        /**
         * How many thumbnails a preview has.
         */
        const val THUMBNAIL_COUNT = 6

        /**
         * The most photos counted beyond the thumbnails shown before the last one.
         */
        const val MAX_MORE_COUNT = 50

        // The shown thumbnails, the counted ones and one more to know there are more.
        private const val PAGE_SIZE = THUMBNAIL_COUNT - 1 + MAX_MORE_COUNT + 1
    }
}
